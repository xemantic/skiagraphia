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
import com.xemantic.kotlin.test.sameAs
import kotlin.test.Test

class ExpressionTest {

    @Test
    fun `should convert integers mixed with floats`() {
        // when
        val glsl = translateExpression("i / 2f + 3 * x + i / 2")

        // then
        glsl sameAs "float(i) / 2.0 + 3.0 * x + float(i / 2)"
    }

    @Test
    fun `should convert integers compared with floats`() {
        // when
        val glsl = translateExpression("x > i")

        // then
        glsl sameAs "x > float(i)"
    }

    @Test
    fun `should print float literals`() {
        // then
        translateExpression("x + 1f") sameAs "x + 1.0"
        translateExpression("x + 1e10f") sameAs "x + 1.0E10"
        translateExpression("x + 1.5e-7f") sameAs "x + 1.5E-7"
        translateExpression("x - -1f") sameAs "x - -1.0"
        translateExpression("x + Float.MAX_VALUE") sameAs "x + 3.4028235E38"
        translateExpression("x + Float.POSITIVE_INFINITY") sameAs "x + uintBitsToFloat(0x7F800000u)"
    }

    @Test
    fun `should print integer literals`() {
        // then
        translateExpression("i + Int.MIN_VALUE") sameAs "i + (-2147483647 - 1)"
        translateExpression("i + 0xFF") sameAs "i + 255"
        translateExpression("- -i") sameAs "-(-i)"
    }

    @Test
    fun `should keep the grouping of operations`() {
        // then
        translateExpression("(x + 1f) * 2f") sameAs "(x + 1.0) * 2.0"
        translateExpression("x - (1f - x)") sameAs "x - (1.0 - x)"
        translateExpression("x + (1f + x)") sameAs "x + (1.0 + x)"
        translateExpression("x / (2f * x)") sameAs "x / (2.0 * x)"
        translateExpression("-(x + 1f)") sameAs "-(x + 1.0)"
        translateExpression("(v + 1f).x") sameAs "(v + 1.0).x"
        translateExpression("b && (x > 1f || x < 0f)") sameAs "b && (x > 1.0 || x < 0.0)"
        translateExpression("!(b || x > 1f)") sameAs "!(b || x > 1.0)"
        translateExpression("(if (b) 1f else 2f) + x") sameAs "(b ? 1.0 : 2.0) + x"
    }

    @Test
    fun `should not negate comparisons which are false for NaN`() {
        // then
        translateExpression("!(x < 1f)") sameAs "!(x < 1.0)"
        translateExpression("x != 1f") sameAs "x != 1.0"
    }

    @Test
    fun `should translate vectors and matrices`() {
        // then
        translateExpression("Vec4f(v, 1f)") sameAs "vec4(v, 1.0)"
        translateExpression("m * Vec4f(v, 1f)") sameAs "m * vec4(v, 1.0)"
        translateExpression("v.zyx + v.bgr.x") sameAs "v.zyx + v.bgr.x"
        translateExpression("v[2]") sameAs "v[2]"
        translateExpression("m[3][i]") sameAs "m[3][i]"
        translateExpression("2f * v / v.y - 1f") sameAs "2.0 * v / v.y - 1.0"
        translateExpression("Mat3f(v, v, v)") sameAs "mat3(v, v, v)"
        translateExpression("-v") sameAs "-v"
    }

    @Test
    fun `should translate factory functions like constructors`() {
        // then
        translateExpression("vec4f(v.rgb * x, 1f)") sameAs "vec4(v.rgb * x, 1.0)"
        translateExpression("vec2f(x) + vec2f(v.x, 1f)") sameAs "vec2(x) + vec2(v.x, 1.0)"
        translateExpression("vec3f(v.xy, 1f) + vec3f(x, v.xy)") sameAs "vec3(v.xy, 1.0) + vec3(x, v.xy)"
        translateExpression("vec4f(v.xy, v.xy) + vec4f(x, v)") sameAs "vec4(v.xy, v.xy) + vec4(x, v)"
        translateExpression("mat3f(m) * mat3f(v, v, v)") sameAs "mat3(m) * mat3(v, v, v)"
        translateExpression("mat4f(mat3f(1f)) * mat4f(1f)") sameAs "mat4(mat3(1.0)) * mat4(1.0)"
        translateExpression("vec4f(w = x, xyz = v)") sameAs "vec4(v, x)"
    }

