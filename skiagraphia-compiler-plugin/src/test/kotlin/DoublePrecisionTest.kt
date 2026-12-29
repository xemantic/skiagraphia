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

/** There are only floats on the GPU, so doubles and the types made of them become floats there. */
class DoublePrecisionTest {

    private fun shader(body: String, declarations: String) =
        // the body starts at the first line
        "class Subject(@Uniform val i: Int, @Uniform val f: Float, @Uniform val x: Double, @Uniform val v: Vec3," +
                " @Uniform val m: Mat4) : FragmentShader<Unit> { override fun main(input: Unit): Vec4 {" +
                " ${body.trimIndent()}\n} }\n${declarations.trimIndent()}"

    private fun body(body: String, declarations: String = ""): String =
        translate(shader(body, declarations)).substringAfter("out vec4 fragColor;\n\n")

    private fun expression(expression: String): String =
        body("val result = $expression\nreturn vec4(1.0)").substringAfter(" result = ").substringBefore(";\n")

    private fun errors(expression: String): List<String> =
        compile(shader("val a = $expression\nreturn vec4(1.0)", "")).errors.map { it.substringAfter(' ') }

    @Test
    fun `should translate a whole shader`() {
        // when
        val glsl = translate(
            """
            class Varyings(val normal: Vec3, @FragCoord val coord: Vec4 = vec4(0.0))
            class Light(val direction: Vec3, val power: Double)
            class Glow(
                @Uniform val time: Double,
                @Uniform val offset: Vec2,
                @Uniform val color: Vec3,
                @Uniform val tint: Vec4,
                @Uniform val rotation: Mat3,
                @Uniform val view: Mat4,
                @Uniform val image: Sampler2D
            ) : FragmentShader<Varyings> {
                override fun main(input: Varyings): Vec4 {
                    val light = Light(rotation * normalize(input.normal), 0.5 + 0.5 * sin(time))
                    var result = shade(light) * texture(image, input.coord.xy + offset).rgb
                    result += (view * tint).rgb
                    return vec4(result, 1.0)
                }
                private fun shade(light: Light): Vec3 = color * max(light.direction.y, 0.0) * light.power
            }
            """
        )

        // then
        glsl sameAs """
            #version 300 es
            precision highp float;
            precision highp int;

            uniform float time;
            uniform vec2 offset;
            uniform vec3 color;
            uniform vec4 tint;
            uniform mat3 rotation;
            uniform mat4 view;
            uniform highp sampler2D image;

            in vec3 v_normal;

            layout(location = 0) out vec4 fragColor;

            struct Light {
                vec3 direction;
                float power;
            };

            vec3 shade(Light light) {
                return color * max(light.direction.y, 0.0) * light.power;
            }

            void main() {
                Light light = Light(rotation * normalize(v_normal), 0.5 + 0.5 * sin(time));
                vec3 result = shade(light) * texture(image, gl_FragCoord.xy + offset).rgb;
                result += (view * tint).rgb;
                fragColor = vec4(result, 1.0);
            }

        """.trimIndent()
    }

    @Test
    fun `should translate a vertex shader`() {
        // when
        val glsl = translate(
            """
            class Attributes(val position: Vec3)
            class Points(@Uniform val projection: Mat4) : VertexShader<Attributes, Unit> {
                override fun main(input: Attributes) =
                    VertexOutput(projection * vec4(input.position, 1.0), Unit, pointSize = 2.0)
            }
            """
        )

        // then
        glsl sameAs """
            #version 300 es

            uniform mat4 projection;

            layout(location = 0) in vec3 a_position;

            void main() {
                gl_Position = projection * vec4(a_position, 1.0);
                gl_PointSize = 2.0;
            }

        """.trimIndent()
    }

