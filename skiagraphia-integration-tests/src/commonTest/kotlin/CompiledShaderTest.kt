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

package com.xemantic.skiagraphia.test

import com.xemantic.kotlin.test.assert
import com.xemantic.kotlin.test.sameAs
import com.xemantic.skiagraphia.filament.LitInputs
import com.xemantic.skiagraphia.filament.LitMaterial
import com.xemantic.skiagraphia.filament.MaterialFragment
import com.xemantic.skiagraphia.filament.filamentMaterial
import com.xemantic.skiagraphia.math.Float2
import com.xemantic.skiagraphia.math.Float3
import com.xemantic.skiagraphia.math.Float3x3
import com.xemantic.skiagraphia.math.Float4
import com.xemantic.skiagraphia.math.Float4x4
import com.xemantic.skiagraphia.shader.FragmentShader
import com.xemantic.skiagraphia.shader.GlslVersion
import com.xemantic.skiagraphia.shader.Sampler2D
import com.xemantic.skiagraphia.shader.Uniform
import com.xemantic.skiagraphia.shader.UniformBinder
import com.xemantic.skiagraphia.shader.VertexOutput
import com.xemantic.skiagraphia.shader.VertexShader
import com.xemantic.skiagraphia.shader.glsl
import com.xemantic.skiagraphia.shader.texture
import kotlin.math.sqrt
import kotlin.test.Test

/** Shows that the compiler plugin works in every backend of the compiler. */
class CompiledShaderTest {

    class Attributes(val position: Float3, val uv: Float2)

    class Varyings(val uv: Float2)

    class Quad(
        @Uniform val transform: Float4x4
    ) : VertexShader<Attributes, Varyings> {

        override fun main(input: Attributes) = VertexOutput(
            position = transform * Float4(input.position, 1f),
            varyings = Varyings(input.uv)
        )

    }

    class Vignette(
        @Uniform val image: Sampler2D,
        @Uniform val strength: Float
    ) : FragmentShader<Varyings> {

        override fun main(input: Varyings): Float4 {
            var color = texture(image, input.uv)
            for (i in 0..<2) color *= fade(input.uv.x)
            return color
        }

        private fun fade(x: Float) = 1f - strength * sqrt(x)

    }

    class Rim(@Uniform val color: Float3) : LitMaterial {
        override fun MaterialFragment.material() =
            LitInputs(baseColor = Float4(color * (1f - getNdotV()), 1f))
    }

    @Test
    fun `should replace glsl with the source`() {
        // when
        val vertex = glsl<Quad>()
        val fragment = glsl<Vignette>(GlslVersion.CORE_330)

        // then
        vertex sameAs """
            #version 300 es

            uniform mat4 transform;

            layout(location = 0) in vec3 a_position;
            layout(location = 1) in vec2 a_uv;

            out vec2 v_uv;

            void main() {
                gl_Position = transform * vec4(a_position, 1.0);
                v_uv = a_uv;
            }

        """.trimIndent()
        fragment sameAs """
            #version 330 core

            uniform highp sampler2D image;
            uniform float strength;

            in vec2 v_uv;

            layout(location = 0) out vec4 fragColor;

            float fade(float x) {
                return 1.0 - strength * sqrt(x);
            }

            void main() {
                vec4 color = texture(image, v_uv);
                for (int i = 0; i < 2; i++) {
                    color *= fade(v_uv.x);
                }
                fragColor = color;
            }

        """.trimIndent()
    }

    @Test
    fun `should replace filamentMaterial with the source`() {
        // when
        val material = filamentMaterial<Rim>()

        // then
        material sameAs """
            material {
                name : "Rim",
                shadingModel : lit,
                parameters : [
                    { type : float3, name : "color", precision : high }
                ]
            }

            fragment {
                void material(inout MaterialInputs material) {
                    prepareMaterial(material);
                    material.baseColor = vec4(materialParams.color * (1.0 - getNdotV()), 1.0);
                }
            }

        """.trimIndent()
    }

    @Test
    fun `should run the same shader on the CPU`() {
        // given
        val shader = Vignette(image = { uv -> Float4(uv, 0f, 1f) }, strength = 0.5f)

        // when
        val color = shader.main(Varyings(uv = Float2(0.25f, 1f)))

        // then
        assert(color == Float4(0.140625f, 0.5625f, 0f, 0.5625f))
    }

    @Test
    fun `should bind uniforms`() {
        // given
        val image = Sampler2D { Float4(1f) }
        val shader = Vignette(image, strength = 0.5f)
        val bound = mutableMapOf<String, Any>()

        // when
        shader.bindUniforms(object : UniformBinder {
            override fun bind(name: String, value: Float) { bound[name] = value }
            override fun bind(name: String, value: Int) = Unit
            override fun bind(name: String, value: Boolean) = Unit
            override fun bind(name: String, value: Float2) = Unit
            override fun bind(name: String, value: Float3) = Unit
            override fun bind(name: String, value: Float4) = Unit
            override fun bind(name: String, value: Float3x3) = Unit
            override fun bind(name: String, value: Float4x4) = Unit
            override fun bind(name: String, value: Sampler2D) { bound[name] = value }
        })

        // then
        assert(bound == mapOf("image" to image, "strength" to 0.5f))
    }

}
