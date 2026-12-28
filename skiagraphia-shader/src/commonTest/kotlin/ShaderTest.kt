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

package com.xemantic.skiagraphia.shader

import com.xemantic.kotlin.test.assert
import com.xemantic.skiagraphia.math.Mat3f
import com.xemantic.skiagraphia.math.Mat4f
import com.xemantic.skiagraphia.math.Vec2
import com.xemantic.skiagraphia.math.Vec2f
import com.xemantic.skiagraphia.math.Vec3
import com.xemantic.skiagraphia.math.Vec3f
import com.xemantic.skiagraphia.math.Vec4
import com.xemantic.skiagraphia.math.Vec4f
import com.xemantic.skiagraphia.math.dot
import com.xemantic.skiagraphia.math.normalize
import com.xemantic.skiagraphia.math.rgb
import com.xemantic.skiagraphia.math.vec2f
import com.xemantic.skiagraphia.math.xy
import kotlin.math.max
import kotlin.test.Test
import kotlin.test.assertFailsWith

/** Shaders here are plain Kotlin, because the compiler plugin is not applied to this module. */
class ShaderTest {

    class Attributes(
        val position: Vec3
    )

    class Varyings(
        val normal: Vec3,
        val uv: Vec2
    )

    class Lambert(
        @Uniform val albedo: Sampler2D,
        @Uniform val toLight: Vec3
    ) : FragmentShader<Varyings> {

        override fun main(input: Varyings): Vec4 {
            val color = texture(albedo, input.uv)
            if (color.a == 0.0) discard()
            return Vec4(color.rgb * max(dot(normalize(input.normal), toLight), 0.0), color.a)
        }

    }

    class Projection(
        @Uniform val scale: Double
    ) : VertexShader<Attributes, Varyings> {

        override fun main(input: Attributes) = VertexOutput(
            position = Vec4(input.position * scale, 1.0),
            varyings = Varyings(normal = input.position, uv = input.position.xy)
        )

    }

    private val up = Vec3(0.0, 1.0, 0.0)

    private val gradient = Sampler2D { uv -> Vec4(uv, 0.5, uv.x) }

    @Test
    fun `should run fragment shader on the CPU`() {
        // given
        val shader = Lambert(gradient, up)

        // when
        val color = shader.main(Varyings(normal = up * 4.0, uv = Vec2(1.0, 0.25)))

        // then
        assert(color == Vec4(1.0, 0.25, 0.5, 1.0))
    }

    @Test
    fun `should run vertex shader on the CPU`() {
        // given
        val shader = Projection(scale = 0.5)

        // when
        val output = shader.main(Attributes(position = Vec3(2.0, 4.0, 6.0)))

        // then
        assert(output.position == Vec4(1.0, 2.0, 3.0, 1.0))
        assert(output.varyings.uv == Vec2(2.0, 4.0))
        assert(output.pointSize == 1.0)
    }

    @Test
    fun `should sample a texture using floats`() {
        // when
        val color = texture(gradient, vec2f(1f, 0.25f))
        val level = textureLod(gradient, vec2f(1f, 0.25f), lod = 3f)

        // then
        assert(color == Vec4f(1f, 0.25f, 0.5f, 1f))
        assert(level == color)
    }

    @Test
    fun `should throw when a fragment is discarded on the CPU`() {
        // given
        val shader = Lambert(gradient, up)

        // when
        val discarding = { shader.main(Varyings(normal = up, uv = Vec2(0.0))) }

        // then
        assertFailsWith<FragmentDiscardedException> { discarding() }
    }

    @Test
    fun `should sample the base level unless levels are provided`() {
        // when
        val color = textureLod(gradient, Vec2(1.0, 0.0), lod = 3.0)

        // then
        assert(color == Vec4(1.0, 0.0, 0.5, 1.0))
    }

    @Test
    fun `should fail to return the source when the compiler plugin is not applied`() {
        // when
        val exception = assertFailsWith<IllegalStateException> { glsl<Lambert>() }

        // then
        assert("glsl()" in exception.message!!)
        assert("id(\"com.xemantic.skiagraphia\")" in exception.message!!)
    }

    @Test
    fun `should fail to bind uniforms when the compiler plugin is not applied`() {
        // given
        val shader = Projection(scale = 1.0)
        val binder = object : UniformBinder {
            override fun bind(name: String, value: Float) = Unit
            override fun bind(name: String, value: Int) = Unit
            override fun bind(name: String, value: Boolean) = Unit
            override fun bind(name: String, value: Vec2f) = Unit
            override fun bind(name: String, value: Vec3f) = Unit
            override fun bind(name: String, value: Vec4f) = Unit
            override fun bind(name: String, value: Mat3f) = Unit
            override fun bind(name: String, value: Mat4f) = Unit
            override fun bind(name: String, value: Sampler2D) = Unit
        }

        // when
        val exception = assertFailsWith<IllegalStateException> { shader.bindUniforms(binder) }

        // then
        assert("bindUniforms()" in exception.message!!)
    }

}
