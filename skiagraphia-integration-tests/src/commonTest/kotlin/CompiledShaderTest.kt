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
import com.xemantic.skiagraphia.math.Mat3f
import com.xemantic.skiagraphia.math.Mat4
import com.xemantic.skiagraphia.math.Mat4f
import com.xemantic.skiagraphia.math.Vec2
import com.xemantic.skiagraphia.math.Vec2f
import com.xemantic.skiagraphia.math.Vec3
import com.xemantic.skiagraphia.math.Vec3f
import com.xemantic.skiagraphia.math.Vec4
import com.xemantic.skiagraphia.math.Vec4f
import com.xemantic.skiagraphia.math.rgb
import com.xemantic.skiagraphia.math.times
import com.xemantic.skiagraphia.math.toVec4
import com.xemantic.skiagraphia.math.vec4f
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

    class Attributes(val position: Vec3, val uv: Vec2)

    class Varyings(val uv: Vec2)

    class Quad(
        @Uniform val transform: Mat4
    ) : VertexShader<Attributes, Varyings> {

        override fun main(input: Attributes) = VertexOutput(
            position = transform * Vec4(input.position, 1.0),
            varyings = Varyings(input.uv)
        )

    }

    class Vignette(
        @Uniform val image: Sampler2D,
        @Uniform val strength: Double
    ) : FragmentShader<Varyings> {

        override fun main(input: Varyings): Vec4 {
            var color = texture(image, input.uv)
            for (i in 0..<2) color *= fade(input.uv.x)
            return color
        }

        private fun fade(x: Double) = 1.0 - strength * sqrt(x)

    }

    class Rim(@Uniform val color: Vec3) : LitMaterial {
        override fun MaterialFragment.material() =
            LitInputs(baseColor = Vec4(color * (1.0 - getNdotV()), 1.0))
    }

    class FloatVaryings(val uv: Vec2f)

    class FloatVignette(
        @Uniform val image: Sampler2D,
        @Uniform val strength: Float,
        @Uniform val tint: Vec3f
    ) : FragmentShader<FloatVaryings> {

        override fun main(input: FloatVaryings): Vec4 {
            var color = texture(image, input.uv).rgb * tint
            for (i in 0..<2) color *= 1f - strength * sqrt(input.uv.x)
            return vec4f(color, 1f).toVec4()
        }

    }

    @Test
    fun `should translate floats`() {
        // when
        val glsl = glsl<FloatVignette>(GlslVersion.CORE_330)

        // then
        glsl sameAs """
            #version 330 core

            uniform highp sampler2D image;
            uniform float strength;
            uniform vec3 tint;

            in vec2 v_uv;

            layout(location = 0) out vec4 fragColor;

            void main() {
                vec3 color = texture(image, v_uv).rgb * tint;
                for (int i = 0; i < 2; i++) {
                    color *= 1.0 - strength * sqrt(v_uv.x);
                }
                fragColor = vec4(color, 1.0);
            }

        """.trimIndent()
    }

    @Test
    fun `should run a shader using floats on the CPU`() {
        // given
        val shader = FloatVignette(image = { uv -> Vec4(uv, 0.0, 1.0) }, strength = 0.5f, tint = Vec3f(1f, 0.5f, 1f))

        // when
        val color = shader.main(FloatVaryings(uv = Vec2f(0.25f, 1f)))

        // then
        assert(color == Vec4(0.140625, 0.28125, 0.0, 1.0))
    }

    @Test
    fun `should bind floats`() {
        // given
        val shader = FloatVignette(image = { Vec4(1.0) }, strength = 0.5f, tint = Vec3f(1f, 0.5f, 0.25f))
        val bound = mutableMapOf<String, Any>()

        // when
        shader.bindUniforms(object : UniformBinder {
            override fun bind(name: String, value: Float) { bound[name] = value }
            override fun bind(name: String, value: Int) = Unit
            override fun bind(name: String, value: Boolean) = Unit
            override fun bind(name: String, value: Vec2f) = Unit
            override fun bind(name: String, value: Vec3f) { bound[name] = value }
            override fun bind(name: String, value: Vec4f) = Unit
            override fun bind(name: String, value: Mat3f) = Unit
            override fun bind(name: String, value: Mat4f) = Unit
            override fun bind(name: String, value: Sampler2D) = Unit
        })

        // then
        assert(bound == mapOf<String, Any>("strength" to 0.5f, "tint" to Vec3f(1f, 0.5f, 0.25f)))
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
        val shader = Vignette(image = { uv -> Vec4(uv, 0.0, 1.0) }, strength = 0.5)

        // when
        val color = shader.main(Varyings(uv = Vec2(0.25, 1.0)))

        // then
        assert(color == Vec4(0.140625, 0.5625, 0.0, 0.5625))
    }

    @Test
    fun `should bind uniforms`() {
        // given
        val image = Sampler2D { Vec4(1.0) }
        val shader = Vignette(image, strength = 0.5)
        val bound = mutableMapOf<String, Any>()

        // when
        shader.bindUniforms(object : UniformBinder {
            override fun bind(name: String, value: Float) { bound[name] = value }
            override fun bind(name: String, value: Int) = Unit
            override fun bind(name: String, value: Boolean) = Unit
            override fun bind(name: String, value: Vec2f) = Unit
            override fun bind(name: String, value: Vec3f) = Unit
            override fun bind(name: String, value: Vec4f) = Unit
            override fun bind(name: String, value: Mat3f) = Unit
            override fun bind(name: String, value: Mat4f) = Unit
            override fun bind(name: String, value: Sampler2D) { bound[name] = value }
        })

        // then
        assert(bound == mapOf("image" to image, "strength" to 0.5f))
    }

}
