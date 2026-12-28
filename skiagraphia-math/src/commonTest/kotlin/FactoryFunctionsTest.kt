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

class FactoryFunctionsTest {

    private val xy = Float2(1f, 2f)

    private val zw = Float2(3f, 4f)

    @Test
    fun `should create vectors from scalars`() {
        // then
        assert(float2(1f, 2f) == Float2(1f, 2f))
        assert(float3(1f, 2f, 3f) == Float3(1f, 2f, 3f))
        assert(float4(1f, 2f, 3f, 4f) == Float4(1f, 2f, 3f, 4f))
    }

    @Test
    fun `should fill all components from a single scalar`() {
        // then
        assert(float2(5f) == Float2(5f, 5f))
        assert(float3(5f) == Float3(5f, 5f, 5f))
        assert(float4(5f) == Float4(5f, 5f, 5f, 5f))
    }

    @Test
    fun `should compose vectors from smaller ones`() {
        // given
        val expected3 = Float3(1f, 2f, 3f)
        val expected4 = Float4(1f, 2f, 3f, 4f)

        // then
        assert(float3(xy, 3f) == expected3)
        assert(float3(1f, Float2(2f, 3f)) == expected3)
        assert(float4(expected3, 4f) == expected4)
        assert(float4(1f, Float3(2f, 3f, 4f)) == expected4)
        assert(float4(xy, zw) == expected4)
        assert(float4(xy, 3f, 4f) == expected4)
        assert(float4(1f, Float2(2f, 3f), 4f) == expected4)
        assert(float4(1f, 2f, zw) == expected4)
    }

    @Test
    fun `should create 3x3 matrices`() {
        // given
        val expected = Float3x3(Float3(1f, 2f, 3f), Float3(4f, 5f, 6f), Float3(7f, 8f, 9f))

        // then
        assert(float3x3(float3(1f, 2f, 3f), float3(4f, 5f, 6f), float3(7f, 8f, 9f)) == expected)
        assert(float3x3(1f, 2f, 3f, 4f, 5f, 6f, 7f, 8f, 9f) == expected)
        assert(float3x3(2f) == Float3x3(2f))
        assert(float3x3(Float4x4(expected)) == expected)
    }

    @Test
    fun `should create 4x4 matrices`() {
        // given
        val expected = Float4x4(
            Float4(1f, 2f, 3f, 4f), Float4(5f, 6f, 7f, 8f), Float4(9f, 10f, 11f, 12f), Float4(13f, 14f, 15f, 16f)
        )

        // then
        assert(
            float4x4(
                float4(1f, 2f, 3f, 4f), float4(5f, 6f, 7f, 8f), float4(9f, 10f, 11f, 12f), float4(13f, 14f, 15f, 16f)
            ) == expected
        )
        assert(
            float4x4(1f, 2f, 3f, 4f, 5f, 6f, 7f, 8f, 9f, 10f, 11f, 12f, 13f, 14f, 15f, 16f) == expected
        )
        assert(float4x4(2f) == Float4x4(2f))
        assert(float4x4(Float3x3(expected)) == Float4x4(Float3x3(expected)))
    }

}
