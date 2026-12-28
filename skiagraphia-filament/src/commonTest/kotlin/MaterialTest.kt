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
import com.xemantic.skiagraphia.math.Vec2
import com.xemantic.skiagraphia.math.Vec3
import com.xemantic.skiagraphia.math.Vec4
import com.xemantic.skiagraphia.math.mix
import com.xemantic.skiagraphia.shader.Uniform
import kotlin.test.Test
import kotlin.test.assertFailsWith

/** Materials here are plain Kotlin, because the compiler plugin is not applied to this module. */
class MaterialTest {

    class Gold(
        @Uniform val smoothest: Double
    ) : LitMaterial {

        override fun MaterialFragment.material() = LitInputs(
            baseColor = Vec4(1.0, 0.75, 0.25, 1.0),
            metallic = 1.0,
            roughness = mix(smoothest, 1.0, getUV0().y * getNdotV())
        )

        override fun MaterialVertex.materialVertex(
            inputs: MaterialVertexInputs
        ) = inputs.copy(
            worldPosition = inputs.worldPosition + Vec4(0.0, getUserTime().x, 0.0, 0.0)
        )

    }

    @Test
    fun `should run material on the CPU using only the functions it calls`() {
        // given
        val gold = Gold(smoothest = 0.5)
        val fragment = object : MaterialFragment {
            override fun getUV0() = Vec2(0.0, 1.0)
            override fun getWorldGeometricNormalVector() = Vec3(0.0, 0.0, 1.0)
            override fun getWorldViewVector() = Vec3(0.0, 0.75, 0.5)
        }

        // when
        val inputs = with(gold) { fragment.material() }

        // then
        assert(inputs.metallic == 1.0)
        assert(inputs.roughness == 0.75)
        assert(inputs.reflectance == 0.5)
    }

    @Test
    fun `should run material vertex function on the CPU`() {
        // given
        val gold = Gold(smoothest = 0.5)
        val vertex = object : MaterialVertex {
            override fun getUserTime() = Vec4(2.0, 0.0, 0.0, 0.0)
        }

        // when
        val inputs = with(gold) {
            vertex.materialVertex(MaterialVertexInputs(uv0 = Vec2(0.5)))
        }

        // then
        assert(inputs.worldPosition == Vec4(0.0, 2.0, 0.0, 1.0))
        assert(inputs.uv0 == Vec2(0.5))
    }

    @Test
    fun `should tell which function has to be faked`() {
        // given
        val gold = Gold(smoothest = 0.5)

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
        assert(LitInputs().sheenColor == Vec3(0.0))
        assert(ClothInputs().sheenColor == Vec3(1.0))
        assert(ClothInputs().subsurfaceColor == Vec3(0.0))
        assert(SubsurfaceInputs().subsurfaceColor == Vec3(1.0))
    }

    @Test
    fun `should reflect the view vector about the normal`() {
        // given
        val fragment = object : MaterialFragment {
            override fun getWorldGeometricNormalVector() = Vec3(0.0, 1.0, 0.0)
            override fun getWorldViewVector() = Vec3(0.75, 0.5, 0.0)
        }

        // then
        assert(fragment.getWorldReflectedVector() == Vec3(-0.75, 0.5, 0.0))
    }

    @Test
    fun `should fail to return the source when the compiler plugin is not applied`() {
        // when
        val exception = assertFailsWith<IllegalStateException> { filamentMaterial<Gold>() }

        // then
        assert("filamentMaterial()" in exception.message!!)
    }

}
