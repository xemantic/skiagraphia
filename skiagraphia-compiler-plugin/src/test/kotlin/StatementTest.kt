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

class StatementTest {

    private fun translateStatements(body: String, declarations: String = "") =
        translateBody(body, declarations)
            .substringAfter("void main() {\n")
            .removeSuffix("}\n")
            .trimIndent()

    @Test
    fun `should translate variables and compound assignments`() {
        // when
        val glsl = translateStatements(
            """
            var a = x
            a += 1f
            a *= a - 1f
            a = 1f - a
            a++
            var c: Float
            c = a
            return Vec4f(c).toVec4()
            """
        )

        // then
        glsl sameAs """
            float a = x;
            a += 1.0;
            a *= a - 1.0;
            a = 1.0 - a;
            a += 1.0;
            float c;
            c = a;
            fragColor = vec4(c);
        """.trimIndent()
    }

    @Test
    fun `should use the ternary operator only for simple values`() {
        // when
        val glsl = translateStatements(
            """
            val a = if (b) 1f else 2f
            val c = if (b) { val t = x * 2f; t * t } else 0f
            return Vec4f(a + c).toVec4()
            """
        )

        // then
        glsl sameAs """
            float a = b ? 1.0 : 2.0;
            float c;
            if (b) {
                float t = x * 2.0;
                c = t * t;
            } else {
                c = 0.0;
            }
            fragColor = vec4(a + c);
        """.trimIndent()
    }

    @Test
    fun `should not use the ternary operator for structures`() {
        // given WebGL rejects it, although it is correct in GLSL ES 3.00
        val declarations = """
            class Hit(val point: Vec3f, val distance: Float)
            fun nearest(isFirst: Boolean, first: Hit, second: Hit): Hit = if (isFirst) first else second
        """

        // when
        val glsl = translateBody(
            """
            val hit = Hit(v, x)
            val local = if (b) hit else Hit(v, 1f)
            return Vec4f(nearest(b, hit, local).point, 1f).toVec4()
            """,
            declarations
        )

        // then
        assert("?" !in glsl)
    }

    @Test
    fun `should translate when with a subject`() {
        // when
        val glsl = translateStatements(
            """
            val a = when (i) {
                0 -> 1f
                1, 2 -> 2f
                in 3..5 -> 3f
                else -> 4f
            }
            return when (i % 2 == 0) {
                true -> Vec4f(a).toVec4()
                false -> Vec4f(-a).toVec4()
            }
            """
        )

        // then
        glsl sameAs """
            float a;
            if (i == 0) {
                a = 1.0;
            } else if (i == 1 || i == 2) {
                a = 2.0;
            } else if (i >= 3 && i <= 5) {
                a = 3.0;
            } else {
                a = 4.0;
            }
            bool subject = remainder(i, 2) == 0;
            fragColor = subject == true ? vec4(a) : vec4(-a);
        """.trimIndent()
    }

    @Test
    fun `should translate when without a value`() {
        // when
        val glsl = translateStatements(
            """
            var a = 0f
            when {
                x > 1f -> a = 1f
                b -> a += 2f
            }
            return Vec4f(a).toVec4()
            """
        )

        // then
        glsl sameAs """
            float a = 0.0;
            if (x > 1.0) {
                a = 1.0;
            } else if (b) {
                a += 2.0;
            }
            fragColor = vec4(a);
        """.trimIndent()
    }

    @Test
    fun `should return early`() {
        // when
        val glsl = translateStatements(
            """
            if (b) return Vec4f(1f).toVec4()
            val a = if (x > 1f) x else return Vec4f(0f).toVec4()
            return Vec4f(a).toVec4()
            """
        )

        // then
        glsl sameAs """
            if (b) {
                fragColor = vec4(1.0);
                return;
            }
            float a;
            if (x > 1.0) {
                a = x;
            } else {
                fragColor = vec4(0.0);
                return;
            }
            fragColor = vec4(a);
        """.trimIndent()
    }

    @Test
    fun `should count in all the ways a range can be expressed`() {
        // when
        val glsl = translateStatements(
            """
            var s = 0
            for (k in 0..3) s += k
            for (k in 0..<3) s += k
            for (k in 0 until i + 1) s += k
            for (k in 3 downTo 0) s += k
            for (k in 0..9 step 3) s += k
            for (k in 9 downTo 0 step 2) s += k
            return Vec4f(s.toFloat()).toVec4()
            """
        )

        // then
        glsl sameAs """
            int s = 0;
            for (int k = 0; k <= 3; k++) {
                s += k;
            }
            for (int k = 0; k < 3; k++) {
                s += k;
            }
            for (int k = 0; k < i + 1; k++) {
                s += k;
            }
            for (int k = 3; k >= 0; k--) {
                s += k;
            }
            for (int k = 0; k <= 9; k += 3) {
                s += k;
            }
            for (int k = 9; k >= 0; k -= 2) {
                s += k;
            }
            fragColor = vec4(float(s));
        """.trimIndent()
    }

