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
import kotlin.test.Test
import kotlin.test.assertFailsWith

class VectorTest {

    @Test
    fun `should add vectors`() {
        // when
        val sum = Float3(1f, 2f, 3f) + Float3(4f, 5f, 6f)

        // then
        assert(sum == Float3(5f, 7f, 9f))
        assert(Float2(1f, 2f) + Float2(3f, 4f) == Float2(4f, 6f))
        assert(Float4(1f, 2f, 3f, 4f) + Float4(5f, 6f, 7f, 8f) == Float4(6f, 8f, 10f, 12f))
    }

    @Test
    fun `should subtract vectors`() {
        // when
        val difference = Float3(5f, 7f, 9f) - Float3(1f, 2f, 3f)

        // then
        assert(difference == Float3(4f, 5f, 6f))
        assert(Float2(5f, 7f) - Float2(1f, 2f) == Float2(4f, 5f))
        assert(Float4(5f, 7f, 9f, 11f) - Float4(1f, 2f, 3f, 4f) == Float4(4f, 5f, 6f, 7f))
    }

    @Test
    fun `should multiply vectors component-wise`() {
        // when
        val product = Float3(1f, 2f, 3f) * Float3(4f, 5f, 6f)

        // then
        assert(product == Float3(4f, 10f, 18f))
        assert(Float2(1f, 2f) * Float2(4f, 5f) == Float2(4f, 10f))
        assert(Float4(1f, 2f, 3f, 4f) * Float4(4f, 5f, 6f, 7f) == Float4(4f, 10f, 18f, 28f))
    }

    @Test
    fun `should divide vectors component-wise`() {
        // when
        val quotient = Float3(4f, 10f, 18f) / Float3(1f, 2f, 3f)

        // then
        assert(quotient == Float3(4f, 5f, 6f))
        assert(Float2(4f, 10f) / Float2(1f, 2f) == Float2(4f, 5f))
        assert(Float4(4f, 10f, 18f, 28f) / Float4(1f, 2f, 3f, 4f) == Float4(4f, 5f, 6f, 7f))
    }

    @Test
    fun `should apply scalar on the right to every component`() {
        // given
        val a = Float2(2f, 4f)
        val b = Float3(2f, 4f, 6f)
        val c = Float4(2f, 4f, 6f, 8f)

        // then
        assert(a + 1f == Float2(3f, 5f))
        assert(a - 1f == Float2(1f, 3f))
        assert(a * 2f == Float2(4f, 8f))
        assert(a / 2f == Float2(1f, 2f))
        assert(b + 1f == Float3(3f, 5f, 7f))
        assert(b - 1f == Float3(1f, 3f, 5f))
        assert(b * 2f == Float3(4f, 8f, 12f))
        assert(b / 2f == Float3(1f, 2f, 3f))
        assert(c + 1f == Float4(3f, 5f, 7f, 9f))
        assert(c - 1f == Float4(1f, 3f, 5f, 7f))
        assert(c * 2f == Float4(4f, 8f, 12f, 16f))
        assert(c / 2f == Float4(1f, 2f, 3f, 4f))
    }

    @Test
    fun `should apply scalar on the left to every component`() {
        // given
        val a = Float2(2f, 4f)
        val b = Float3(2f, 4f, 8f)
        val c = Float4(2f, 4f, 8f, 16f)

        // then
        assert(1f + a == Float2(3f, 5f))
        assert(1f - a == Float2(-1f, -3f))
        assert(2f * a == Float2(4f, 8f))
        assert(8f / a == Float2(4f, 2f))
        assert(1f + b == Float3(3f, 5f, 9f))
        assert(1f - b == Float3(-1f, -3f, -7f))
        assert(2f * b == Float3(4f, 8f, 16f))
        assert(8f / b == Float3(4f, 2f, 1f))
        assert(1f + c == Float4(3f, 5f, 9f, 17f))
        assert(1f - c == Float4(-1f, -3f, -7f, -15f))
        assert(2f * c == Float4(4f, 8f, 16f, 32f))
        assert(16f / c == Float4(8f, 4f, 2f, 1f))
    }

