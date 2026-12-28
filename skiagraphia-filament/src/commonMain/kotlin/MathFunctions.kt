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

public const val PI: Double = kotlin.math.PI

public const val HALF_PI: Double = kotlin.math.PI / 2.0

/** Clamps [x] between 0 and 1. */
public fun saturate(x: Float): Float = clamp(x, 0f, 1f)

public fun saturate(x: Double): Double = clamp(x, 0.0, 1.0)

public fun saturate(x: Vec2f): Vec2f = clamp(x, 0f, 1f)

public fun saturate(x: Vec2): Vec2 = clamp(x, 0.0, 1.0)

public fun saturate(x: Vec3f): Vec3f = clamp(x, 0f, 1f)

public fun saturate(x: Vec3): Vec3 = clamp(x, 0.0, 1.0)

public fun saturate(x: Vec4f): Vec4f = clamp(x, 0f, 1f)

public fun saturate(x: Vec4): Vec4 = clamp(x, 0.0, 1.0)

/** Computes `x^2`. */
public fun sq(x: Float): Float = x * x

public fun sq(x: Double): Double = x * x

public fun sq(x: Vec2f): Vec2f = x * x

public fun sq(x: Vec2): Vec2 = x * x

public fun sq(x: Vec3f): Vec3f = x * x

public fun sq(x: Vec3): Vec3 = x * x

public fun sq(x: Vec4f): Vec4f = x * x

public fun sq(x: Vec4): Vec4 = x * x

/** Computes `x^4`. */
public fun pow4(x: Float): Float {
    val x2 = x * x
    return x2 * x2
}

public fun pow4(x: Double): Double {
    val x2 = x * x
    return x2 * x2
}

/** Computes `x^5`. */
public fun pow5(x: Float): Float {
    val x2 = x * x
    return x2 * x2 * x
}

public fun pow5(x: Double): Double {
    val x2 = x * x
    return x2 * x2 * x
}

/** Returns the maximum component of [v]. */
public fun max3(v: Vec3f): Float = max(v.x, max(v.y, v.z))

public fun max3(v: Vec3): Double = max(v.x, max(v.y, v.z))

/** Returns the minimum component of [v]. */
public fun min3(v: Vec3f): Float = min(v.x, min(v.y, v.z))

public fun min3(v: Vec3): Double = min(v.x, min(v.y, v.z))

/** Computes `m * v`, with [v] being a point, so that the translation applies. */
public fun mulMat4x4Float3(m: Mat4f, v: Vec3f): Vec4f = m * Vec4f(v, 1f)

public fun mulMat4x4Float3(m: Mat4, v: Vec3): Vec4 = m * Vec4(v, 1.0)

/**
 * Computes `m * v` with the upper-left 3x3 part of [m].
 *
 * The Filament documentation states that it returns `float4`, but the Filament implementation
 * returns `float3`.
 */
public fun mulMat3x3Float3(m: Mat4f, v: Vec3f): Vec3f = (m * Vec4f(v, 0f)).xyz

public fun mulMat3x3Float3(m: Mat4, v: Vec3): Vec3 = (m * Vec4(v, 0.0)).xyz