    @Test
    fun `should evaluate the end of a range once`() {
        // when
        val glsl = translateStatements(
            """
            var n = i
            for (k in 0..<n) n++
            return Vec4f(n.toFloat()).toVec4()
            """
        )

        // then
        glsl sameAs """
            int n = i;
            int end = n;
            for (int k = 0; k < end; k++) {
                n += 1;
            }
            fragColor = vec4(float(n));
        """.trimIndent()
    }

    @Test
    fun `should break and continue`() {
        // when
        val glsl = translateStatements(
            """
            var s = 0f
            for (k in 0..<9) {
                if (k == i) continue
                s += k
                if (s > x) break
            }
            return Vec4f(s).toVec4()
            """
        )

        // then
        glsl sameAs """
            float s = 0.0;
            for (int k = 0; k < 9; k++) {
                if (k == i) {
                    continue;
                }
                s += float(k);
                if (s > x) {
                    break;
                }
            }
            fragColor = vec4(s);
        """.trimIndent()
    }

    @Test
    fun `should translate while loops`() {
        // when
        val glsl = translateStatements(
            """
            var a = i
            while (a > 10) a /= 2
            while (a++ < 5) { }
            do a -= 1 while (a > 3)
            do { val c = a * 2; a = c - 9 } while (c > 3)
            return Vec4f(a.toFloat()).toVec4()
            """
        )

        // then
        glsl sameAs """
            int a = i;
            while (a > 10) {
                a /= 2;
            }
            while (true) {
                int unary = a;
                a = unary + 1;
                if (!(unary < 5)) {
                    break;
                }
            }
            do {
                a -= 1;
            } while (a > 3);
            while (true) {
                int c = a * 2;
                a = c - 9;
                if (!(c > 3)) {
                    break;
                }
            }
            fragColor = vec4(float(a));
        """.trimIndent()
    }

    @Test
    fun `should inline lambdas of the standard library`() {
        // when
        val glsl = translateStatements(
            """
            var s = 0f
            repeat(3) { s += it }
            (0..<3).forEach { k -> if (k == 1) return@forEach; s += k }
            val a = v.let { it * 2f }.run { x + y }
            val c = with(v) { x * z }
            val d = sin(x).also { s += it }
            return Vec4f(s, a, c, d).toVec4()
            """
        )

        // then
        glsl sameAs """
            float s = 0.0;
            for (int it = 0; it < 3; it++) {
                s += float(it);
            }
            for (int k = 0; k < 3; k++) {
                if (k == 1) {
                    continue;
                }
                s += float(k);
            }
            vec3 self = v * 2.0;
            float a = self.x + self.y;
            float c = v.x * v.z;
            float it = sin(x);
            s += it;
            float d = it;
            fragColor = vec4(s, a, c, d);
        """.trimIndent()
    }

    @Test
    fun `should keep the value of a variable which changes after it is bound`() {
        // when
        val glsl = translateStatements(
            """
            var a = x
            val c = a.let { a = 2f; it }
            return Vec4f(a, c, 0f, 0f).toVec4()
            """
        )

        // then
        glsl sameAs """
            float a = x;
            float it = a;
            a = 2.0;
            float c = it;
            fragColor = vec4(a, c, 0.0, 0.0);
        """.trimIndent()
    }

    @Test
    fun `should inline functions with lambda parameters`() {
        // when
        val glsl = translateStatements(
            """
            val s = accumulate(4) { k -> v[k % 3] * k }
            return Vec4f(s).toVec4()
            """,
            """
            inline fun accumulate(count: Int, term: (Int) -> Float): Float {
                var sum = 0f
                for (k in 0..<count) sum += term(k)
                return sum
            }
            """
        )

        // then
        glsl sameAs """
            float sum = 0.0;
            for (int k = 0; k < 4; k++) {
                sum += v[remainder(k, 3)] * float(k);
            }
            float s = sum;
            fragColor = vec4(s);
        """.trimIndent()
    }

    @Test
    fun `should discard a fragment`() {
        // when
        val glsl = translateStatements(
            """
            if (x < 0.5f) discard()
            return Vec4f(x).toVec4()
            """
        )

        // then
        glsl sameAs """
            if (x < 0.5) {
                discard;
            }
            fragColor = vec4(x);
        """.trimIndent()
    }

    @Test
    fun `should discard a fragment inside an expression`() {
        // when
        val glsl = translateStatements(
            """
            val a = if (b) x else discard()
            return Vec4f(a).toVec4()
            """
        )

        // then
        glsl sameAs """
            float a;
            if (b) {
                a = x;
            } else {
                discard;
            }
            fragColor = vec4(a);
        """.trimIndent()
    }

    @Test
    fun `should not move a call which may discard the fragment`() {
        // when
        val glsl = translateStatements(
            "return Vec4f(if (b) opaque(x) else 1f).toVec4()",
            "fun opaque(a: Float): Float { if (a == 0f) discard(); return a }"
        )

        // then
        assert(
            glsl == """
            float value;
            if (b) {
                float value_1 = opaque(x);
                value = value_1;
            } else {
                value = 1.0;
            }
            fragColor = vec4(value);
            """.trimIndent()
        )
    }

}