    @Test
    fun `should call the same function regardless of the library it comes from`() {
        // then
        translateExpression("Vec3f(sin(x)) + sin(v)") sameAs "vec3(sin(x)) + sin(v)"
        translateExpression("Vec3f(max(x, 1f)) + max(v, 1f)") sameAs "vec3(max(x, 1.0)) + max(v, 1.0)"
    }

    @Test
    fun `should translate functions of the math library`() {
        // then
        translateExpression("mix(v, Vec3f(1f), x)") sameAs "mix(v, vec3(1.0), x)"
        translateExpression("smoothstep(0f, 1f, x)") sameAs "smoothstep(0.0, 1.0, x)"
        translateExpression("round(v)") sameAs "roundEven(v)"
    }

    @Test
    fun `should translate functions of Filament to GLSL which does not have them`() {
        // then
        translateExpression("HALF_PI * x") sameAs "1.5707964 * x"
        translateExpression("saturate(v)") sameAs "clamp(v, 0.0, 1.0)"
        translateExpression("max3(v)") sameAs "max(v.x, max(v.y, v.z))"
        translateExpression("min3(v)") sameAs "min(v.x, min(v.y, v.z))"
        translateExpression("mulMat4x4Float3(m, v)") sameAs "m * vec4(v, 1.0)"
        translateExpression("sq(x)") sameAs "x * x"
        translateExpression("luminance(v)") sameAs "dot(v, vec3(0.2126, 0.7152, 0.0722))"
        translateExpression("ycbcrToRgb(x, v.xy)") sameAs
                "(mat4(1.0, 1.0, 1.0, 0.0, 0.0, -0.3441, 1.772, 0.0, 1.402, -0.7141, 0.0, 0.0, " +
                "-0.701, 0.5291, -0.886, 1.0) * vec4(x, v.xy, 1.0)).rgb"
    }

    @Test
    fun `should evaluate the operands of Filament functions once`() {
        // when
        val glsl = translateBody("return Vec4f(inverseTonemapSRGB(v), pow4(sin(x))).toVec4()")

        // then
        glsl sameAs """
            void main() {
                vec3 value = pow(clamp(v, 0.0, 1.0), vec3(2.2));
                float value_1 = sin(x);
                float x2 = value_1 * value_1;
                fragColor = vec4((0.03 - 0.59 * value - sqrt(9.0E-4 + 1.3702 * value - 1.0127 * value * value)) / (-5.02 + 4.86 * value), x2 * x2);
            }

        """.trimIndent()
    }

    @Test
    fun `should evaluate the operand of a square once`() {
        // when
        val glsl = translateBody("return Vec4f(sq(sin(x))).toVec4()")

        // then
        glsl sameAs """
            void main() {
                float value = sin(x);
                fragColor = vec4(value * value);
            }

        """.trimIndent()
    }

    @Test
    fun `should translate functions of kotlin math`() {
        // then
        translateExpression("ln(x)") sameAs "log(x)"
        translateExpression("log(x, 3f)") sameAs "log(x) / log(3.0)"
        translateExpression("log10(x)") sameAs "log(x) / log(10.0)"
        translateExpression("atan2(x, 2f)") sameAs "atan(x, 2.0)"
        translateExpression("hypot(x, 2f)") sameAs "length(vec2(x, 2.0))"
        translateExpression("truncate(x)") sameAs "trunc(x)"
        translateExpression("round(x)") sameAs "roundEven(x)"
        translateExpression("x.roundToInt()") sameAs "int(floor(x + 0.5))"
        translateExpression("x.pow(1.5f)") sameAs "pow(x, 1.5)"
        translateExpression("x.pow(3)") sameAs "x * x * x"
        translateExpression("cbrt(x)") sameAs "sign(x) * pow(abs(x), 0.33333334)"
        translateExpression("PI.toFloat() * 2f") sameAs "3.1415927 * 2.0"
        translateExpression("(PI / 2).toFloat() * x") sameAs "1.5707964 * x"
    }

