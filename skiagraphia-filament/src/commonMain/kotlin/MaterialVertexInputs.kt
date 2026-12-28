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

import com.xemantic.skiagraphia.math.Mat4
import com.xemantic.skiagraphia.math.Vec2
import com.xemantic.skiagraphia.math.Vec3
import com.xemantic.skiagraphia.math.Vec4

/** The attributes of a vertex, see [Material.materialVertex]. */
public class MaterialVertexInputs(
    public val color: Vec4 = Vec4(1.0),
    public val uv0: Vec2 = Vec2(0.0),
    public val uv1: Vec2 = Vec2(0.0),
    public val worldNormal: Vec3 = Vec3(0.0, 0.0, 1.0),
    /** Relative to the camera, see [MaterialContext.getUserWorldFromWorldMatrix]. */
    public val worldPosition: Vec4 = Vec4(0.0, 0.0, 0.0, 1.0),
    /** Available only with [VertexDomain.DEVICE]. */
    public val clipSpaceTransform: Mat4 = Mat4(1.0)
) {

    /** Returns the inputs with the given ones replaced. */
    public fun copy(
        color: Vec4 = this.color,
        uv0: Vec2 = this.uv0,
        uv1: Vec2 = this.uv1,
        worldNormal: Vec3 = this.worldNormal,
        worldPosition: Vec4 = this.worldPosition,
        clipSpaceTransform: Mat4 = this.clipSpaceTransform
    ): MaterialVertexInputs = MaterialVertexInputs(
        color, uv0, uv1, worldNormal, worldPosition, clipSpaceTransform
    )

}
