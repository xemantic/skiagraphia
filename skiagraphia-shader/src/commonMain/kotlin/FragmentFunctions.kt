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

package com.xemantic.skiagraphia.shader

import com.xemantic.skiagraphia.math.Vec2
import com.xemantic.skiagraphia.math.Vec2f
import com.xemantic.skiagraphia.math.Vec4
import com.xemantic.skiagraphia.math.Vec4f
import com.xemantic.skiagraphia.math.toVec2
import com.xemantic.skiagraphia.math.toVec4f

/**
 * A two-dimensional texture together with the way it is sampled.
 *
 * On the GPU it is a texture unit, while on the CPU it is whatever the implementation computes:
 *
 * ```
 * val gradient = Sampler2D { uv -> Vec4(uv, 0.0, 1.0) }
 * ```
 */
public fun interface Sampler2D {

    /** Returns the color at the [uv] coordinates. */
    public fun sample(uv: Vec2): Vec4

    /** Returns the color at the [uv] coordinates of the mipmap level [lod]. */
    public fun sampleLod(uv: Vec2, lod: Double): Vec4 = sample(uv)

}

/** Returns the color of the [sampler] at the [uv] coordinates. */
public fun texture(sampler: Sampler2D, uv: Vec2): Vec4 = sampler.sample(uv)

public fun texture(sampler: Sampler2D, uv: Vec2f): Vec4f = texture(sampler, uv.toVec2()).toVec4f()

/** Returns the color of the [sampler] at the [uv] coordinates of the mipmap level [lod]. */
public fun textureLod(sampler: Sampler2D, uv: Vec2, lod: Double): Vec4 = sampler.sampleLod(uv, lod)

public fun textureLod(sampler: Sampler2D, uv: Vec2f, lod: Float): Vec4f =
    textureLod(sampler, uv.toVec2(), lod.toDouble()).toVec4f()

/**
 * Abandons the fragment, so that nothing is written for it.
 *
 * @throws FragmentDiscardedException when running on the CPU.
 */
public fun discard(): Nothing = throw FragmentDiscardedException()

/** Thrown by [discard] on the CPU, there is no such thing on the GPU. */
public class FragmentDiscardedException : RuntimeException("The fragment was discarded")