    @Test
    fun `should allow a negative base of an integer power`() {
        // when
        val glsl = translateBody("return Vec4f(x.pow(i)).toVec4()")

        // then
        glsl sameAs """
            float intPower(float x_1, int n) {
                if (n == 0) {
                    return 1.0;
                }
                float power = pow(abs(x_1), float(n));
                return x_1 < 0.0 && (n & 1) != 0 ? -power : power;
            }

            void main() {
                fragColor = vec4(intPower(x, i));
            }

        """.trimIndent()
    }

    @Test
    fun `should translate functions of the standard library`() {
        // then
        translateExpression("x.coerceIn(0f, 1f)") sameAs "clamp(x, 0.0, 1.0)"
        translateExpression("x.coerceAtLeast(0f)") sameAs "max(x, 0.0)"
        translateExpression("i.coerceAtMost(3)") sameAs "min(i, 3)"
        translateExpression("maxOf(x, 1f, 2f)") sameAs "max(max(x, 1.0), 2.0)"
        translateExpression("x in 0f..1f") sameAs "x >= 0.0 && x <= 1.0"
        translateExpression("i !in 0..<3") sameAs "!(i >= 0 && i < 3)"
        translateExpression("x.isNaN()") sameAs "isnan(x)"
        translateExpression("x.isFinite()") sameAs "!isnan(x) && !isinf(x)"
    }

    @Test
    fun `should translate operations on bits`() {
        // then
        translateExpression("i shl 2 or 1") sameAs "i << 2 | 1"
        translateExpression("i shr i") sameAs "i >> (i & 31)"
        translateExpression("i ushr 1") sameAs "int(uint(i) >> 1)"
        translateExpression("i and i.inv() xor 3") sameAs "i & ~i ^ 3"
        translateExpression("b xor (i > 3)") sameAs "b ^^ i > 3"
    }

    @Test
    fun `should take remainders with the sign which Kotlin gives them`() {
        // when
        val glsl = translateBody("return Vec4f((i % 3).toFloat(), i.mod(3).toFloat(), x % 3f, x.mod(3f)).toVec4()")

        // then
        glsl sameAs """
            int remainder(int a, int b_1) {
                return a - a / b_1 * b_1;
            }

            int modulus(int a, int b_1) {
                int r = a - a / b_1 * b_1;
                return r != 0 && r < 0 != b_1 < 0 ? r + b_1 : r;
            }

            float floatRemainder(float x_1, float y) {
                return x_1 - y * trunc(x_1 / y);
            }

            void main() {
                fragColor = vec4(float(remainder(i, 3)), float(modulus(i, 3)), floatRemainder(x, 3.0), mod(x, 3.0));
            }

        """.trimIndent()
    }

    @Test
    fun `should compare vectors the way equals does it`() {
        // when
        val glsl = translateBody("return if (v == Vec3f(0f)) Vec4f(0f).toVec4() else Vec4f(1f).toVec4()")

        // then
        glsl sameAs """
            bool isSame(float a, float b_1) {
                return a == b_1 || isnan(a) && isnan(b_1);
            }

            bool isSame_1(vec3 a, vec3 b_1) {
                return isSame(a.x, b_1.x) && isSame(a.y, b_1.y) && isSame(a.z, b_1.z);
            }

            void main() {
                fragColor = isSame_1(v, vec3(0.0)) ? vec4(0.0) : vec4(1.0);
            }

        """.trimIndent()
    }

