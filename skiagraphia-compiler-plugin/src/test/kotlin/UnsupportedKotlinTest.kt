/*
 * Copyright 2026 Kazimierz Pogoda / Xemantic
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.xemantic.skiagraphia.compiler

import com.xemantic.kotlin.test.assert
import kotlin.test.Test

/** Whatever cannot be translated has to fail the compilation, at the place which is to be fixed. */
class UnsupportedKotlinTest {

    private fun check(body: String, vararg expected: String, declarations: String = "") {
        // when
        val errors = errorsInBody("$body\nreturn Float4(1f)", declarations)

        // then
        assert(errors == expected.toList())
    }

    @Test
    fun `should reject types without a counterpart`() {
        check("val a = 1.0", "1:1 'Double' is not supported in a shader, use Float")
        check("val a = 1L", "1:1 'Long' is not supported in a shader, use Int")
        check("val a = \"a\"", "1:1 'String' is not supported in a shader")
        check(
            "val a = floatArrayOf(1f)",
            "1:1 'FloatArray' is not supported in a shader, there are no arrays, use vectors or a function with 'when'"
        )
        check("val a: Any = 1f", "1:1 'Any' is not supported in a shader")
        check("val a: Float? = null", "1:1 'Float?' is nullable, and there is no null in a shader")
    }

    @Test
    fun `should reject constants without a literal`() {
        check(
            "val a = x + Float.NaN",
            "1:19 GLSL does not guarantee the support for NaN, so it cannot be a constant"
        )
    }

    @Test
    fun `should reject exceptions`() {
        check("try { val a = 1f } finally { }", "1:1 'try' has no counterpart in a shader")
        check(
            "if (b) throw IllegalStateException()",
            "1:8 A shader cannot throw exceptions, use discard() to abandon the fragment"
        )
        check(
            "require(b)",
            "1:1 'kotlin.require' has no counterpart in a shader, and its body is not available, because it belongs to another module"
        )
    }

    @Test
    fun `should reject lambdas which cannot be inlined`() {
        check(
            "val f = { a: Float -> a }",
            "1:9 A lambda can only be passed to an inline function, use a local or private function instead"
        )
        check(
            "apply2 { it }", declarations = "fun apply2(f: (Float) -> Float) = f(1f)",
            expected = arrayOf(
                "5:12 A function can only be a parameter of an inline function in a shader"
            )
        )
    }

    @Test
    fun `should reject recursion`() {
        check(
            "a(x)", declarations = "fun a(x: Float): Float = b(x)\nfun b(x: Float): Float = if (x > 1f) a(x - 1f) else x",
            expected = arrayOf(
                "6:38 'a' is recursive, which GLSL does not support"
            )
        )
    }

    @Test
    fun `should reject functions of other modules`() {
        check(
            "val a = expm1(x)",
            "1:9 'kotlin.math.expm1' has no counterpart in a shader, and its body is not available, because it belongs to another module"
        )
    }

    @Test
    fun `should reject generic and suspending functions`() {
        check(
            "val a = same(x)", declarations = "fun <T> same(a: T): T = a",
            expected = arrayOf(
                "1:9 'same' is generic, which is not supported in a shader"
            )
        )
    }

    @Test
    fun `should reject captured variables`() {
        check(
            "val a = x * 2f\nfun f() = a\nval c = f()",
            "2:11 'a' is declared outside of the function, which cannot capture it in a shader, pass it as a parameter"
        )
    }

    @Test
    fun `should reject mutable and lazy state`() {
        check(
            "val a = global", declarations = "var global = 1f",
            expected = arrayOf(
                "1:9 'global' is mutable, a shader can only use immutable properties"
            )
        )
        check(
            "val a = later", declarations = "val later by lazy { 1f }",
            expected = arrayOf(
                "1:9 'later' is delegated, which is not supported in a shader"
            )
        )
        check("lateinit var a: Float3x3", "1:10 'lateinit' is not supported in a shader")
    }

    @Test
    fun `should reject loops which GLSL cannot express`() {
        check(
            "for (k in 0..9 step i) { }",
            "1:21 The step of a loop in a shader has to be a positive constant"
        )
        check(
            "for (c in listOf(1f)) { }",
            "1:11 A loop in a shader has to count integers, using a range like '0..<n', 'n downTo 0' or '0..n step 2' in place"
        )
        check(
            "for (k in 0..Int.MAX_VALUE) { }",
            "1:18 The loop variable would overflow in GLSL, where the loop would never end"
        )
        check(
            "outer@ for (k in 0..3) for (l in 0..3) break@outer",
            "1:40 GLSL can only break and continue the innermost loop"
        )
        check(
            "var a = 0\ndo { val c = a++; if (c == 1) continue } while (c < 3)",
            "2:49 'continue' cannot be used in a do-while loop with a condition which has no direct counterpart in GLSL, use a while loop"
        )
    }

