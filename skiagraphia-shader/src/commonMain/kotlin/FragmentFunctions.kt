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

import com.xemantic.skiagraphia.math.Float2
import com.xemantic.skiagraphia.math.Float4

/**
 * A two-dimensional texture together with the way it is sampled.
 *
 * On the GPU it is a texture unit, while on the CPU it is whatever the implementation computes:
 *
 * ```
 * val gradient = Sampler2D { uv -> Float4(uv, 0f, 1f) }
 * ```
 */
public fun interface Sampler2D {

    /** Returns the color at the [uv] coordinates. */
    public fun sample(uv: Float2): Float4

    /** Returns the color at the [uv] coordinates of the mipmap level [lod]. */
    public fun sampleLod(uv: Float2, lod: Float): Float4 = sample(uv)

}

/** Returns the color of the [sampler] at the [uv] coordinates. */
public fun texture(sampler: Sampler2D, uv: Float2): Float4 = sampler.sample(uv)

/** Returns the color of the [sampler] at the [uv] coordinates of the mipmap level [lod]. */
public fun textureLod(sampler: Sampler2D, uv: Float2, lod: Float): Float4 = sampler.sampleLod(uv, lod)

/**
 * Abandons the fragment, so that nothing is written for it.
 *
 * @throws FragmentDiscardedException when running on the CPU.
 */
public fun discard(): Nothing = throw FragmentDiscardedException()

/** Thrown by [discard] on the CPU, there is no such thing on the GPU. */
public class FragmentDiscardedException : RuntimeException("The fragment was discarded")
