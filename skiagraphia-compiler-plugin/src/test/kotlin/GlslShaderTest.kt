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

class GlslShaderTest {

    private val shaders = """
        class Attributes(
            val position: Float3, val transform: Float4x4, val uv: Float2, @VertexId val id: Int
        )
        class Varyings(
            val uv: Float2, val layer: Int, @FragCoord val coord: Float4 = Float4(0f),
            @FrontFacing val isFront: Boolean = true
        )
        class Projection(@Uniform val viewProjection: Float4x4) : VertexShader<Attributes, Varyings> {
            override fun main(input: Attributes) = VertexOutput(
                position = viewProjection * input.transform * Float4(input.position, 1f),
                varyings = Varyings(uv = input.uv, layer = input.id / 3),
                pointSize = 2f
            )
        }
        class Textured(@Uniform val albedo: Sampler2D, @Uniform val time: Float) : FragmentShader<Varyings> {
            override fun main(input: Varyings): Float4 {
                val color = texture(albedo, input.uv + time) + textureLod(albedo, input.uv, 1f)
                return if (input.isFront) color * input.coord.z else Float4(input.layer.toFloat())
            }
        }
    """.trimIndent()

    @Test
    fun `should translate a vertex shader`() {
        // when
        val glsl = compile(shaders).shaders.getValue("Projection.vert")

        // then
        glsl sameAs """
            #version 300 es

            uniform mat4 viewProjection;

            layout(location = 0) in vec3 a_position;
            layout(location = 1) in mat4 a_transform;
            layout(location = 5) in vec2 a_uv;

            out vec2 v_uv;
            flat out int v_layer;

            void main() {
                gl_Position = viewProjection * a_transform * vec4(a_position, 1.0);
                gl_PointSize = 2.0;
                v_uv = a_uv;
                v_layer = gl_VertexID / 3;
            }

        """.trimIndent()
    }

    @Test
    fun `should translate a fragment shader`() {
        // when
        val glsl = compile(shaders).shaders.getValue("Textured.frag")

        // then
        glsl sameAs """
            #version 300 es
            precision highp float;
            precision highp int;

            uniform highp sampler2D albedo;
            uniform float time;

            in vec2 v_uv;
            flat in int v_layer;

            layout(location = 0) out vec4 fragColor;

            void main() {
                vec4 color = texture(albedo, v_uv + time) + textureLod(albedo, v_uv, 1.0);
                fragColor = gl_FrontFacing ? color * gl_FragCoord.z : vec4(float(v_layer));
            }

        """.trimIndent()
    }

    @Test
    fun `should translate to the desktop version when it is asked for`() {
        // when
        val compilation = compile("$shaders\nfun result() = glsl<Textured>(GlslVersion.CORE_330)")
        val glsl = compilation.run() as String

        // then
        glsl sameAs compilation.shaders.getValue("Textured.330.frag")
        assert(glsl.startsWith("#version 330 core\n\nuniform highp sampler2D albedo;\n"))
    }

    @Test
    fun `should pass varyings to functions as a structure`() {
        // when
        val glsl = translate(
            """
            class Varyings(val uv: Float2, val fade: Float)
            fun shade(varyings: Varyings) = varyings.uv.x * varyings.fade
            class Subject : FragmentShader<Varyings> {
                override fun main(input: Varyings) = Float4(shade(input))
            }
            """.trimIndent()
        ).substringAfter("out vec4 fragColor;\n\n")

        // then
        glsl sameAs """
            struct Varyings {
                vec2 uv;
                float fade;
            };

            float shade(Varyings varyings) {
                return varyings.uv.x * varyings.fade;
            }

            void main() {
                fragColor = vec4(shade(Varyings(v_uv, v_fade)));
            }

        """.trimIndent()
    }

    @Test
    fun `should assign varyings calculated by a function`() {
        // when
        val glsl = translate(
            """
            class Varyings(val uv: Float2, val fade: Float)
            fun shade(x: Float) = Varyings(Float2(x), x)
            class Subject(@Uniform val x: Float) : VertexShader<Unit, Varyings> {
                override fun main(input: Unit): VertexOutput<Varyings> {
                    if (x > 1f) return VertexOutput(Float4(0f), Varyings(Float2(0f), 0f))
                    return VertexOutput(Float4(1f), shade(x))
                }
            }
            """.trimIndent()
        ).substringAfter("void main() {\n")

        // then
        glsl sameAs """
            |    if (x > 1.0) {
            |        gl_Position = vec4(0.0);
            |        v_uv = vec2(0.0);
            |        v_fade = 0.0;
            |        return;
            |    }
            |    Varyings value = shade(x);
            |    gl_Position = vec4(1.0);
            |    v_uv = value.uv;
            |    v_fade = value.fade;
            |}
            |
        """.trimMargin()
    }

    @Test
    fun `should reject what cannot be passed between stages`() {
        // when
        val errors = compile(
            """
            class Varyings(val flag: Boolean)
            class Subject : FragmentShader<Varyings> { override fun main(input: Varyings) = Float4(1f) }
            class Bare : FragmentShader<Float2> { override fun main(input: Float2) = Float4(1f) }
            class Coord(@FragCoord val coord: Float2)
            class Wrong : FragmentShader<Coord> { override fun main(input: Coord) = Float4(1f) }
            """.trimIndent()
        ).errors

        // then
        assert(
            errors == listOf(
                "1:16 'flag' cannot be passed between the stages, only numbers, vectors and matrices can",
                "3:57 The input of a shader has to be a class with properties, or Unit if there is none, but it is Float2",
                "4:24 'coord' has to be of the type Float4, but it is Float2"
            )
        )
    }

    @Test
    fun `should reject what a vertex shader cannot return`() {
        // when
        val errors = compile(
            """
            class Varyings(val uv: Float2, @FragCoord val coord: Float4 = Float4(0f))
            class Stored : VertexShader<Unit, Unit> {
                override fun main(input: Unit): VertexOutput<Unit> {
                    val output = VertexOutput(Float4(1f), Unit)
                    return output
                }
            }
            class Provided : VertexShader<Unit, Varyings> {
                override fun main(input: Unit) =
                    VertexOutput(Float4(1f), Varyings(Float2(1f), Float4(1f)))
            }
            """.trimIndent()
        ).errors

        // then
        assert(
            errors == listOf(
                "4:9 'VertexOutput<Unit>' is not supported in a shader",
                "5:16 main() of a vertex shader has to return VertexOutput(...) directly",
                "10:55 'coord' is provided by the GPU, a vertex shader cannot set it, omit it"
            )
        )
    }

}
