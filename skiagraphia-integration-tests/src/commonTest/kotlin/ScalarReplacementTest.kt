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

package com.xemantic.skiagraphia.integration

import com.xemantic.kotlin.test.assert
import com.xemantic.skiagraphia.math.*
import kotlin.test.Test

/** Vectors are replaced with floats by the compiler plugin, this checks it with every backend. */
class ScalarReplacementTest {

    @Test
    fun `should calculate with local vectors like with floats`() {
        // given
        val p = floatArrayOf(1f, 2f, 3f)

        // when
        val position = Vec3f(p[0], p[1], p[2])
        val toCenter = Vec3f(0.5f) - position
        val force = toCenter / (dot(toCenter, toCenter) + 0.25f)
        val moved = position + force * 0.5f

        // then
        val x = 0.5f - 1f
        val y = 0.5f - 2f
        val z = 0.5f - 3f
        val d = (x * x + y * y + z * z) + 0.25f
        assert(moved.x == 1f + x / d * 0.5f)
        assert(moved.y == 2f + y / d * 0.5f)
        assert(moved.z == 3f + z / d * 0.5f)
    }

    @Test
    fun `should replace mutable vectors in loops conditions and lambdas`() {
        // given
        var a = Vec3f(1f, 2f, 3f)
        var sum = Vec3f(0f)

        // when
        for (i in 0 until 4) {
            val previous = a
            a = if (i % 2 == 0) a.yzx * 2f else a - 1f
            sum += previous
            listOf(1f, 2f).forEach { sum += a * it }
        }

        // then
        assert(Vec3f(a.x, a.y, a.z) == Vec3f(9f, 1f, 5f))
        assert(Vec3f(sum.x, sum.y, sum.z) == Vec3f(96f, 57f, 54f))
    }

    @Test
    fun `should transform by a local matrix`() {
        // given
        val m = Mat3f(1f, 2f, 3f, 4f, 5f, 6f, 7f, 8f, 9f)

        // when
        val v = m * Vec3f(1f, 2f, 3f) + m[1]

        // then
        assert(v.x == 34f)
        assert(v.y == 41f)
        assert(v.z == 48f)
    }

}
