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

package com.xemantic.skiagraphia.math.usage

import com.xemantic.kotlin.test.assert
import com.xemantic.skiagraphia.math.*
import com.xemantic.skiagraphia.math.PI
import kotlin.math.*
import kotlin.test.Test

/**
 * Expressions as they appear in real shaders, combining the vocabulary.
 *
 * It lives in a separate package on purpose, to resolve names the way the code using the library
 * does, with both `com.xemantic.skiagraphia.math` and `kotlin.math` imported.
 */
class ShaderExpressionsTest {

    @Test
    fun `should calculate Blinn-Phong lighting`() {
        // given
        fun blinnPhong(
            baseColor: Float3,
            normal: Float3,
            toLight: Float3,
            toEye: Float3,
            shininess: Float
        ): Float3 {
            val n = normalize(normal)
            val l = normalize(toLight)
            val h = normalize(l + normalize(toEye))
            val diffuse = saturate(dot(n, l))
            val specular = pow(saturate(dot(n, h)), shininess)
            return baseColor * diffuse + specular
        }
        val copper = Float3(0.75f, 0.5f, 0.25f)
        val up = Float3(0f, 2f, 0f)

        // when
        val mirrored = blinnPhong(copper, up, Float3(3f, 4f, 0f), Float3(-3f, 4f, 0f), 32f)
        val grazing = blinnPhong(copper, up, Float3(1f, 0f, 0f), Float3(0f, 1f, 0f), 2f)

        // then
        assert(mirrored isCloseTo copper * 0.8f + 1f)
        assert(grazing isCloseTo Float3(0.5f))
    }

    @Test
    fun `should displace a wave using scalar functions of the Kotlin stdlib`() {
        // given
        fun wave(uv: Float2, time: Float): Float =
            sin(uv.x * 2f * PI + time) * sqrt(abs(uv.y)) * max(cos(time), 0f)

        // then
        assert(wave(Float2(0.25f, -4f), 0f) isCloseTo 2f)
        assert(wave(Float2(0.25f, 4f), PI) isCloseTo 0f)
    }

    @Test
    fun `should calculate Schlick fresnel`() {
        // given
        val f0 = Float3(0.5f)

        // when
        val fresnel = f0 + (1f - f0) * pow5(1f - 0.5f)

        // then
        assert(fresnel == Float3(0.515625f))
    }

    @Test
    fun `should pre-multiply alpha`() {
        // given
        val color = Float4(1f, 0.5f, 0f, 0.5f)

        // when
        val premultiplied = Float4(color.rgb * color.a, color.a)

        // then
        assert(premultiplied == Float4(0.5f, 0.25f, 0f, 0.5f))
    }

    @Test
    fun `should evaluate signed distance to a box`() {
        // given
        fun box(p: Float3, b: Float3): Float {
            val q = abs(p) - b
            return length(max(q, 0f)) + min(max(q.x, max(q.y, q.z)), 0f)
        }

        // then
        assert(box(Float3(4f, 5f, 0f), Float3(1f)) == 5f)
        assert(box(Float3(0f), Float3(1f)) == -1f)
    }

    @Test
    fun `should evaluate cosine palette`() {
        // given
        fun palette(t: Float): Float3 =
            Float3(0.5f) + 0.5f * cos(2f * PI * (t + Float3(0f, 0.25f, 0.5f)))

        // then
        assert(palette(0f) isCloseTo Float3(1f, 0.5f, 0f))
    }

    @Test
    fun `should center uv coordinates`() {
        // given
        val fragCoord = Float2(200f, 50f)
        val resolution = Float4(200f, 100f, 1f / 200f, 1f / 100f)

        // when
        val uv = (2f * fragCoord - resolution.xy) / resolution.y

        // then
        assert(uv == Float2(2f, 0f))
    }

}