    @Test
    fun `should reject an early return from a lambda`() {
        check(
            "val a = x.let { if (b) return@let 1f; it }",
            "1:24 An early return from an inlined function is not supported in a shader, use if-else to make it the last expression"
        )
    }

    @Test
    fun `should reject classes which are not structures`() {
        check(
            "val a = A.B", declarations = "enum class A { B }",
            expected = arrayOf(
                "1:1 'A' cannot be used in a shader, because enums are not supported, use Int constants"
            )
        )
        check(
            "val a = A(1f)", declarations = "class A(var b: Float)",
            expected = arrayOf(
                "1:1 'A' cannot be used in a shader, because its property 'b' is mutable"
            )
        )
        check(
            "val a = A(1f)", declarations = "class A(b: Float) { val c = b }",
            expected = arrayOf(
                "1:1 'A' cannot be used in a shader, because the parameter 'b' of its constructor is not a property"
            )
        )
        check(
            "val a = A(1f) == A(2f)", declarations = "data class A(val b: Float)",
            expected = arrayOf(
                "1:9 Only numbers, vectors and matrices can be compared in a shader, compare the properties instead"
            )
        )
    }

    @Test
    fun `should reject the shader itself as a value`() {
        check("val a = this", "1:1 'Subject' cannot be used in a shader, because it has a supertype")
    }

    @Test
    fun `should reject an index out of bounds`() {
        check("val a = v[3]", "1:9 The index 3 is out of bounds, it has to be less than 3")
    }

    @Test
    fun `should reject identity`() {
        check("val a = x === 1f", "1:9 There is no identity in a shader, use == instead of ===")
    }

    @Test
    fun `should report all the errors at once and none of their consequences`() {
        check(
            """
            val a = 1.0
            val c = a * 2.0
            if (c > 1.0) { val s = "text" }
            val l = 1L
            """.trimIndent(),
            "1:1 'Double' is not supported in a shader, use Float",
            "2:1 'Double' is not supported in a shader, use Float",
            "3:16 'String' is not supported in a shader",
            "4:1 'Long' is not supported in a shader, use Int"
        )
    }

    @Test
    fun `should reject what is not a uniform`() {
        // when
        val errors = compile(
            """
            class A(@Uniform val a: Double, @Uniform var c: Float, val d: Float) : FragmentShader<Unit> {
                @Uniform val e = 1f
                override fun main(input: Unit) = Float4(d)
            }
            class B<T>(@Uniform val a: Float) : FragmentShader<Unit> {
                override fun main(input: Unit) = Float4(a)
            }
            """.trimIndent()
        ).errors

        // then
        assert(
            errors == listOf(
                "1:18 The uniform 'a' cannot be of the type Double, use Float, Int, Boolean, a vector, a matrix or Sampler2D",
                "1:42 The uniform 'c' has to be a val, create another instance to change it",
                "2:14 The uniform 'e' has to be declared in the primary constructor",
                "3:45 'd' has to be annotated with @Uniform to be used in a shader",
                "5:1 The shader 'B' cannot be generic"
            )
        )
    }

    @Test
    fun `should reject intrinsics without a concrete shader`() {
        // when
        val errors = compile(
            """
            class A : FragmentShader<Unit> { override fun main(input: Unit) = Float4(1f) }
            fun <S : FragmentShader<Unit>> generic() = glsl<S>()
            fun version(version: GlslVersion) = glsl<A>(version)
            val abstract = glsl<FragmentShader<Unit>>()
            """.trimIndent()
        ).errors

        // then
        assert(
            errors == listOf(
                "2:44 glsl() needs a concrete class instead of a type parameter",
                "3:45 The version has to be specified in place, e.g. GlslVersion.CORE_330, because the source is generated during the compilation",
                "4:16 'FragmentShader' is not a concrete shader class, glsl() needs one"
            )
        )
    }

    @Test
    fun `should reject discarding outside of a fragment`() {
        // when
        val errors = compile(
            """
            class A(@Uniform val a: Float) : VertexShader<Unit, Unit> {
                override fun main(input: Unit): VertexOutput<Unit> {
                    clip(a)
                    return VertexOutput(Float4(1f), Unit)
                }
            }
            fun clip(a: Float) { if (a < 0f) discard() }
            class B : UnlitMaterial {
                override fun MaterialFragment.material() = UnlitInputs()
                override fun MaterialVertex.materialVertex(inputs: MaterialVertexInputs): MaterialVertexInputs {
                    discard()
                    return inputs
                }
            }
            """.trimIndent()
        ).errors

        // then
        assert(
            errors == listOf(
                "7:34 Only a fragment can be discarded, not a vertex",
                "11:9 Only a fragment can be discarded, not a vertex"
            )
        )
    }

}
