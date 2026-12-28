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

package com.xemantic.skiagraphia.math

import com.xemantic.kotlin.test.assert
import kotlin.math.*
import kotlin.test.Test

private const val PI = kotlin.math.PI.toFloat()

private const val HALF_PI = (kotlin.math.PI / 2.0).toFloat()

class ShaderFunctionsTest {

    @Test
    fun `should convert angles`() {
        // then
        assert(radians(180f) isCloseTo PI)
        assert(degrees(HALF_PI) isCloseTo 90f)
        assert(radians(Float2(180f, 90f)) isCloseTo Float2(PI, HALF_PI))
    }

    @Test
    fun `should calculate trigonometric functions`() {
        // then
        assert(sin(HALF_PI) isCloseTo 1f)
        assert(cos(PI) isCloseTo -1f)
        assert(tan(PI / 4f) isCloseTo 1f)
        assert(asin(1f) isCloseTo HALF_PI)
        assert(acos(1f) isCloseTo 0f)
        assert(atan(1f) isCloseTo PI / 4f)
        assert(sin(Float3(0f, HALF_PI, PI)) isCloseTo Float3(0f, 1f, 0f))
        assert(cos(Float2(0f, HALF_PI)) isCloseTo Float2(1f, 0f))
        assert(atan(Float4(0f, 1f, -1f, 0f)) isCloseTo Float4(0f, PI / 4f, -PI / 4f, 0f))
    }

    @Test
    fun `should respect quadrant in two-argument atan`() {
        // then
        assert(atan(1f, -1f) isCloseTo 3f * PI / 4f)
        assert(atan(-1f, -1f) isCloseTo -3f * PI / 4f)
        assert(atan(Float2(1f, 0f), Float2(0f, 1f)) isCloseTo Float2(HALF_PI, 0f))
    }

    @Test
    fun `should invert hyperbolic functions`() {
        // then
        assert(asinh(sinh(0.5f)) isCloseTo 0.5f)
        assert(acosh(cosh(0.5f)) isCloseTo 0.5f)
        assert(atanh(tanh(0.5f)) isCloseTo 0.5f)
        assert(tanh(0.5f) isCloseTo sinh(0.5f) / cosh(0.5f))
    }

    @Test
    fun `should calculate exponential functions`() {
        // then
        assert(pow(2f, 3f) isCloseTo 8f)
        assert(pow(Float3(1f, 2f, 3f), Float3(2f)) isCloseTo Float3(1f, 4f, 9f))
        assert(exp(0f) isCloseTo 1f)
        assert(log(exp(2f)) isCloseTo 2f)
        assert(exp2(3f) isCloseTo 8f)
        assert(log2(8f) isCloseTo 3f)
        assert(sqrt(Float2(4f, 9f)) isCloseTo Float2(2f, 3f))
        assert(inversesqrt(4f) isCloseTo 0.5f)
    }

    @Test
    fun `should calculate sign and absolute value`() {
        // then
        assert(abs(Float3(-1f, 0f, 2f)) == Float3(1f, 0f, 2f))
        assert(sign(Float3(-5f, 0f, 5f)) == Float3(-1f, 0f, 1f))
    }

    @Test
    fun `should round`() {
        // given
        val v = Float2(-1.25f, 1.75f)

        // then
        assert(floor(v) == Float2(-2f, 1f))
        assert(ceil(v) == Float2(-1f, 2f))
        assert(trunc(v) == Float2(-1f, 1f))
        assert(round(v) == Float2(-1f, 2f))
    }

    @Test
    fun `should calculate fract as distance from floor`() {
        // then
        assert(fract(1.25f) == 0.25f)
        assert(fract(-0.25f) == 0.75f)
        assert(fract(Float2(1.5f, -1.25f)) == Float2(0.5f, 0.75f))
    }

    @Test
    fun `should calculate mod with the sign of the divisor`() {
        // then
        assert(mod(5f, 3f) == 2f)
        assert(mod(-1f, 3f) == 2f)
        assert(mod(1f, -3f) == -2f)
        assert(mod(Float2(-1f, 4f), 3f) == Float2(2f, 1f))
        assert(mod(Float2(5f, 5f), Float2(3f, 4f)) == Float2(2f, 1f))
    }

    @Test
    fun `should calculate min and max`() {
        // given
        val a = Float3(1f, 5f, 3f)
        val b = Float3(4f, 2f, 3f)

        // then
        assert(min(1f, 2f) == 1f)
        assert(max(1f, 2f) == 2f)
        assert(min(a, b) == Float3(1f, 2f, 3f))
        assert(max(a, b) == Float3(4f, 5f, 3f))
        assert(min(a, 2f) == Float3(1f, 2f, 2f))
        assert(max(a, 2f) == Float3(2f, 5f, 3f))
    }

