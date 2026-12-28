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
import com.xemantic.skiagraphia.math.Float3x3
import com.xemantic.skiagraphia.math.Float4
import com.xemantic.skiagraphia.math.Float4x4
import com.xemantic.skiagraphia.math.dot
import com.xemantic.skiagraphia.math.mod
import com.xemantic.skiagraphia.math.mulMat4x4Float3
import com.xemantic.skiagraphia.math.times
import com.xemantic.skiagraphia.math.xyz
import kotlin.math.max

// The shader public API of Filament,
// see https://google.github.io/filament/Materials.md.html#shaderpublicapis

/**
 * The functions of the shader public API of Filament available in both stages.
 *
 * To run a material on the CPU, implement only the functions which it calls. The functions which
 * can be expressed with the others have a default implementation, the rest of them throw.
 */
public interface MaterialContext {

    public fun getResolution(): Float4 = notFaked("getResolution()")

    public fun getWorldCameraPosition(): Float3 = getWorldFromViewMatrix()[3].xyz

    /** The fraction of the current second, from 0 to 1, see [getUserTime] for a longer period. */
    public fun getTime(): Float = notFaked("getTime()")

    /** The time in seconds as `(time, time - x, 0, 0)`, the second one being the lost precision. */
    public fun getUserTime(): Float4 = notFaked("getUserTime()")

    public fun getUserTimeMod(m: Float): Float {
        val time = getUserTime()
        return mod(mod(time.x, m) + mod(time.y, m), m)
    }

    public fun getExposure(): Float = notFaked("getExposure()")

    public fun getEV100(): Float = notFaked("getEV100()")

    public fun getViewFromWorldMatrix(): Float4x4 = notFaked("getViewFromWorldMatrix()")

    public fun getWorldFromViewMatrix(): Float4x4 = notFaked("getWorldFromViewMatrix()")

    public fun getClipFromViewMatrix(): Float4x4 = notFaked("getClipFromViewMatrix()")

    public fun getViewFromClipMatrix(): Float4x4 = notFaked("getViewFromClipMatrix()")

    public fun getEyeFromViewMatrix(): Float4x4 = notFaked("getEyeFromViewMatrix()")

    public fun getClipFromWorldMatrix(): Float4x4 = notFaked("getClipFromWorldMatrix()")

    public fun getWorldFromClipMatrix(): Float4x4 = notFaked("getWorldFromClipMatrix()")

    public fun getUserWorldFromWorldMatrix(): Float4x4 = notFaked("getUserWorldFromWorldMatrix()")

    public fun getEyeIndex(): Int = 0

    public fun getObjectUserData(): Float = notFaked("getObjectUserData()")

    public fun getMaterialGlobal0(): Float4 = notFaked("getMaterialGlobal0()")

    public fun getMaterialGlobal1(): Float4 = notFaked("getMaterialGlobal1()")

    public fun getMaterialGlobal2(): Float4 = notFaked("getMaterialGlobal2()")

    public fun getMaterialGlobal3(): Float4 = notFaked("getMaterialGlobal3()")

    /** Does what it does with OpenGL, other backends flip the vertical coordinate. */
    public fun uvToRenderTargetUV(uv: Float2): Float2 = uv

}

/** The functions available in the vertex stage. */
public interface MaterialVertex : MaterialContext {

    /** The position in the domain of the material, see [MaterialSettings.vertexDomain]. */
    public fun getPosition(): Float4 = notFaked("getPosition()")

    public fun getVertexIndex(): Int = notFaked("getVertexIndex()")

    public fun getWorldFromModelMatrix(): Float4x4 = notFaked("getWorldFromModelMatrix()")

    public fun getWorldFromModelNormalMatrix(): Float3x3 = notFaked("getWorldFromModelNormalMatrix()")

    public fun getCustom0(): Float4 = notFaked("getCustom0()")

    public fun getCustom1(): Float4 = notFaked("getCustom1()")

    public fun getCustom2(): Float4 = notFaked("getCustom2()")

    public fun getCustom3(): Float4 = notFaked("getCustom3()")

    public fun getCustom4(): Float4 = notFaked("getCustom4()")

    public fun getCustom5(): Float4 = notFaked("getCustom5()")

    public fun getCustom6(): Float4 = notFaked("getCustom6()")

    public fun getCustom7(): Float4 = notFaked("getCustom7()")

}

/**
 * The functions available in the fragment stage, no matter whether the normal is known already.
 *
 * Use it as the receiver of a helper function which is needed by both
 * [normal][SurfaceMaterial.normal] and [material][Material.material].
 */
public interface SurfaceFragment : MaterialContext {

    public fun getColor(): Float4 = notFaked("getColor()")

    public fun getUV0(): Float2 = notFaked("getUV0()")

    public fun getUV1(): Float2 = notFaked("getUV1()")

    /** Available only with [Blending.MASKED]. */
    public fun getMaskThreshold(): Float = notFaked("getMaskThreshold()")

    /** The tangent, bitangent and normal in the world space, before normal mapping. */
    public fun getWorldTangentFrame(): Float3x3 = notFaked("getWorldTangentFrame()")

    /** Relative to the camera, see [getUserWorldPosition]. */
    public fun getWorldPosition(): Float3 = notFaked("getWorldPosition()")

    public fun getUserWorldPosition(): Float3 = mulMat4x4Float3(
        getUserWorldFromWorldMatrix(), getWorldPosition()
    ).xyz

    /** The normalized direction from the fragment to the eye. */
    public fun getWorldViewVector(): Float3 = notFaked("getWorldViewVector()")

    /** The normalized normal before normal mapping. */
    public fun getWorldGeometricNormalVector(): Float3 = notFaked("getWorldGeometricNormalVector()")

    public fun getNormalizedViewportCoord(): Float3 = notFaked("getNormalizedViewportCoord()")

}

/** The functions available in the fragment stage once the normal is known. */
public interface MaterialFragment : SurfaceFragment {

    /** The normalized normal after normal mapping, by default the same as before it. */
    public fun getWorldNormalVector(): Float3 = getWorldGeometricNormalVector()

    /** Reflection of the view vector about the normal. */
    public fun getWorldReflectedVector(): Float3 {
        val n = getWorldNormalVector()
        val v = getWorldViewVector()
        return 2f * dot(n, v) * n - v
    }

    /** The clamped dot product of the normal and the view vector, always greater than 0. */
    public fun getNdotV(): Float = max(dot(getWorldNormalVector(), getWorldViewVector()), 1e-4f)

}

private fun notFaked(function: String): Nothing = throw NotImplementedError(
    "The material calls $function, implement it in the object passed to the material on the CPU"
)