    @Test
    fun `should translate a material`() {
        // when
        val material = translate(
            """
            class Rim(@Uniform val color: Vec3, @Uniform val power: Double) : LitMaterial {
                override fun MaterialFragment.material(): LitInputs {
                    val rim = pow5(1.0 - getNdotV()) * power
                    return LitInputs(
                        baseColor = vec4(saturate(color * rim), 1.0), roughness = 0.4, sheenColor = color
                    )
                }
                override fun MaterialVertex.materialVertex(inputs: MaterialVertexInputs): MaterialVertexInputs {
                    val position = inputs.worldPosition + vec4(0.0, 0.1 * sin(getUserTime().x), 0.0, 0.0)
                    return inputs.copy(worldPosition = position)
                }
            }
            """
        )

        // then
        material sameAs """
            material {
                name : "Rim",
                shadingModel : lit,
                parameters : [
                    { type : float3, name : "color", precision : high },
                    { type : float, name : "power", precision : high }
                ]
            }

            vertex {
                void materialVertex(inout MaterialVertexInputs material) {
                    vec4 position = material.worldPosition + vec4(0.0, 0.1 * sin(getUserTime().x), 0.0, 0.0);
                    material.worldPosition = position;
                }
            }

            fragment {
                void material(inout MaterialInputs material) {
                    prepareMaterial(material);
                    highp float rim = pow5(1.0 - getNdotV()) * materialParams.power;
                    material.baseColor = vec4(saturate(materialParams.color * rim), 1.0);
                    material.roughness = 0.4;
                    material.sheenColor = materialParams.color;
                }
            }

        """.trimIndent()
    }

    @Test
    fun `should accept doubles as inputs of every shading model`() {
        // given
        val color = "vec4(1.0)"

        // when
        val sources = listOf("Lit", "Subsurface", "Cloth", "SpecularGlossiness", "Unlit").map {
            translate(
                "class A : ${it}Material { override fun MaterialFragment.material() =" +
                        " ${it}Inputs($color, emissive = $color, postLightingColor = $color, postLightingMixFactor = 0.5) }"
            )
        }

        // then
        assert(sources.all { "material.postLightingMixFactor = 0.5;" in it })
    }

    @Test
    fun `should not convert between the precisions`() {
        // then
        expression("x.toFloat() + f") sameAs "x + f"
        expression("f.toDouble() * x") sameAs "f * x"
        expression("f * x + f * 2.0") sameAs "f * x + f * 2.0"
        expression("v.toVec3f() * f") sameAs "v * f"
        expression("v.toVec3f().toVec3() * x") sameAs "v * x"
        expression("m.toMat4f() * vec4(v, 1.0).toVec4f()") sameAs "m * vec4(v, 1.0)"
        expression("mat3(m).toMat3f().toMat3() * v.xy.toVec2f().toVec2().xyx") sameAs "mat3(m) * v.xy.xyx"
        expression("m.toMat4f().toMat4()[0].toVec4f().toVec4()") sameAs "m[0]"
    }

    @Test
    fun `should convert integers`() {
        // then
        expression("i / 2.0 + 3 * x + i / 2") sameAs "float(i) / 2.0 + 3.0 * x + float(i / 2)"
        expression("i.toDouble() + x.toInt()") sameAs "float(i) + float(int(x))"
        expression("x > i") sameAs "x > float(i)"
        expression("f < x") sameAs "f < x"
    }

    @Test
    fun `should translate operators and functions`() {
        // then
        expression("-x + x % 2.0") sameAs "-x + floatRemainder(x, 2.0)"
        expression("2.0 * v / v.y - 1.0") sameAs "2.0 * v / v.y - 1.0"
        expression("Vec3(1.0, 2.0, x).zyx + v[i]") sameAs "vec3(1.0, 2.0, x).zyx + v[i]"
        expression("mix(vec2(x), v.xy, 0.5)") sameAs "mix(vec2(x), v.xy, 0.5)"
        expression("max(abs(x), sqrt(x)).pow(2)") sameAs "value * value"
        expression("x.pow(1.5) + hypot(x, x)") sameAs "pow(x, 1.5) + length(vec2(x, x))"
        expression("x.coerceIn(0.0, 1.0) + maxOf(x, 1.0)") sameAs "clamp(x, 0.0, 1.0) + max(x, 1.0)"
        expression("x in 0.0..1.0") sameAs "x >= 0.0 && x <= 1.0"
        expression("x.isNaN() || x == 1.0") sameAs "isnan(x) || x == 1.0"
        expression("x.mod(2.0) + x.roundToInt()") sameAs "mod(x, 2.0) + float(int(floor(x + 0.5)))"
        expression("v == vec3(1.0)") sameAs "isSame_1(v, vec3(1.0))"
    }

