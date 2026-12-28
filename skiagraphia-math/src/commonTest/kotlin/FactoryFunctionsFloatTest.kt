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

class FactoryFunctionsFloatTest {

    private val xy = Vec2f(1f, 2f)

    private val zw = Vec2f(3f, 4f)

    @Test
    fun `should create vectors from scalars`() {
        // then
        assert(vec2f(1f, 2f) == Vec2f(1f, 2f))
        assert(vec3f(1f, 2f, 3f) == Vec3f(1f, 2f, 3f))
        assert(vec4f(1f, 2f, 3f, 4f) == Vec4f(1f, 2f, 3f, 4f))
    }

    @Test
    fun `should fill all components from a single scalar`() {
        // then
        assert(vec2f(5f) == Vec2f(5f, 5f))
        assert(vec3f(5f) == Vec3f(5f, 5f, 5f))
        assert(vec4f(5f) == Vec4f(5f, 5f, 5f, 5f))
    }

    @Test
    fun `should compose vectors from smaller ones`() {
        // given
        val expected3 = Vec3f(1f, 2f, 3f)
        val expected4 = Vec4f(1f, 2f, 3f, 4f)

        // then
        assert(vec3f(xy, 3f) == expected3)
        assert(vec3f(1f, Vec2f(2f, 3f)) == expected3)
        assert(vec4f(expected3, 4f) == expected4)
        assert(vec4f(1f, Vec3f(2f, 3f, 4f)) == expected4)
        assert(vec4f(xy, zw) == expected4)
        assert(vec4f(xy, 3f, 4f) == expected4)
        assert(vec4f(1f, Vec2f(2f, 3f), 4f) == expected4)
        assert(vec4f(1f, 2f, zw) == expected4)
    }

    @Test
    fun `should create 3x3 matrices`() {
        // given
        val expected = Mat3f(Vec3f(1f, 2f, 3f), Vec3f(4f, 5f, 6f), Vec3f(7f, 8f, 9f))

        // then
        assert(mat3f(vec3f(1f, 2f, 3f), vec3f(4f, 5f, 6f), vec3f(7f, 8f, 9f)) == expected)
        assert(mat3f(1f, 2f, 3f, 4f, 5f, 6f, 7f, 8f, 9f) == expected)
        assert(mat3f(2f) == Mat3f(2f))
        assert(mat3f(Mat4f(expected)) == expected)
    }

    @Test
    fun `should create 4x4 matrices`() {
        // given
        val expected = Mat4f(
            Vec4f(1f, 2f, 3f, 4f), Vec4f(5f, 6f, 7f, 8f), Vec4f(9f, 10f, 11f, 12f), Vec4f(13f, 14f, 15f, 16f)
        )

        // then
        assert(
            mat4f(
                vec4f(1f, 2f, 3f, 4f), vec4f(5f, 6f, 7f, 8f), vec4f(9f, 10f, 11f, 12f), vec4f(13f, 14f, 15f, 16f)
            ) == expected
        )
        assert(
            mat4f(1f, 2f, 3f, 4f, 5f, 6f, 7f, 8f, 9f, 10f, 11f, 12f, 13f, 14f, 15f, 16f) == expected
        )
        assert(mat4f(2f) == Mat4f(2f))
        assert(mat4f(Mat3f(expected)) == Mat4f(Mat3f(expected)))
    }

}
