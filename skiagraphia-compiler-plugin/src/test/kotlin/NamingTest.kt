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

class NamingTest {

    @Test
    fun `should rename what is reserved in GLSL`() {
        // when
        val glsl = translateBody(
            """
            val input = 1.0
            val vec3 = 2.0
            val texture = 3.0
            val gl_x = 4.0
            val a__b = 5.0
            val `my name` = 6.0
            val żółć = 7.0
            return Vec4(input + vec3, texture + gl_x, a__b + `my name`, żółć)
            """
        )

        // then
        glsl sameAs """
            void main() {
                float input_1 = 1.0;
                float vec3_1 = 2.0;
                float texture_1 = 3.0;
                float x_gl_x = 4.0;
                float a_b = 5.0;
                float my_name = 6.0;
                float x_1 = 7.0;
                fragColor = vec4(input_1 + vec3_1, texture_1 + x_gl_x, a_b + my_name, x_1);
            }

        """.trimIndent()
    }

    @Test
    fun `should not shadow anything`() {
        // when
        val glsl = translateBody(
            """
            val x = this.x * 2.0
            val scale = scale(x)
            if (b) {
                val v = scale + x
                return Vec4(scale(v))
            }
            return Vec4(this.v.toVec3(), scale)
            """,
            "fun scale(b: Double) = b * 2.0"
        )

        // then
        glsl sameAs """
            float scale(float b_1) {
                return b_1 * 2.0;
            }

            void main() {
                float x_1 = x * 2.0;
                float scale_1 = scale(x_1);
                if (b) {
                    float v_1 = scale_1 + x_1;
                    fragColor = vec4(scale(v_1));
                    return;
                }
                fragColor = vec4(v, scale_1);
            }

        """.trimIndent()
    }

    @Test
    fun `should tell a uniform from a varying of the same name`() {
        // when
        val glsl = translate(
            """
            class Varyings(val color: Vec3)
            class Subject(@Uniform val color: Vec3, @Uniform val v_color: Double, @Uniform val main: Double) : FragmentShader<Varyings> {
                override fun main(input: Varyings) = Vec4(color * input.color, v_color * main)
            }
            """.trimIndent()
        )

        // then
        assert("in vec3 v_color;" in glsl)
        assert("uniform vec3 color;" in glsl)
        assert("uniform float v_color_1;" in glsl)
        assert("uniform float main_1;" in glsl)
        assert("fragColor = vec4(color * v_color, v_color_1 * main_1);" in glsl)
    }

    @Test
    fun `should not collide with macros of Filament`() {
        // when
        val mat = translate(
            """
            class Subject(@Uniform val PI: Double, @Uniform val material: Double) : UnlitMaterial {
                override fun MaterialFragment.material(): UnlitInputs {
                    val HIGHP = PI * material
                    return UnlitInputs(baseColor = Vec4(HIGHP))
                }
            }
            """.trimIndent()
        )

        // then
        assert("name : \"PI_1\"," in mat)
        assert("name : \"material_1\"," in mat)
        assert("highp float HIGHP_1 = materialParams.PI_1 * materialParams.material_1;" in mat)
    }

    @Test
    fun `should not collide with functions of Filament`() {
        // when
        val mat = translate(
            """
            class Subject(@Uniform val c: Vec3) : UnlitMaterial {
                override fun MaterialFragment.material(): UnlitInputs {
                    val luminance = luminance(c)
                    return UnlitInputs(baseColor = Vec4(luminance + luminance(c * 2.0) + ycbcrToRgb(c)))
                }
                private fun ycbcrToRgb(c: Vec3) = c.x
            }
            """.trimIndent()
        )

        // then
        assert("float luminance_1 = luminance(materialParams.c);" in mat)
        assert("vec4(luminance_1 + luminance(materialParams.c * 2.0) + subject_ycbcrToRgb(materialParams.c))" in mat)
    }

    /** Without quotes, matc takes these names for literals of JSON. */
    @Test
    fun `should accept any name of a parameter of a material`() {
        // when
        val mat = translate(
            """
            class Subject(@Uniform val n: Double, @Uniform val t: Double, @Uniform val `null`: Double) : UnlitMaterial {
                override fun MaterialFragment.material() = UnlitInputs(baseColor = Vec4(n + t + `null`))
            }
            """.trimIndent()
        )

        // then
        assert("name : \"n\"," in mat)
        assert("name : \"null\"," in mat)
    }

}
