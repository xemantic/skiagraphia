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
    fun `should saturate`() {
        // then
        assert(saturate(-1f) == 0f)
        assert(saturate(0.5f) == 0.5f)
        assert(saturate(2f) == 1f)
        assert(saturate(Vec2f(-1f, 2f)) == Vec2f(0f, 1f))
        assert(saturate(Vec3f(-1f, 0.5f, 2f)) == Vec3f(0f, 0.5f, 1f))
        assert(saturate(Vec4f(-1f, 0.5f, 2f, 1f)) == Vec4f(0f, 0.5f, 1f, 1f))
    }

    @Test
    fun `should raise to power by multiplication`() {
        // then
        assert(sq(-3f) == 9f)
        assert(sq(Vec2f(2f, 3f)) == Vec2f(4f, 9f))
        assert(sq(Vec3f(2f, 3f, 4f)) == Vec3f(4f, 9f, 16f))
        assert(sq(Vec4f(2f, 3f, 4f, 5f)) == Vec4f(4f, 9f, 16f, 25f))
        assert(pow4(-2f) == 16f)
        assert(pow5(-2f) == -32f)
    }

    @Test
    fun `should return maximum component`() {
        // then
        assert(max3(Vec3f(3f, 1f, 2f)) == 3f)
        assert(max3(Vec3f(1f, 3f, 2f)) == 3f)
        assert(max3(Vec3f(1f, 2f, 3f)) == 3f)
    }

    @Test
    fun `should return minimum component`() {
        // then
        assert(min3(Vec3f(1f, 3f, 2f)) == 1f)
        assert(min3(Vec3f(3f, 1f, 2f)) == 1f)
        assert(min3(Vec3f(3f, 2f, 1f)) == 1f)
    }

    @Test
    fun `should multiply Mat4f by Vec3f`() {
        // given
        val m = Mat4f(
            2f, 0f, 0f, 0f,
            0f, 3f, 0f, 0f,
            0f, 0f, 4f, 0f,
            10f, 20f, 30f, 1f
        )
        val v = Vec3f(1f, 1f, 1f)

        // then
        assert(mulMat4x4Float3(m, v) == Vec4f(12f, 23f, 34f, 1f))
        assert(mulMat3x3Float3(m, v) == Vec3f(2f, 3f, 4f))
    }

    @Test
    fun `should calculate luminance`() {
        // then
        assert(luminance(Vec3f(1f, 0f, 0f)) == 0.2126f)
        assert(luminance(Vec3f(0f, 1f, 0f)) == 0.7152f)
        assert(luminance(Vec3f(0f, 0f, 1f)) == 0.0722f)
        assert(luminance(Vec3f(0.5f)).isCloseTo(0.5f, 1e-5f))
    }

    @Test
    fun `should convert YCbCr to RGB`() {
        // given the values which the JPEG standard gives to these colors
        val gray = ycbcrToRgb(0.5f, Vec2f(0.5f, 0.5f))
        val red = ycbcrToRgb(0.299f, Vec2f(0.33126f, 1f))
        val blue = ycbcrToRgb(0.114f, Vec2f(1f, 0.41869f))

        // then
        assert(gray.isCloseTo(Vec3f(0.5f), 1e-3f))
        assert(red.isCloseTo(Vec3f(1f, 0f, 0f), 1e-3f))
        assert(blue.isCloseTo(Vec3f(0f, 0f, 1f), 1e-3f))
    }

    @Test
    fun `should invert the filmic tone mapping`() {
        // given the curve which Filament calls filmic
        fun filmic(x: Vec3f): Vec3f = (x * (2.51f * x + 0.03f)) / (x * (2.43f * x + 0.59f) + 0.14f)
        val hdr = Vec3f(0.05f, 0.5f, 2f)

        // when
        val restored = inverseTonemap(filmic(hdr))

        // then
        assert(restored.isCloseTo(hdr, 5e-3f))
    }

    @Test
    fun `should clamp the color before inverting the tone mapping`() {
        // then
        assert(inverseTonemap(Vec3f(-1f, 2f, 7f)) == inverseTonemap(Vec3f(0f, 1f, 1f)))
        assert(inverseTonemapSRGB(Vec3f(-1f, 2f, 7f)) == inverseTonemapSRGB(Vec3f(0f, 1f, 1f)))
    }

    @Test
    fun `should decode sRGB before inverting the tone mapping`() {
        // given
        val color = Vec3f(0.2f, 0.5f, 0.8f)

        // when
        val linear = inverseTonemapSRGB(color)

        // then
        assert(linear.isCloseTo(inverseTonemap(pow(color, Vec3f(2.2f))), 1e-5f))
    }

}

private fun Float.isCloseTo(other: Float, tolerance: Float): Boolean = abs(this - other) <= tolerance

private fun Vec3f.isCloseTo(other: Vec3f, tolerance: Float): Boolean =
    x.isCloseTo(other.x, tolerance) && y.isCloseTo(other.y, tolerance) && z.isCloseTo(other.z, tolerance)
