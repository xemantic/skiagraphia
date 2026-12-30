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

class ScalarReplacementTest {

    @Test
    fun `should not create local vectors`() {
        // when
        val created = countCreatedVectors(
            """
            fun step(p: FloatArray, v: FloatArray, o: Int) {
                val attractor = Vec3f(0.1f, 0.2f, 0.3f)
                val position = Vec3f(p[o], p[o + 1], p[o + 2])
                val velocity = Vec3f(v[o], v[o + 1], v[o + 2])
                val toAttractor = attractor - position
                val force = toAttractor / (dot(toAttractor, toAttractor) + 0.1f)
                val newVelocity = (velocity + force * 0.01f) * 0.999f
                val newPosition = position + newVelocity * 0.01f
                p[o] = newPosition.x
                p[o + 1] = newPosition.y
                p[o + 2] = newPosition.z
                v[o] = newVelocity.x
                v[o + 1] = newVelocity.y
                v[o + 2] = newVelocity.z
            }
            fun result(): String {
                val p = floatArrayOf(1f, 2f, 3f)
                val v = floatArrayOf(0.5f, 0.25f, 0.125f)
                repeat(10) { step(p, v, 0) }
                return p.joinToString() + v.joinToString()
            }
            """
        )
        // then
        assert(created == 0)
    }

    @Test
    fun `should not create local matrices`() {
        // when
        val created = countCreatedVectors(
            """
            fun result(): Float {
                val m = Mat4f(
                    1f, 2f, 3f, 4f,
                    5f, 6f, 7f, 8f,
                    9f, 10f, 11f, 12f,
                    13f, 14f, 15f, 16f
                )
                val n = 2f * m + Mat4f(3f) * 0.5f - (-m) / 3f
                val v = n * Vec4f(1f, 2f, 3f, 1f) + m[2]
                val w = Mat3f(1f, 2f, 3f, 4f, 5f, 6f, 7f, 8f, 9f) * v.zyx
                return v.x + v.y * 3f + v.z * 5f + v.w * 7f + w.x * 11f + w.y * 13f + w.z * 17f
            }
            """
        )
        // then
        assert(created == 0)
    }

    @Test
    fun `should replace mutable vectors`() {
        // when
        val created = countCreatedVectors(
            """
            fun result(): Float {
                var a = Vec3f(1f, 2f, 3f)
                var b = Vec3f(4f, 5f, 6f)
                for (i in 0 until 5) {
                    val c = a
                    a = b.zxy * 0.5f
                    b = c + a
                    a += 0.1f
                    a = a.yzx
                }
                return a.x + a.y * 3f + a.z * 5f + b.x * 7f + b.y * 11f + b.z * 13f
            }
            """
        )
        // then
        assert(created == 0)
    }

    @Test
    fun `should replace the result of a condition`() {
        // when
        val created = countCreatedVectors(
            """
            fun pick(i: Int): Float {
                val a = Vec2f(1f, 2f)
                val b = if (i > 2) a * 2f else if (i > 1) Vec2f(i.toFloat()) else { val c = a + 3f; c.yx }
                return b.x + b.y * 3f
            }
            fun result(): String = listOf(pick(0), pick(1), pick(2), pick(3)).toString()
            """
        )
        // then
        assert(created == 0)
    }

    @Test
    fun `should create only the vector which is passed on`() {
        // when
        val created = countCreatedVectors(
            """
            fun move(p: Vec3f, v: Vec3f): Vec3f {
                val doubled = v * 2f
                val moved = p + doubled * 0.5f
                return moved.zyx + doubled
            }
            fun result(): String = move(Vec3f(1f, 2f, 3f), Vec3f(4f, 5f, 6f)).toString()
            """
        )
        // then the result of move() and its two arguments
        assert(created == 3)
    }

    @Test
    fun `should create a vector used as a whole once`() {
        // when
        val created = countCreatedVectors(
            """
            fun result(): String {
                val v = Vec3f(1f, 2f, 3f) + 1f
                val list = listOf(v, v, v)
                return list.toString() + v.x
            }
            """
        )
        // then
        assert(created == 1)
    }

