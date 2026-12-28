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

import com.xemantic.skiagraphia.math.Float2
import com.xemantic.skiagraphia.math.Float3
import com.xemantic.skiagraphia.math.Float4
import com.xemantic.skiagraphia.math.Float4x4

/** The attributes of a vertex, see [Material.materialVertex]. */
public class MaterialVertexInputs(
    public val color: Float4 = Float4(1f),
    public val uv0: Float2 = Float2(0f),
    public val uv1: Float2 = Float2(0f),
    public val worldNormal: Float3 = Float3(0f, 0f, 1f),
    /** Relative to the camera, see [MaterialContext.getUserWorldFromWorldMatrix]. */
    public val worldPosition: Float4 = Float4(0f, 0f, 0f, 1f),
    /** Available only with [VertexDomain.DEVICE]. */
    public val clipSpaceTransform: Float4x4 = Float4x4(1f)
) {

    /** Returns the inputs with the given ones replaced. */
    public fun copy(
        color: Float4 = this.color,
        uv0: Float2 = this.uv0,
        uv1: Float2 = this.uv1,
        worldNormal: Float3 = this.worldNormal,
        worldPosition: Float4 = this.worldPosition,
        clipSpaceTransform: Float4x4 = this.clipSpaceTransform
    ): MaterialVertexInputs = MaterialVertexInputs(
        color, uv0, uv1, worldNormal, worldPosition, clipSpaceTransform
    )

}
