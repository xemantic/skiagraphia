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

class MatrixTest {

    private val m3 = Float3x3(
        1f, 2f, 3f,
        4f, 5f, 6f,
        7f, 8f, 10f
    )

    private val m4 = Float4x4(
        1f, 2f, 3f, 4f,
        5f, 6f, 7f, 8f,
        9f, 10f, 11f, 12f,
        13f, 14f, 15f, 16f
    )

    private val translation = Float4x4(
        Float4(1f, 0f, 0f, 0f),
        Float4(0f, 1f, 0f, 0f),
        Float4(0f, 0f, 1f, 0f),
        Float4(10f, 20f, 30f, 1f)
    )

    @Test
    fun `should take scalars in column-major order`() {
        // then
        assert(m3 == Float3x3(Float3(1f, 2f, 3f), Float3(4f, 5f, 6f), Float3(7f, 8f, 10f)))
        assert(m3[1] == Float3(4f, 5f, 6f))
        assert(m3[1][2] == 6f)
        assert(m4[3] == Float4(13f, 14f, 15f, 16f))
        assert(m4[3][0] == 13f)
    }

    @Test
    fun `should reject column index out of bounds`() {
        // then
        assertFailsWith<IndexOutOfBoundsException> { m3[3] }
        assertFailsWith<IndexOutOfBoundsException> { m4[4] }
    }

    @Test
    fun `should create diagonal matrix from a single scalar`() {
        // then
        assert(Float3x3(2f) == Float3x3(2f, 0f, 0f, 0f, 2f, 0f, 0f, 0f, 2f))
        assert(Float4x4(1f) * Float4(1f, 2f, 3f, 4f) == Float4(1f, 2f, 3f, 4f))
    }

    @Test
    fun `should convert between matrix sizes`() {
        // then
        assert(Float3x3(m4) == Float3x3(1f, 2f, 3f, 5f, 6f, 7f, 9f, 10f, 11f))
        assert(
            Float4x4(m3) == Float4x4(
                1f, 2f, 3f, 0f,
                4f, 5f, 6f, 0f,
                7f, 8f, 10f, 0f,
                0f, 0f, 0f, 1f
            )
        )
    }

    @Test
    fun `should multiply matrix by column vector`() {
        // then
        assert(m3 * Float3(1f, 2f, 3f) == Float3(30f, 36f, 45f))
        assert(translation * Float4(1f, 2f, 3f, 1f) == Float4(11f, 22f, 33f, 1f))
        assert(translation * Float4(1f, 2f, 3f, 0f) == Float4(1f, 2f, 3f, 0f))
    }

    @Test
    fun `should multiply row vector by matrix`() {
        // then
        assert(Float3(1f, 2f, 3f) * m3 == Float3(14f, 32f, 53f))
        assert(Float4(1f, 2f, 3f, 4f) * m4 == Float4(30f, 70f, 110f, 150f))
    }

    @Test
    fun `should multiply matrices so that the right one applies first`() {
        // given
        val scale = Float4x4(
            2f, 0f, 0f, 0f,
            0f, 2f, 0f, 0f,
            0f, 0f, 2f, 0f,
            0f, 0f, 0f, 1f
        )
        val shear = Float3x3(1f, 0f, 0f, 1f, 1f, 0f, 0f, 0f, 1f)
        val v = Float3(1f, 2f, 3f)

        // then
        assert(translation * scale * Float4(v, 1f) == Float4(12f, 24f, 36f, 1f))
        assert(scale * translation * Float4(v, 1f) == Float4(22f, 44f, 66f, 1f))
        assert((m3 * shear) * v == m3 * (shear * v))
        assert(m3 * shear != shear * m3)
    }

    @Test
    fun `should apply arithmetic operators component-wise`() {
        // given
        val one3 = Float3x3(Float3(1f), Float3(1f), Float3(1f))
        val one4 = Float4x4(Float4(1f), Float4(1f), Float4(1f), Float4(1f))

        // then
        assert(m3 + one3 == Float3x3(2f, 3f, 4f, 5f, 6f, 7f, 8f, 9f, 11f))
        assert(m3 + one3 - one3 == m3)
        assert(m3 * 2f == m3 + m3)
        assert(2f * m3 == m3 + m3)
        assert(m3 * 2f / 2f == m3)
        assert(-m3 == m3 * -1f)
        assert((m4 + one4)[3] == Float4(14f, 15f, 16f, 17f))
        assert(m4 + one4 - one4 == m4)
        assert(m4 * 2f == m4 + m4)
        assert(2f * m4 == m4 + m4)
        assert(m4 * 2f / 2f == m4)
        assert(-m4 == m4 * -1f)
    }

    @Test
    fun `should have equal hash codes when equal`() {
        // then
        assert(Float3x3(1f).hashCode() == Float3x3(1f).hashCode())
        assert(Float4x4(1f).hashCode() == Float4x4(1f).hashCode())
    }

    @Test
    fun `should multiply matrices component-wise with matrixCompMult`() {
        // then
        assert(
            matrixCompMult(m3, m3) == Float3x3(1f, 4f, 9f, 16f, 25f, 36f, 49f, 64f, 100f)
        )
        assert(matrixCompMult(m4, Float4x4(1f))[2] == Float4(0f, 0f, 11f, 0f))
    }

    @Test
    fun `should transpose matrix`() {
        // then
        assert(transpose(m3) == Float3x3(1f, 4f, 7f, 2f, 5f, 8f, 3f, 6f, 10f))
        assert(transpose(m4)[0] == Float4(1f, 5f, 9f, 13f))
        assert(transpose(transpose(m4)) == m4)
    }

    @Test
    fun `should calculate determinant`() {
        // given
        val swapped = Float4x4(translation[1], translation[0], translation[2], translation[3])

        // then
        assert(determinant(m3) == -3f)
        assert(determinant(m4) == 0f)
        assert(determinant(Float4x4(2f)) == 16f)
        assert(determinant(swapped) == -1f)
        assert(determinant(Float4x4(m3)) == -3f)
    }

    @Test
    fun `should invert matrix`() {
        // given
        val dense = Float4x4(
            4f, 1f, 2f, 1f,
            1f, 5f, 1f, 3f,
            2f, 0f, 6f, 1f,
            1f, 2f, 3f, 7f
        )

        // then
        assert(inverse(translation) * Float4(11f, 22f, 33f, 1f) == Float4(1f, 2f, 3f, 1f))
        assert(m3 * inverse(m3) isCloseTo Float3x3(1f))
        assert(dense * inverse(dense) isCloseTo Float4x4(1f))
        assert(inverse(dense) * dense isCloseTo Float4x4(1f))
    }

}
