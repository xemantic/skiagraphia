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
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertFailsWith

class PluginTest {

    @Test
    fun `should replace intrinsics with constants`() {
        // given
        val compilation = compile(
            """
            class Red : FragmentShader<Unit> { override fun main(input: Unit) = Vec4f(1f, 0f, 0f, 1f).toVec4() }
            object Materials {
                class Flat : UnlitMaterial { override fun MaterialFragment.material() = UnlitInputs() }
            }
            fun result() = listOf(glsl<Red>(), filamentMaterial<Materials.Flat>())
            """.trimIndent()
        )

        // when
        val (glsl, mat) = compilation.run() as List<*>

        // then
        glsl as String sameAs compilation.shaders.getValue("Red.frag")
        mat as String sameAs compilation.shaders.getValue("Materials.Flat.mat")
    }

    @Test
    fun `should bind uniforms by the names they have in the shader`() {
        // given
        val compilation = compile(
            """
            class Subject(
                @Uniform val time: Float, @Uniform val input: Int, @Uniform val isOn: Boolean,
                @Uniform val a: Vec2f, @Uniform val c: Vec3f, @Uniform val d: Vec4f,
                @Uniform val e: Mat3f, @Uniform val f: Mat4f, @Uniform val g: Sampler2D
            ) : FragmentShader<Unit> { override fun main(input: Unit) = Vec4f(time).toVec4() }

            fun result(): List<String> {
                val bound = mutableListOf<String>()
                val shader = Subject(
                    1f, 2, true, Vec2f(1f), Vec3f(2f), Vec4f(3f), Mat3f(4f), Mat4f(5f), { Vec4(6.0) }
                )
                val generic: Shader = shader
                generic.bindUniforms(object : UniformBinder {
                    override fun bind(name: String, value: Float) { bound += name + (value == shader.time) }
                    override fun bind(name: String, value: Int) { bound += name + (value == shader.input) }
                    override fun bind(name: String, value: Boolean) { bound += name + (value == shader.isOn) }
                    override fun bind(name: String, value: Vec2f) { bound += name + (value == shader.a) }
                    override fun bind(name: String, value: Vec3f) { bound += name + (value == shader.c) }
                    override fun bind(name: String, value: Vec4f) { bound += name + (value == shader.d) }
                    override fun bind(name: String, value: Mat3f) { bound += name + (value == shader.e) }
                    override fun bind(name: String, value: Mat4f) { bound += name + (value == shader.f) }
                    override fun bind(name: String, value: Sampler2D) { bound += name + (value === shader.g) }
                })
                return bound
            }
            """.trimIndent()
        )

        // when
        val bound = compilation.run()

        // then
        assert(
            bound == listOf(
                "timetrue", "input_1true", "isOntrue", "atrue", "ctrue", "dtrue", "etrue", "ftrue", "gtrue"
            )
        )
    }

    @Test
    fun `should leave a custom binding of uniforms alone`() {
        // given
        val compilation = compile(
            """
            class Subject(@Uniform val time: Float) : FragmentShader<Unit> {
                override fun main(input: Unit) = Vec4f(time).toVec4()
                override fun bindUniforms(binder: UniformBinder) { calls++ }
                var calls = 0
            }
            fun result() = Subject(1f).also { subject ->
                Subject::class.java.getMethod("bindUniforms", UniformBinder::class.java).let { method ->
                    method.invoke(
                        subject,
                        java.lang.reflect.Proxy.newProxyInstance(
                            Subject::class.java.classLoader, arrayOf(UniformBinder::class.java)
                        ) { _, _, _ -> null }
                    )
                }
            }.calls
            """.trimIndent()
        )

        // when
        val calls = compilation.run()

        // then
        assert(calls == 1)
    }

    @Test
    fun `should keep shaders executable on the CPU`() {
        // given
        val compilation = compile(
            """
            class Subject(@Uniform val scale: Float) : FragmentShader<Unit> {
                override fun main(input: Unit) = Vec4f(sq(scale), 0f, 0f, 1f).toVec4()
            }
            fun result() = Subject(3f).main(Unit) == Vec4(9.0, 0.0, 0.0, 1.0)
            """.trimIndent()
        )

        // when
        val isSame = compilation.run()

        // then
        assert(isSame == true)
    }

    @Test
    fun `should not write any shader when there are errors`() {
        // when
        val compilation = compile(
            """
            class Right : FragmentShader<Unit> { override fun main(input: Unit) = Vec4f(1f).toVec4() }
            class Wrong : FragmentShader<Unit> { override fun main(input: Unit) = Vec4f(1.0.toString().length.toFloat()).toVec4() }
            """.trimIndent()
        )

        // then
        assert(compilation.errors.isNotEmpty())
        assert(compilation.shaders.isEmpty())
    }

    @Test
    @EnabledIfEnvironmentVariable(named = GLSLANG, matches = ".+")
    fun `should have the generated GLSL validated by glslang`() = checkValidator("wrong.frag")

    @Test
    @EnabledIfEnvironmentVariable(named = MATC, matches = ".+")
    fun `should have the generated materials validated by matc`() = checkValidator("wrong.mat")

    /** Every other test relies on it, so this one is what shows that validation takes place. */
    private fun checkValidator(name: String) {
        // given
        val directory = createTempDirectory("skiagraphia").toFile()
        val shader = File(directory, name).apply { writeText("wrong") }

        // when
        val exception = assertFailsWith<IllegalStateException> { validate(shader) }

        // then
        assert("wrong" in exception.message!!)
        directory.deleteRecursively()
    }

}