    @Test
    fun `should round constants to floats only once calculated`() {
        // then
        expression("x + 0.1") sameAs "x + 0.1"
        expression("x * PI") sameAs "x * 3.1415927"
        expression("x * (PI / 180.0)") sameAs "x * 0.017453292"
        expression("x * (1e300 / 1e299)") sameAs "x * 10.0"
        expression("x + (PI * 2).toFloat()") sameAs "x + 6.2831855"
        expression("x + Double.POSITIVE_INFINITY") sameAs "x + uintBitsToFloat(0x7F800000u)"
    }

    @Test
    fun `should reject constants out of the range of floats`() {
        // then
        assert(errors("x + 1e300") == listOf("1.0E300 does not fit into a float, which is what a shader calculates with"))
        assert(errors("x + 1e-300") == listOf("1.0E-300 does not fit into a float, which is what a shader calculates with"))
        assert(errors("x + Double.MAX_VALUE").single().endsWith("does not fit into a float, which is what a shader calculates with"))
        assert(errors("x + Double.NaN").single().endsWith("GLSL does not guarantee the support for NaN, so it cannot be a constant"))
    }

    @Test
    fun `should tell overloads of both precisions apart`() {
        // when
        val glsl = body(
            "return vec4(twice(f).toDouble(), twice(x), 0.0, 1.0)",
            "fun twice(a: Float): Float = a * 2f\nfun twice(a: Double): Double = a + a"
        )

        // then
        glsl sameAs """
            float twice(float a) {
                return a * 2.0;
            }

            float twice_1(float a) {
                return a + a;
            }

            void main() {
                fragColor = vec4(twice(f), twice_1(x), 0.0, 1.0);
            }

        """.trimIndent()
    }

    @Test
    fun `should expand functions of Filament outside of it`() {
        // then
        expression("saturate(x) + sq(x) + max3(v)") sameAs "clamp(x, 0.0, 1.0) + x * x + max(v.x, max(v.y, v.z))"
        expression("luminance(v)") sameAs "dot(v, vec3(0.2126, 0.7152, 0.0722))"
        expression("mulMat4x4Float3(m, v)") sameAs "m * vec4(v, 1.0)"
    }

    @Test
    fun `should translate the example of the documentation`() {
        // when
        val glsl = translate(
            """
            class Pulse(
                @Uniform val time: Double,
                @Uniform val color: Vec3
            ) : FragmentShader<Unit> {

                override fun main(input: Unit): Vec4 {
                    val brightness = 0.5 + 0.5 * sin(2.0 * PI * time)
                    return vec4(color * brightness, 1.0)
                }

            }
            """
        )

        // then
        assert("float brightness = 0.5 + 0.5 * sin(6.2831855 * time);" in glsl)
        assert("fragColor = vec4(color * brightness, 1.0);" in glsl)
    }

    @Test
    fun `should bind floats`() {
        // when
        val bound = compile(
            """
            class A(
                @Uniform val a: Double, @Uniform val b: Vec2, @Uniform val c: Vec3, @Uniform val d: Vec4,
                @Uniform val e: Mat3, @Uniform val f: Mat4, @Uniform val g: Float
            ) : FragmentShader<Unit> { override fun main(input: Unit) = vec4(1.0) }

            fun result(): Any {
                val bound = mutableMapOf<String, Any>()
                A(0.1, vec2(0.1), vec3(0.1), vec4(0.1), mat3(0.1), mat4(0.1), 0.1f).bindUniforms(object : UniformBinder {
                    override fun bind(name: String, value: Float) { bound[name] = value }
                    override fun bind(name: String, value: Int) = error("")
                    override fun bind(name: String, value: Boolean) = error("")
                    override fun bind(name: String, value: Vec2f) { bound[name] = value }
                    override fun bind(name: String, value: Vec3f) { bound[name] = value }
                    override fun bind(name: String, value: Vec4f) { bound[name] = value }
                    override fun bind(name: String, value: Mat3f) { bound[name] = value }
                    override fun bind(name: String, value: Mat4f) { bound[name] = value }
                    override fun bind(name: String, value: Sampler2D) = error("")
                })
                return bound == mapOf(
                    "a" to 0.1f, "b" to vec2f(0.1f), "c" to vec3f(0.1f), "d" to vec4f(0.1f),
                    "e" to mat3f(0.1f), "f" to mat4f(0.1f), "g" to 0.1f
                )
            }
            """
        ).run()

        // then
        assert(bound == true)
    }

}
