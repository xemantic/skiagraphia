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
package com.xemantic.skiagraphia.filament

import com.xemantic.kotlin.test.assert
import com.xemantic.skiagraphia.math.*
import kotlin.math.abs
import kotlin.test.Test

class FilamentFunctionsTest {

    @Test
    fun `should define constants`() {
        // then
        assert(PI == 3.14159265359f)
        assert(HALF_PI == 1.570796327f)
    }

    @Test
    fun `should saturate`() {
        // then
        assert(saturate(-1f) == 0f)
        assert(saturate(0.5f) == 0.5f)
        assert(saturate(2f) == 1f)
        assert(saturate(Float2(-1f, 2f)) == Float2(0f, 1f))
        assert(saturate(Float3(-1f, 0.5f, 2f)) == Float3(0f, 0.5f, 1f))
        assert(saturate(Float4(-1f, 0.5f, 2f, 1f)) == Float4(0f, 0.5f, 1f, 1f))
    }

    @Test
    fun `should raise to power by multiplication`() {
        // then
        assert(sq(-3f) == 9f)
        assert(sq(Float2(2f, 3f)) == Float2(4f, 9f))
        assert(sq(Float3(2f, 3f, 4f)) == Float3(4f, 9f, 16f))
        assert(sq(Float4(2f, 3f, 4f, 5f)) == Float4(4f, 9f, 16f, 25f))
        assert(pow4(-2f) == 16f)
        assert(pow5(-2f) == -32f)
    }

    @Test
    fun `should return maximum component`() {
        // then
        assert(max3(Float3(3f, 1f, 2f)) == 3f)
        assert(max3(Float3(1f, 3f, 2f)) == 3f)
        assert(max3(Float3(1f, 2f, 3f)) == 3f)
    }

    @Test
    fun `should return minimum component`() {
        // then
        assert(min3(Float3(1f, 3f, 2f)) == 1f)
        assert(min3(Float3(3f, 1f, 2f)) == 1f)
        assert(min3(Float3(3f, 2f, 1f)) == 1f)
    }

    @Test
    fun `should multiply Float4x4 by Float3`() {
        // given
        val m = Float4x4(
            2f, 0f, 0f, 0f,
            0f, 3f, 0f, 0f,
            0f, 0f, 4f, 0f,
            10f, 20f, 30f, 1f
        )
        val v = Float3(1f, 1f, 1f)

        // then
        assert(mulMat4x4Float3(m, v) == Float4(12f, 23f, 34f, 1f))
        assert(mulMat3x3Float3(m, v) == Float3(2f, 3f, 4f))
    }

    @Test
    fun `should calculate luminance`() {
        // then
        assert(luminance(Float3(1f, 0f, 0f)) == 0.2126f)
        assert(luminance(Float3(0f, 1f, 0f)) == 0.7152f)
        assert(luminance(Float3(0f, 0f, 1f)) == 0.0722f)
        assert(luminance(Float3(0.5f)).isCloseTo(0.5f, 1e-5f))
    }

    @Test
    fun `should convert YCbCr to RGB`() {
        // given the values which the JPEG standard gives to these colors
        val gray = ycbcrToRgb(0.5f, Float2(0.5f, 0.5f))
        val red = ycbcrToRgb(0.299f, Float2(0.33126f, 1f))
        val blue = ycbcrToRgb(0.114f, Float2(1f, 0.41869f))

        // then
        assert(gray.isCloseTo(Float3(0.5f), 1e-3f))
        assert(red.isCloseTo(Float3(1f, 0f, 0f), 1e-3f))
        assert(blue.isCloseTo(Float3(0f, 0f, 1f), 1e-3f))
    }

    @Test
    fun `should invert the filmic tone mapping`() {
        // given the curve which Filament calls filmic
        fun filmic(x: Float3): Float3 = (x * (2.51f * x + 0.03f)) / (x * (2.43f * x + 0.59f) + 0.14f)
        val hdr = Float3(0.05f, 0.5f, 2f)

        // when
        val restored = inverseTonemap(filmic(hdr))

        // then
        assert(restored.isCloseTo(hdr, 5e-3f))
    }

    @Test
    fun `should clamp the color before inverting the tone mapping`() {
        // then
        assert(inverseTonemap(Float3(-1f, 2f, 7f)) == inverseTonemap(Float3(0f, 1f, 1f)))
        assert(inverseTonemapSRGB(Float3(-1f, 2f, 7f)) == inverseTonemapSRGB(Float3(0f, 1f, 1f)))
    }

    @Test
    fun `should decode sRGB before inverting the tone mapping`() {
        // given
        val color = Float3(0.2f, 0.5f, 0.8f)

        // when
        val linear = inverseTonemapSRGB(color)

        // then
        assert(linear.isCloseTo(inverseTonemap(pow(color, Float3(2.2f))), 1e-5f))
    }

}

private fun Float.isCloseTo(other: Float, tolerance: Float): Boolean = abs(this - other) <= tolerance

private fun Float3.isCloseTo(other: Float3, tolerance: Float): Boolean =
    x.isCloseTo(other.x, tolerance) && y.isCloseTo(other.y, tolerance) && z.isCloseTo(other.z, tolerance)