    @Test
    fun `should evaluate operands from left to right`() {
        // when
        val glsl = translateBody(
            """
            var j = i
            val order = j++ + j * 2 + ++j
            return Vec4f(order.toFloat()).toVec4()
            """
        )

        // then
        glsl sameAs """
            void main() {
                int j = i;
                int unary = j;
                j = unary + 1;
                int value = unary + j * 2;
                j += 1;
                int order = value + j;
                fragColor = vec4(float(order));
            }

        """.trimIndent()
    }

    @Test
    fun `should evaluate the right side of a logical operator only when needed`() {
        // when
        val glsl = translateBody(
            """
            var j = i
            val c = b && j++ > 1 || x > 2f
            return Vec4f(if (c) 1f else j.toFloat()).toVec4()
            """
        )

        // then
        glsl sameAs """
            void main() {
                int j = i;
                bool condition = b;
                if (condition) {
                    int unary = j;
                    j = unary + 1;
                    condition = unary > 1;
                }
                bool c = condition || x > 2.0;
                fragColor = vec4(c ? 1.0 : float(j));
            }

        """.trimIndent()
    }

    @Test
    fun `should not change constants while translating`() {
        // when
        val glsl = translateBody(
            "return Vec4f(HALF, golden, Fibonacci.RATIO, 0f).toVec4()",
            """
            const val HALF = 0.5f
            private val golden = (1f + sqrt(5f)) / 2f
            object Fibonacci { val RATIO = golden * HALF }
            """
        )

        // then
        assert("float golden() {\n    return (1.0 + sqrt(5.0)) / 2.0;\n}" in glsl)
        assert("float RATIO() {\n    return golden() * 0.5;\n}" in glsl)
        assert("vec4(0.5, golden(), RATIO(), 0.0)" in glsl)
    }

    /** The point is to have it validated by glslang, that is why the expected text is not here. */
    @Test
    fun `should call every function of the math library with every type it accepts`() {
        // given
        val vectors = listOf("Vec2f(x)", "v", "Vec4f(x)")
        val matrices = listOf("m", "Mat3f(m)")
        val onVector = "abs sign floor ceil trunc fract round saturate sq exp log exp2 log2 sqrt inversesqrt length normalize " +
                "radians degrees sin cos tan asin acos atan sinh cosh tanh asinh acosh atanh"
        val onScalar = "trunc fract saturate sq pow4 pow5 exp2 log inversesqrt radians degrees"
        val onVectors = "min max mod pow step atan dot distance reflect"
        val onVectorAndScalar = "min max mod"
        val onThreeVectors = "clamp mix smoothstep faceforward"
        val calls = vectors.flatMap { a ->
            onVector.split(' ').map { "$it($a)" } +
                    onVectors.split(' ').map { "$it($a, $a)" } +
                    onVectorAndScalar.split(' ').map { "$it($a, x)" } +
                    onThreeVectors.split(' ').map { "$it($a, $a, $a)" } +
                    listOf(
                        "clamp($a, 0f, x)", "mix($a, $a, x)", "step(x, $a)", "smoothstep(0f, x, $a)", "refract($a, $a, x)"
                    )
        } + onScalar.split(' ').map { "$it(x)" } +
                listOf("mod(x, 2f)", "pow(x, 2f)", "step(x, 1f)", "mix(x, 1f, 2f)", "atan(x, 1f)", "clamp(x, 0f, 1f)") +
                matrices.flatMap { listOf("transpose($it)", "inverse($it)", "determinant($it)", "matrixCompMult($it, $it)") } +
                listOf(
                    "cross(v, v)", "max3(v)", "min3(v)", "mulMat3x3Float3(m, v)", "mulMat4x4Float3(m, v)",
                    "luminance(v)", "ycbcrToRgb(x, v.xy)", "inverseTonemap(v)", "inverseTonemapSRGB(v)"
                )

        // when
        val glsl = translateBody(
            calls.withIndex().joinToString("\n") { (index, call) -> "val r$index = $call" } + "\nreturn Vec4f(1f).toVec4()"
        )

        // then
        assert(calls.indices.all { " r$it = " in glsl })
    }

}
