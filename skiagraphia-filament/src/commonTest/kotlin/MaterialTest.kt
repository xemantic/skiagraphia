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
import com.xemantic.skiagraphia.math.Float2
import com.xemantic.skiagraphia.math.Float3
import com.xemantic.skiagraphia.math.Float4
import com.xemantic.skiagraphia.math.mix
import com.xemantic.skiagraphia.shader.Uniform
import kotlin.test.Test
import kotlin.test.assertFailsWith

/** Materials here are plain Kotlin, because the compiler plugin is not applied to this module. */
class MaterialTest {

    class Gold(
        @Uniform val smoothest: Float
    ) : LitMaterial {

        override fun MaterialFragment.material() = LitInputs(
            baseColor = Float4(1f, 0.75f, 0.25f, 1f),
            metallic = 1f,
            roughness = mix(smoothest, 1f, getUV0().y * getNdotV())
        )

        override fun MaterialVertex.materialVertex(
            inputs: MaterialVertexInputs
        ) = inputs.copy(
            worldPosition = inputs.worldPosition + Float4(0f, getUserTime().x, 0f, 0f)
        )

    }

    @Test
    fun `should run material on the CPU using only the functions it calls`() {
        // given
        val gold = Gold(smoothest = 0.5f)
        val fragment = object : MaterialFragment {
            override fun getUV0() = Float2(0f, 1f)
            override fun getWorldGeometricNormalVector() = Float3(0f, 0f, 1f)
            override fun getWorldViewVector() = Float3(0f, 0.75f, 0.5f)
        }

        // when
        val inputs = with(gold) { fragment.material() }

        // then
        assert(inputs.metallic == 1f)
        assert(inputs.roughness == 0.75f)
        assert(inputs.reflectance == 0.5f)
    }

    @Test
    fun `should run material vertex function on the CPU`() {
        // given
        val gold = Gold(smoothest = 0.5f)
        val vertex = object : MaterialVertex {
            override fun getUserTime() = Float4(2f, 0f, 0f, 0f)
        }

        // when
        val inputs = with(gold) {
            vertex.materialVertex(MaterialVertexInputs(uv0 = Float2(0.5f)))
        }

        // then
        assert(inputs.worldPosition == Float4(0f, 2f, 0f, 1f))
        assert(inputs.uv0 == Float2(0.5f))
    }

    @Test
    fun `should tell which function has to be faked`() {
        // given
        val gold = Gold(smoothest = 0.5f)

        // when
        val error = assertFailsWith<NotImplementedError> {
            with(gold) { object : MaterialFragment {}.material() }
        }

        // then
        assert("getUV0()" in error.message!!)
    }

    @Test
    fun `should have defaults depending on the shading model`() {
        // then
        assert(LitInputs().sheenColor == Float3(0f))
        assert(ClothInputs().sheenColor == Float3(1f))
        assert(ClothInputs().subsurfaceColor == Float3(0f))
        assert(SubsurfaceInputs().subsurfaceColor == Float3(1f))
    }

    @Test
    fun `should reflect the view vector about the normal`() {
        // given
        val fragment = object : MaterialFragment {
            override fun getWorldGeometricNormalVector() = Float3(0f, 1f, 0f)
            override fun getWorldViewVector() = Float3(0.75f, 0.5f, 0f)
        }

        // then
        assert(fragment.getWorldReflectedVector() == Float3(-0.75f, 0.5f, 0f))
    }

    @Test
    fun `should fail to return the source when the compiler plugin is not applied`() {
        // when
        val exception = assertFailsWith<IllegalStateException> { filamentMaterial<Gold>() }

        // then
        assert("filamentMaterial()" in exception.message!!)
    }

}