    @Test
    fun `should clamp`() {
        // then
        assert(clamp(5f, 0f, 1f) == 1f)
        assert(clamp(Float3(-1f, 0.5f, 5f), 0f, 1f) == Float3(0f, 0.5f, 1f))
        assert(clamp(Float2(-1f, 5f), Float2(0f, 1f), Float2(1f, 2f)) == Float2(0f, 2f))
    }

    @Test
    fun `should mix`() {
        // given
        val black = Float3(0f)
        val color = Float3(1f, 2f, 4f)

        // then
        assert(mix(2f, 4f, 0.5f) == 3f)
        assert(mix(black, color, 0f) == black)
        assert(mix(black, color, 1f) == color)
        assert(mix(black, color, 0.5f) == Float3(0.5f, 1f, 2f))
        assert(mix(black, color, Float3(0f, 0.5f, 1f)) == Float3(0f, 1f, 4f))
    }

    @Test
    fun `should step`() {
        // then
        assert(step(0.5f, 0.25f) == 0f)
        assert(step(0.5f, 0.5f) == 1f)
        assert(step(0.5f, Float2(0.25f, 0.75f)) == Float2(0f, 1f))
        assert(step(Float2(1f, 0f), Float2(0.5f)) == Float2(0f, 1f))
    }

    @Test
    fun `should smoothstep`() {
        // then
        assert(smoothstep(0f, 2f, -1f) == 0f)
        assert(smoothstep(0f, 2f, 0.5f) == 0.15625f)
        assert(smoothstep(0f, 2f, 1f) == 0.5f)
        assert(smoothstep(0f, 2f, 3f) == 1f)
        assert(smoothstep(0f, 2f, Float2(1f, 3f)) == Float2(0.5f, 1f))
        assert(smoothstep(Float2(0f, 1f), Float2(2f, 3f), Float2(1f)) == Float2(0.5f, 0f))
    }

    @Test
    fun `should calculate length and distance`() {
        // then
        assert(length(Float2(3f, 4f)) == 5f)
        assert(length(Float3(2f, 3f, 6f)) == 7f)
        assert(length(Float4(1f, 1f, 1f, 1f)) == 2f)
        assert(distance(Float2(1f, 1f), Float2(4f, 5f)) == 5f)
    }

    @Test
    fun `should calculate dot product`() {
        // then
        assert(dot(Float2(1f, 2f), Float2(3f, 4f)) == 11f)
        assert(dot(Float3(1f, 2f, 3f), Float3(4f, 5f, 6f)) == 32f)
        assert(dot(Float4(1f, 2f, 3f, 4f), Float4(5f, 6f, 7f, 8f)) == 70f)
    }

    @Test
    fun `should calculate right-handed cross product`() {
        // given
        val x = Float3(1f, 0f, 0f)
        val y = Float3(0f, 1f, 0f)
        val z = Float3(0f, 0f, 1f)

        // then
        assert(cross(x, y) == z)
        assert(cross(y, z) == x)
        assert(cross(z, x) == y)
        assert(cross(y, x) == -z)
    }

    @Test
    fun `should normalize`() {
        // then
        assert(normalize(Float2(3f, 4f)) isCloseTo Float2(0.6f, 0.8f))
        assert(normalize(Float3(0f, 0f, 5f)) isCloseTo Float3(0f, 0f, 1f))
        assert(normalize(Float4(2f)) isCloseTo Float4(0.5f))
    }

    @Test
    fun `should flip normal facing away with faceforward`() {
        // given
        val n = Float3(0f, 0f, 1f)

        // then
        assert(faceforward(n, Float3(0f, 0f, -1f), n) == n)
        assert(faceforward(n, Float3(0f, 0f, 1f), n) == -n)
    }

    @Test
    fun `should reflect`() {
        // then
        assert(reflect(Float2(1f, -1f), Float2(0f, 1f)) == Float2(1f, 1f))
        assert(reflect(Float3(1f, -1f, 2f), Float3(0f, 1f, 0f)) == Float3(1f, 1f, 2f))
    }

    @Test
    fun `should refract`() {
        // given
        val n = Float3(0f, 1f, 0f)
        val i = normalize(Float3(1f, -1f, 0f))

        // when
        val refracted = refract(i, n, 0.5f)

        // then the ratio of sines follows Snell's law
        assert(refracted isCloseTo Float3(sqrt(0.125f), -sqrt(0.875f), 0f))
        assert(refract(i, n, 1f) isCloseTo i)
    }

    @Test
    fun `should refract to zero on total internal reflection`() {
        // given
        val i = normalize(Float3(1f, -1f, 0f))

        // when
        val refracted = refract(i, Float3(0f, 1f, 0f), 1.5f)

        // then
        assert(refracted == Float3(0f))
    }

}
