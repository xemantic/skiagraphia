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

import com.xemantic.kotlin.test.sameAs
import kotlin.test.Test

class FunctionTest {

    @Test
    fun `should emit functions once and before they are called`() {
        // when
        val glsl = translateBody(
            "return Vec4f(outer(x) + inner(x) + outer(2f)).toVec4()",
            """
            fun outer(a: Float) = inner(a) * 2f
            fun inner(a: Float) = a + 1f
            fun unused(a: Float) = a
            """
        )

        // then
        glsl sameAs """
            float inner(float a) {
                return a + 1.0;
            }

            float outer(float a) {
                return inner(a) * 2.0;
            }

            void main() {
                fragColor = vec4(outer(x) + inner(x) + outer(2.0));
            }

        """.trimIndent()
    }

    @Test
    fun `should tell overloads apart`() {
        // when
        val glsl = translateBody(
            "return Vec4f(luma(v) + luma(x) + luma(i)).toVec4()",
            """
            fun luma(c: Vec3f) = c.x
            fun luma(c: Float) = c
            fun luma(c: Int) = c * 1f
            """
        )

        // then
        glsl sameAs """
            float luma(vec3 c) {
                return c.x;
            }

            float luma_1(float c) {
                return c;
            }

            float luma_2(int c) {
                return float(c) * 1.0;
            }

            void main() {
                fragColor = vec4(luma(v) + luma_1(x) + luma_2(i));
            }

        """.trimIndent()
    }

    @Test
    fun `should pass receivers as the first parameter`() {
        // when
        val glsl = translateBody(
            "return Vec4f(v.desaturated(0.5f) * v.brightness, 1f).toVec4()",
            """
            private fun Vec3f.desaturated(amount: Float) = mix(this, Vec3f(brightness), amount)
            private val Vec3f.brightness get() = (r + g + b) / 3f
            """
        )

        // then
        glsl sameAs """
            float brightness(vec3 self) {
                return (self.r + self.g + self.b) / 3.0;
            }

            vec3 desaturated(vec3 self, float amount) {
                return mix(self, vec3(brightness(self)), amount);
            }

            void main() {
                fragColor = vec4(desaturated(v, 0.5) * brightness(v), 1.0);
            }

        """.trimIndent()
    }

    @Test
    fun `should pass default and named arguments`() {
        // when
        val glsl = translateBody(
            "return Vec4f(area(2f), area(height = 3f, width = x), area(x, scale = sin(x)), area(sin(x))).toVec4()",
            "fun area(width: Float, height: Float = width * 2f, scale: Float = 1f) = width * height * scale"
        )

        // then
        glsl sameAs """
            float area(float width, float height, float scale) {
                return width * height * scale;
            }

            void main() {
                float value = sin(x);
                fragColor = vec4(area(2.0, 2.0 * 2.0, 1.0), area(x, 3.0, 1.0), area(x, x * 2.0, sin(x)), area(value, value * 2.0, 1.0));
            }

        """.trimIndent()
    }

    @Test
    fun `should translate functions without a result`() {
        // when
        val glsl = translateBody(
            "clip(x)\nreturn Vec4f(1f).toVec4()",
            """
            fun clip(a: Float) {
                if (a > 1f) return
                if (a < 0f) discard()
            }
            """
        )

        // then
        glsl sameAs """
            void clip(float a) {
                if (a > 1.0) {
                    return;
                }
                if (a < 0.0) {
                    discard;
                }
            }

            void main() {
                clip(x);
                fragColor = vec4(1.0);
            }

        """.trimIndent()
    }

    @Test
    fun `should translate local functions which capture nothing`() {
        // when
        val glsl = translateBody("fun half(a: Float) = a / 2f\nreturn Vec4f(half(x)).toVec4()")

        // then
        glsl sameAs """
            float half_1(float a) {
                return a / 2.0;
            }

            void main() {
                fragColor = vec4(half_1(x));
            }

        """.trimIndent()
    }

    @Test
    fun `should turn classes into structures`() {
        // when
        val glsl = translateBody(
            """
            val ray = Ray(origin = v, direction = normalize(v))
            val moved = ray.copy(origin = ray.at(x))
            val (origin, direction) = moved
            return Vec4f(origin + direction, Hit(ray, 1f).ray.origin.x).toVec4()
            """,
            """
            data class Ray(val origin: Vec3f, val direction: Vec3f) {
                fun at(distance: Float) = origin + direction * distance
            }
            class Hit(val ray: Ray, val distance: Float)
            class Unused(val a: Float)
            """
        )

        // then
        glsl sameAs """
            struct Ray {
                vec3 origin;
                vec3 direction;
            };

            struct Hit {
                Ray ray;
                float distance_1;
            };

            vec3 at(Ray self, float distance_1) {
                return self.origin + self.direction * distance_1;
            }

            void main() {
                Ray ray = Ray(v, normalize(v));
                Ray moved = Ray(at(ray, x), ray.direction);
                vec3 origin = moved.origin;
                vec3 direction = moved.direction;
                fragColor = vec4(origin + direction, Hit(ray, 1.0).ray.origin.x);
            }

        """.trimIndent()
    }

    @Test
    fun `should call functions of objects and interfaces implemented by the shader`() {
        // when
        val glsl = translate(
            """
            interface Fog { val density: Float; fun fog(d: Float) = exp(-d * density) }
            object Tone { fun map(c: Float) = c / (1f + c) }
            class Subject(@Uniform override val density: Float) : FragmentShader<Unit>, Fog {
                override fun main(input: Unit) = Vec4f(Tone.map(fog(2f)) + tint).toVec4()
                companion object { val tint = Vec3f(0.5f).x }
            }
            """.trimIndent()
        ).substringAfter("out vec4 fragColor;\n\n")

        // then
        glsl sameAs """
            float map(float c) {
                return c / (1.0 + c);
            }

            float fog(float d) {
                return exp(-d * density);
            }

            float tint() {
                return vec3(0.5).x;
            }

            void main() {
                fragColor = vec4(map(fog(2.0)) + tint());
            }

        """.trimIndent()
    }

}
