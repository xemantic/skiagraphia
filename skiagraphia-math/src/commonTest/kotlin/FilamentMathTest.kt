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

class FilamentMathTest {

    @Test
    fun `should define constants`() {
        // then
        assert(PI isCloseTo 3.1415927f)
        assert(HALF_PI isCloseTo 1.5707964f)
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

}
