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
import com.xemantic.skiagraphia.math.Float2
import com.xemantic.skiagraphia.math.Float3
import com.xemantic.skiagraphia.math.Float3x3
import com.xemantic.skiagraphia.math.Float4
import com.xemantic.skiagraphia.math.Float4x4
import com.xemantic.skiagraphia.math.dot
import com.xemantic.skiagraphia.math.normalize
import com.xemantic.skiagraphia.math.rgb
import com.xemantic.skiagraphia.math.saturate
import com.xemantic.skiagraphia.math.xy
import kotlin.test.Test
import kotlin.test.assertFailsWith

/** Shaders here are plain Kotlin, because the compiler plugin is not applied to this module. */
class ShaderTest {

    class Attributes(
        val position: Float3
    )

    class Varyings(
        val normal: Float3,
        val uv: Float2
    )

    class Lambert(
        @Uniform val albedo: Sampler2D,
        @Uniform val toLight: Float3
    ) : FragmentShader<Varyings> {

        override fun main(input: Varyings): Float4 {
            val color = texture(albedo, input.uv)
            if (color.a == 0f) discard()
            return Float4(color.rgb * saturate(dot(normalize(input.normal), toLight)), color.a)
        }

    }

    class Projection(
        @Uniform val scale: Float
    ) : VertexShader<Attributes, Varyings> {

        override fun main(input: Attributes) = VertexOutput(
            position = Float4(input.position * scale, 1f),
            varyings = Varyings(normal = input.position, uv = input.position.xy)
        )

    }

    private val up = Float3(0f, 1f, 0f)

    private val gradient = Sampler2D { uv -> Float4(uv, 0.5f, uv.x) }

    @Test
    fun `should run fragment shader on the CPU`() {
        // given
        val shader = Lambert(gradient, up)

        // when
        val color = shader.main(Varyings(normal = up * 4f, uv = Float2(1f, 0.25f)))

        // then
        assert(color == Float4(1f, 0.25f, 0.5f, 1f))
    }

    @Test
    fun `should run vertex shader on the CPU`() {
        // given
        val shader = Projection(scale = 0.5f)

        // when
        val output = shader.main(Attributes(position = Float3(2f, 4f, 6f)))

        // then
        assert(output.position == Float4(1f, 2f, 3f, 1f))
        assert(output.varyings.uv == Float2(2f, 4f))
        assert(output.pointSize == 1f)
    }

    @Test
    fun `should throw when a fragment is discarded on the CPU`() {
        // given
        val shader = Lambert(gradient, up)

        // when
        val discarding = { shader.main(Varyings(normal = up, uv = Float2(0f))) }

        // then
        assertFailsWith<FragmentDiscardedException> { discarding() }
    }

    @Test
    fun `should sample the base level unless levels are provided`() {
        // when
        val color = textureLod(gradient, Float2(1f, 0f), lod = 3f)

        // then
        assert(color == Float4(1f, 0f, 0.5f, 1f))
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
        val shader = Projection(scale = 1f)
        val binder = object : UniformBinder {
            override fun bind(name: String, value: Float) = Unit
            override fun bind(name: String, value: Int) = Unit
            override fun bind(name: String, value: Boolean) = Unit
            override fun bind(name: String, value: Float2) = Unit
            override fun bind(name: String, value: Float3) = Unit
            override fun bind(name: String, value: Float4) = Unit
            override fun bind(name: String, value: Float3x3) = Unit
            override fun bind(name: String, value: Float4x4) = Unit
            override fun bind(name: String, value: Sampler2D) = Unit
        }

        // when
        val exception = assertFailsWith<IllegalStateException> { shader.bindUniforms(binder) }

        // then
        assert("bindUniforms()" in exception.message!!)
    }

}