    @Test
    fun `should convert between precisions without creating vectors`() {
        // when
        val compilation = assertSameResultOfOnePrecision(
            """
            fun result(): Float {
                val a = Vec3f(1f, 2f, 3f)
                val b = a.toVec3() * 0.1 + Vec3(1.0, 2.0, 3.0)
                val c = b.toVec3f() * a
                val m = Mat3(b, b * 2.0, b * 3.0).toMat3f() * c
                return m.x + m.y + m.z
            }
            """
        )
        // then
        assert(compilation.countCreatedVectors() == 0)
    }

    @Test
    fun `should keep the order of evaluation`() {
        // then
        assertSameResult(
            """
            val log = StringBuilder()
            fun f(x: Float): Float { log.append(x).append(' '); return x }
            fun v(x: Float): Vec3f { log.append("v").append(x).append(' '); return Vec3f(x, x + 1f, x + 2f) }
            fun result(): String {
                var a = 1f
                val p = Vec3f(f(1f), f(2f), f(3f)) * f(4f) + v(5f) / f(6f)
                val q = Vec3f(a, { a = 2f; a }(), a) - Vec3f(a)
                var w = Vec2f(1f, 2f)
                val r = w + { w = w * 3f; w }() + w
                val unused = v(7f) * f(8f)
                v(9f).x
                return log.toString() + p + q + r + w
            }
            """
        )
    }

    @Test
    fun `should replace vectors captured by a lambda`() {
        // then
        assertSameResult(
            """
            fun result(): String {
                var sum = Vec3f(0f)
                val step = Vec3f(1f, 2f, 3f)
                val add = { factor: Float -> sum += step * factor }
                add(1f)
                add(2f)
                listOf(3f, 4f).forEach { sum += step.zyx * it }
                fun local() = sum.x + step.y
                return "${'$'}{sum.x} ${'$'}{sum.y} ${'$'}{sum.z} ${'$'}{local()}"
            }
            """
        )
    }

    /** The JVM backend omits the initial value, when it is a default one, of what it takes for its own variable. */
    @Test
    fun `should initialize vectors changed by an inlined lambda in a loop`() {
        // when
        val created = countCreatedVectors(
            """
            fun result(): Float {
                val a = Vec3f(1f, 2f, 3f)
                var sum = Vec3f(0f)
                for (i in 0 until 4) {
                    floatArrayOf(1f, 2f).forEach { sum += a * it }
                }
                return sum.x + sum.y * 100f + sum.z * 10000f
            }
            """
        )
        // then
        assert(created == 0)
    }

    @Test
    fun `should replace vectors in every kind of declaration`() {
        // then
        assertSameResult(
            """
            val top = (Vec3f(1f, 2f, 3f) * 2f).y
            class C(val v: Vec3f = Vec3f(1f, 2f, 3f) * 3f) {
                val x = (v + 1f).x
                val y: Float
                init { val t = v.zxy * 2f; y = t.y }
                val z get() = (v * v).z
                fun f(w: Vec3f = v - 1f) = dot(w, v)
            }
            fun result(): String { val c = C(); return "${'$'}top ${'$'}{c.x} ${'$'}{c.y} ${'$'}{c.z} ${'$'}{c.f()}" }
            """
        )
    }

