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

/** The same as [FilamentFunctionsTest], but in doubles. */
class FilamentFunctionsDoubleTest {

    @Test
    fun `should define constants`() {
        // then
        assert(PI == 3.141592653589793)
        assert(HALF_PI == 1.5707963267948966)
    }

    @Test
    fun `should saturate`() {
        // then
        assert(saturate(-1.0) == 0.0)
        assert(saturate(0.5) == 0.5)
        assert(saturate(2.0) == 1.0)
        assert(saturate(Vec2(-1.0, 2.0)) == Vec2(0.0, 1.0))
        assert(saturate(Vec3(-1.0, 0.5, 2.0)) == Vec3(0.0, 0.5, 1.0))
        assert(saturate(Vec4(-1.0, 0.5, 2.0, 1.0)) == Vec4(0.0, 0.5, 1.0, 1.0))
    }

    @Test
    fun `should raise to power by multiplication`() {
        // then
        assert(sq(-3.0) == 9.0)
        assert(sq(Vec2(2.0, 3.0)) == Vec2(4.0, 9.0))
        assert(sq(Vec3(2.0, 3.0, 4.0)) == Vec3(4.0, 9.0, 16.0))
        assert(sq(Vec4(2.0, 3.0, 4.0, 5.0)) == Vec4(4.0, 9.0, 16.0, 25.0))
        assert(pow4(-2.0) == 16.0)
        assert(pow5(-2.0) == -32.0)
    }

    @Test
    fun `should return maximum component`() {
        // then
        assert(max3(Vec3(3.0, 1.0, 2.0)) == 3.0)
        assert(max3(Vec3(1.0, 3.0, 2.0)) == 3.0)
        assert(max3(Vec3(1.0, 2.0, 3.0)) == 3.0)
    }

    @Test
    fun `should return minimum component`() {
        // then
        assert(min3(Vec3(1.0, 3.0, 2.0)) == 1.0)
        assert(min3(Vec3(3.0, 1.0, 2.0)) == 1.0)
        assert(min3(Vec3(3.0, 2.0, 1.0)) == 1.0)
    }

    @Test
    fun `should multiply Mat4 by Vec3`() {
        // given
        val m = Mat4(
            2.0, 0.0, 0.0, 0.0,
            0.0, 3.0, 0.0, 0.0,
            0.0, 0.0, 4.0, 0.0,
            10.0, 20.0, 30.0, 1.0
        )
        val v = Vec3(1.0, 1.0, 1.0)

        // then
        assert(mulMat4x4Float3(m, v) == Vec4(12.0, 23.0, 34.0, 1.0))
        assert(mulMat3x3Float3(m, v) == Vec3(2.0, 3.0, 4.0))
    }

    @Test
    fun `should calculate luminance`() {
        // then
        assert(luminance(Vec3(1.0, 0.0, 0.0)) == 0.2126)
        assert(luminance(Vec3(0.0, 1.0, 0.0)) == 0.7152)
        assert(luminance(Vec3(0.0, 0.0, 1.0)) == 0.0722)
        assert(luminance(Vec3(0.5)).isCloseTo(0.5, 1e-5))
    }

    @Test
    fun `should convert YCbCr to RGB`() {
        // given the values which the JPEG standard gives to these colors
        val gray = ycbcrToRgb(0.5, Vec2(0.5, 0.5))
        val red = ycbcrToRgb(0.299, Vec2(0.33126, 1.0))
        val blue = ycbcrToRgb(0.114, Vec2(1.0, 0.41869))

        // then
        assert(gray.isCloseTo(Vec3(0.5), 1e-3))
        assert(red.isCloseTo(Vec3(1.0, 0.0, 0.0), 1e-3))
        assert(blue.isCloseTo(Vec3(0.0, 0.0, 1.0), 1e-3))
    }

    @Test
    fun `should invert the filmic tone mapping`() {
        // given the curve which Filament calls filmic
        fun filmic(x: Vec3): Vec3 = (x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14)
        val hdr = Vec3(0.05, 0.5, 2.0)

        // when
        val restored = inverseTonemap(filmic(hdr))

        // then
        assert(restored.isCloseTo(hdr, 5e-3))
    }

    @Test
    fun `should clamp the color before inverting the tone mapping`() {
        // then
        assert(inverseTonemap(Vec3(-1.0, 2.0, 7.0)) == inverseTonemap(Vec3(0.0, 1.0, 1.0)))
        assert(inverseTonemapSRGB(Vec3(-1.0, 2.0, 7.0)) == inverseTonemapSRGB(Vec3(0.0, 1.0, 1.0)))
    }

    @Test
    fun `should decode sRGB before inverting the tone mapping`() {
        // given
        val color = Vec3(0.2, 0.5, 0.8)

        // when
        val linear = inverseTonemapSRGB(color)

        // then
        assert(linear.isCloseTo(inverseTonemap(pow(color, Vec3(2.2))), 1e-5))
    }

}

private fun Double.isCloseTo(other: Double, tolerance: Double): Boolean = abs(this - other) <= tolerance

private fun Vec3.isCloseTo(other: Vec3, tolerance: Double): Boolean =
    x.isCloseTo(other.x, tolerance) && y.isCloseTo(other.y, tolerance) && z.isCloseTo(other.z, tolerance)
