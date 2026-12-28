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

import com.xemantic.skiagraphia.math.*
import kotlin.math.max
import kotlin.math.min

// The functions of common_math.glsl which Filament marks as its public API,
// see https://google.github.io/filament/Materials.md.html#shaderpublicapis/math

public const val PI: Float = kotlin.math.PI.toFloat()

public const val HALF_PI: Float = (kotlin.math.PI / 2.0).toFloat()

/** Clamps [x] between 0 and 1. */
public fun saturate(x: Float): Float = clamp(x, 0f, 1f)

public fun saturate(x: Float2): Float2 = clamp(x, 0f, 1f)

public fun saturate(x: Float3): Float3 = clamp(x, 0f, 1f)

public fun saturate(x: Float4): Float4 = clamp(x, 0f, 1f)

/** Computes `x^2`. */
public fun sq(x: Float): Float = x * x

public fun sq(x: Float2): Float2 = x * x

public fun sq(x: Float3): Float3 = x * x

public fun sq(x: Float4): Float4 = x * x

/** Computes `x^4`. */
public fun pow4(x: Float): Float {
    val x2 = x * x
    return x2 * x2
}

/** Computes `x^5`. */
public fun pow5(x: Float): Float {
    val x2 = x * x
    return x2 * x2 * x
}

/** Returns the maximum component of [v]. */
public fun max3(v: Float3): Float = max(v.x, max(v.y, v.z))

/** Returns the minimum component of [v]. */
public fun min3(v: Float3): Float = min(v.x, min(v.y, v.z))

/** Computes `m * v`, with [v] being a point, so that the translation applies. */
public fun mulMat4x4Float3(m: Float4x4, v: Float3): Float4 = m * Float4(v, 1f)

/**
 * Computes `m * v` with the upper-left 3x3 part of [m].
 *
 * The Filament documentation states that it returns `float4`, but the Filament implementation
 * returns `float3`.
 */
public fun mulMat3x3Float3(m: Float4x4, v: Float3): Float3 = (m * Float4(v, 0f)).xyz