    @Test
    fun `should calculate the same with every function`() {
        // given
        val unary = listOf(
            "abs", "sign", "floor", "ceil", "trunc", "round", "fract", "exp", "log", "exp2", "log2", "sqrt",
            "inversesqrt", "radians", "degrees", "sin", "cos", "tan", "asin", "acos", "atan", "sinh", "cosh",
            "tanh", "asinh", "acosh", "atanh", "normalize", "-"
        )
        val binary = listOf("mod", "min", "max", "pow", "atan", "step", "reflect")
        val expressions = listOf(2, 3, 4).flatMap { size ->
            val (a, b, c) = listOf("a", "b", "c").map { "$it$size" }
            unary.map { "$it($a)" } +
                    binary.map { "$it($a, $b)" } +
                    listOf("+", "-", "*", "/").flatMap { listOf("$a $it $b", "$a $it s", "s $it $a") } +
                    listOf(
                        "mod($a, s)", "min($a, s)", "max($a, s)", "step(s, $a)",
                        "clamp($a, $b, $c)", "clamp($a, s, 0.7f)", "mix($a, $b, $c)", "mix($a, $b, s)",
                        "smoothstep($a, $b, $c)", "smoothstep(s, 0.9f, $a)", "faceforward($a, $b, $c)",
                        "refract($a, $b, s)", "Vec${size}f(s)", "vec${size}f(s)", "Vec${size}f(dot($a, $b))",
                        "Vec${size}f(length($a))", "Vec${size}f(distance($a, $b))", "Vec${size}f($a[1])"
                    )
        } + listOf(
            "cross(a3, b3)", "Vec3f(a2, s)", "Vec3f(s, a2)", "vec4f(a3, s)", "vec4f(s, a3)", "vec4f(a2, b2)",
            "a4.rgb", "a4.bgr", "a4.stp", "a2.yxyx", "a3.xz", "Vec2f(a4.r, a4.q)", "a3 * n3", "n3 * a3", "n4 * a4",
            "n4 * n4 * a4", "transpose(n4)[1]", "(n4 / s)[2]", "Mat4f(n3)[3]", "Mat3f(n4) * a3",
            "Vec4f(a4[0], a4[1], a4[2], a4[3])"
        )
        // then
        expressions.chunked(60).forEach { chunk ->
            assertSameResult(
                """
                fun calculate(s: Float): String {
                    val a4 = Vec4f(0.1f, 0.5f, -0.3f, 0.8f) * s
                    val b4 = Vec4f(0.6f, -0.2f, 0.9f, 0.4f) + s
                    val c4 = Vec4f(0.3f, 0.7f, 0.2f, 1.5f)
                    val a3 = a4.xyz
                    val b3 = b4.xyz
                    val c3 = c4.xyz
                    val a2 = a4.xy
                    val b2 = b4.xy
                    val c2 = c4.xy
                    val n3 = Mat3f(a3, b3, c3)
                    val n4 = Mat4f(a4, b4, c4, a4 + b4)
                    val results = StringBuilder()
                    ${chunk.joinToString("\n") { "run { val r = $it; results.append(r.x).append(' ').append(r.y).append(' ').append((r * 2f)).append('\\n') }" }}
                    return results.toString()
                }
                fun result(): String = calculate(1.7f) + calculate(-0.4f)
                """
            )
        }
    }

    /** Compiles the [source] with the replacement and without it, and returns the outcome of the former. */
    private fun assertSameResultOfOnePrecision(source: String): Compilation {
        val original = compile(source)
        assert(original.errors == emptyList<String>())
        val replaced = compile(source, scalarReplacement = true)
        assert(replaced.errors == emptyList<String>())
        val expected = original.run()
        val actual = replaced.run()
        assert(actual == expected)
        return replaced
    }

    /** Both precisions have to give the same number. */
    private fun countCreatedVectors(source: String): Int {
        val count = assertSameResult(source).countCreatedVectors()
        val doubleCount = assertSameResultOfOnePrecision(source.toDoublePrecision()).countCreatedVectors()
        assert(doubleCount == count)
        return count
    }

    private fun assertSameResult(source: String): Compilation {
        assertSameResultOfOnePrecision(source.toDoublePrecision())
        return assertSameResultOfOnePrecision(source)
    }

    private fun String.toDoublePrecision() = this
        .replace(Regex("""\b([Vv]ec[234]|[Mm]at[34])f\b"""), "$1")
        .replace(Regex("""(?<![\w.])(\d+\.\d+)f\b"""), "$1")
        .replace(Regex("""(?<![\w.])(\d+)f\b"""), "$1.0")
        .replace(Regex("""\bFloat\b"""), "Double")
        .replace("FloatArray", "DoubleArray")
        .replace("floatArrayOf", "doubleArrayOf")
        .replace("toFloat()", "toDouble()")

}