    @Test
    fun `should negate vectors`() {
        // then
        assert(-Float2(1f, -2f) == Float2(-1f, 2f))
        assert(-Float3(1f, -2f, 3f) == Float3(-1f, 2f, -3f))
        assert(-Float4(1f, -2f, 3f, -4f) == Float4(-1f, 2f, -3f, 4f))
    }

    @Test
    fun `should support compound assignment without altering aliases`() {
        // given
        val original = Float3(1f, 2f, 3f)
        var color = original

        // when
        color += Float3(1f)
        color *= 2f

        // then
        assert(color == Float3(4f, 6f, 8f))
        assert(original == Float3(1f, 2f, 3f))
    }

    @Test
    fun `should fill all components from a single scalar`() {
        // then
        assert(Float2(1f) == Float2(1f, 1f))
        assert(Float3(1f) == Float3(1f, 1f, 1f))
        assert(Float4(1f) == Float4(1f, 1f, 1f, 1f))
    }

    @Test
    fun `should compose vectors from smaller ones`() {
        // given
        val ab = Float2(1f, 2f)
        val abc = Float3(1f, 2f, 3f)

        // then
        assert(Float3(ab, 3f) == Float3(1f, 2f, 3f))
        assert(Float3(3f, ab) == Float3(3f, 1f, 2f))
        assert(Float4(abc, 4f) == Float4(1f, 2f, 3f, 4f))
        assert(Float4(4f, abc) == Float4(4f, 1f, 2f, 3f))
        assert(Float4(ab, ab) == Float4(1f, 2f, 1f, 2f))
        assert(Float4(ab, 3f, 4f) == Float4(1f, 2f, 3f, 4f))
        assert(Float4(3f, ab, 4f) == Float4(3f, 1f, 2f, 4f))
        assert(Float4(3f, 4f, ab) == Float4(3f, 4f, 1f, 2f))
    }

    @Test
    fun `should access components by index`() {
        // given
        val a = Float2(1f, 2f)
        val b = Float3(1f, 2f, 3f)
        val c = Float4(1f, 2f, 3f, 4f)

        // then
        assert((0..1).map { a[it] } == listOf(1f, 2f))
        assert((0..2).map { b[it] } == listOf(1f, 2f, 3f))
        assert((0..3).map { c[it] } == listOf(1f, 2f, 3f, 4f))
    }

    @Test
    fun `should reject index out of bounds`() {
        // then
        assertFailsWith<IndexOutOfBoundsException> { Float2(0f)[2] }
        assertFailsWith<IndexOutOfBoundsException> { Float3(0f)[3] }
        assertFailsWith<IndexOutOfBoundsException> { Float4(0f)[-1] }
    }

    @Test
    fun `should treat negative zero as equal to zero`() {
        // given
        val zero = Float3(0f)
        val negativeZero = -zero

        // then
        assert(negativeZero == zero)
        assert(negativeZero.hashCode() == zero.hashCode())
        assert(Float2(-0f) == Float2(0f))
        assert(Float2(-0f).hashCode() == Float2(0f).hashCode())
        assert(Float4(-0f) == Float4(0f))
        assert(Float4(-0f).hashCode() == Float4(0f).hashCode())
    }

    @Test
    fun `should tell different vectors apart`() {
        // then
        assert(Float2(1f, 2f) != Float2(1f, 3f))
        assert(Float3(1f, 2f, 3f) != Float3(1f, 2f, 4f))
        assert(Float4(1f, 2f, 3f, 4f) != Float4(1f, 2f, 3f, 5f))
    }

    @Test
    fun `should equal itself when containing NaN`() {
        // given
        val a = Float3(Float.NaN, 0f, 0f)

        // then
        assert(a == Float3(Float.NaN, 0f, 0f))
        assert(a in setOf(a))
    }

}
