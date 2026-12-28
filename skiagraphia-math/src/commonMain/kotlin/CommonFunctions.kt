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

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** Absolute value. */
public fun abs(x: Float2): Float2 = x.map { kotlin.math.abs(it) }

public fun abs(x: Float3): Float3 = x.map { kotlin.math.abs(it) }

public fun abs(x: Float4): Float4 = x.map { kotlin.math.abs(it) }

/** Returns -1, 0 or 1, depending on the sign of [x]. */
public fun sign(x: Float2): Float2 = x.map { kotlin.math.sign(it) }

public fun sign(x: Float3): Float3 = x.map { kotlin.math.sign(it) }

public fun sign(x: Float4): Float4 = x.map { kotlin.math.sign(it) }

/** Rounds towards negative infinity. */
public fun floor(x: Float2): Float2 = x.map { kotlin.math.floor(it) }

public fun floor(x: Float3): Float3 = x.map { kotlin.math.floor(it) }

public fun floor(x: Float4): Float4 = x.map { kotlin.math.floor(it) }

/** Rounds towards positive infinity. */
public fun ceil(x: Float2): Float2 = x.map { kotlin.math.ceil(it) }

public fun ceil(x: Float3): Float3 = x.map { kotlin.math.ceil(it) }

public fun ceil(x: Float4): Float4 = x.map { kotlin.math.ceil(it) }

/** Rounds towards zero. */
public fun trunc(x: Float): Float = kotlin.math.truncate(x)

public fun trunc(x: Float2): Float2 = x.map { trunc(it) }

public fun trunc(x: Float3): Float3 = x.map { trunc(it) }

public fun trunc(x: Float4): Float4 = x.map { trunc(it) }

/** Rounds to the nearest integer. A half goes to the even one here, while in GLSL it is up to the GPU. */
public fun round(x: Float2): Float2 = x.map { kotlin.math.round(it) }

public fun round(x: Float3): Float3 = x.map { kotlin.math.round(it) }

public fun round(x: Float4): Float4 = x.map { kotlin.math.round(it) }

/** Fractional part, `x - floor(x)`, never negative. */
public fun fract(x: Float): Float = x - floor(x)

public fun fract(x: Float2): Float2 = x.map { fract(it) }

public fun fract(x: Float3): Float3 = x.map { fract(it) }

public fun fract(x: Float4): Float4 = x.map { fract(it) }

/** `x - y * floor(x / y)`, takes the sign of [y], unlike the `%` operator of Kotlin. */
public fun mod(x: Float, y: Float): Float = x - y * floor(x / y)

public fun mod(x: Float2, y: Float2): Float2 = x.zip(y) { l, r -> mod(l, r) }

public fun mod(x: Float2, y: Float): Float2 = x.map { mod(it, y) }

public fun mod(x: Float3, y: Float3): Float3 = x.zip(y) { l, r -> mod(l, r) }

public fun mod(x: Float3, y: Float): Float3 = x.map { mod(it, y) }

public fun mod(x: Float4, y: Float4): Float4 = x.zip(y) { l, r -> mod(l, r) }

public fun mod(x: Float4, y: Float): Float4 = x.map { mod(it, y) }

/** Returns the lesser value. */
public fun min(x: Float2, y: Float2): Float2 = x.zip(y) { l, r -> kotlin.math.min(l, r) }

public fun min(x: Float2, y: Float): Float2 = x.map { kotlin.math.min(it, y) }

public fun min(x: Float3, y: Float3): Float3 = x.zip(y) { l, r -> kotlin.math.min(l, r) }

public fun min(x: Float3, y: Float): Float3 = x.map { kotlin.math.min(it, y) }

public fun min(x: Float4, y: Float4): Float4 = x.zip(y) { l, r -> kotlin.math.min(l, r) }

public fun min(x: Float4, y: Float): Float4 = x.map { kotlin.math.min(it, y) }

/** Returns the greater value. */
public fun max(x: Float2, y: Float2): Float2 = x.zip(y) { l, r -> kotlin.math.max(l, r) }

public fun max(x: Float2, y: Float): Float2 = x.map { kotlin.math.max(it, y) }

public fun max(x: Float3, y: Float3): Float3 = x.zip(y) { l, r -> kotlin.math.max(l, r) }

public fun max(x: Float3, y: Float): Float3 = x.map { kotlin.math.max(it, y) }

public fun max(x: Float4, y: Float4): Float4 = x.zip(y) { l, r -> kotlin.math.max(l, r) }

public fun max(x: Float4, y: Float): Float4 = x.map { kotlin.math.max(it, y) }

/** Constrains [x] to the range from [minVal] to [maxVal]. */
public fun clamp(x: Float, minVal: Float, maxVal: Float): Float = min(max(x, minVal), maxVal)

public fun clamp(x: Float2, minVal: Float2, maxVal: Float2): Float2 = Float2(
    clamp(x.x, minVal.x, maxVal.x),
    clamp(x.y, minVal.y, maxVal.y)
)

public fun clamp(x: Float2, minVal: Float, maxVal: Float): Float2 = x.map { clamp(it, minVal, maxVal) }

public fun clamp(x: Float3, minVal: Float3, maxVal: Float3): Float3 = Float3(
    clamp(x.x, minVal.x, maxVal.x),
    clamp(x.y, minVal.y, maxVal.y),
    clamp(x.z, minVal.z, maxVal.z)
)

public fun clamp(x: Float3, minVal: Float, maxVal: Float): Float3 = x.map { clamp(it, minVal, maxVal) }

public fun clamp(x: Float4, minVal: Float4, maxVal: Float4): Float4 = Float4(
    clamp(x.x, minVal.x, maxVal.x),
    clamp(x.y, minVal.y, maxVal.y),
    clamp(x.z, minVal.z, maxVal.z),
    clamp(x.w, minVal.w, maxVal.w)
)

public fun clamp(x: Float4, minVal: Float, maxVal: Float): Float4 = x.map { clamp(it, minVal, maxVal) }

/** Interpolates linearly from [x] to [y], as [a] goes from 0 to 1. */
public fun mix(x: Float, y: Float, a: Float): Float = x * (1f - a) + y * a

public fun mix(x: Float2, y: Float2, a: Float2): Float2 = Float2(
    mix(x.x, y.x, a.x),
    mix(x.y, y.y, a.y)
)

public fun mix(x: Float2, y: Float2, a: Float): Float2 = x.zip(y) { l, r -> mix(l, r, a) }

public fun mix(x: Float3, y: Float3, a: Float3): Float3 = Float3(
    mix(x.x, y.x, a.x),
    mix(x.y, y.y, a.y),
    mix(x.z, y.z, a.z)
)

public fun mix(x: Float3, y: Float3, a: Float): Float3 = x.zip(y) { l, r -> mix(l, r, a) }

public fun mix(x: Float4, y: Float4, a: Float4): Float4 = Float4(
    mix(x.x, y.x, a.x),
    mix(x.y, y.y, a.y),
    mix(x.z, y.z, a.z),
    mix(x.w, y.w, a.w)
)

public fun mix(x: Float4, y: Float4, a: Float): Float4 = x.zip(y) { l, r -> mix(l, r, a) }

/** Returns 0 if [x] is less than [edge], 1 otherwise. */
public fun step(edge: Float, x: Float): Float = if (x < edge) 0f else 1f

public fun step(edge: Float2, x: Float2): Float2 = edge.zip(x) { l, r -> step(l, r) }

public fun step(edge: Float, x: Float2): Float2 = x.map { step(edge, it) }

public fun step(edge: Float3, x: Float3): Float3 = edge.zip(x) { l, r -> step(l, r) }

public fun step(edge: Float, x: Float3): Float3 = x.map { step(edge, it) }

public fun step(edge: Float4, x: Float4): Float4 = edge.zip(x) { l, r -> step(l, r) }

public fun step(edge: Float, x: Float4): Float4 = x.map { step(edge, it) }

/** Hermite interpolation from 0 to 1, as [x] goes from [edge0] to [edge1]. */
public fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
    val t = clamp((x - edge0) / (edge1 - edge0), 0f, 1f)
    return t * t * (3f - 2f * t)
}

public fun smoothstep(edge0: Float2, edge1: Float2, x: Float2): Float2 = Float2(
    smoothstep(edge0.x, edge1.x, x.x),
    smoothstep(edge0.y, edge1.y, x.y)
)

public fun smoothstep(edge0: Float, edge1: Float, x: Float2): Float2 = x.map { smoothstep(edge0, edge1, it) }

public fun smoothstep(edge0: Float3, edge1: Float3, x: Float3): Float3 = Float3(
    smoothstep(edge0.x, edge1.x, x.x),
    smoothstep(edge0.y, edge1.y, x.y),
    smoothstep(edge0.z, edge1.z, x.z)
)

public fun smoothstep(edge0: Float, edge1: Float, x: Float3): Float3 = x.map { smoothstep(edge0, edge1, it) }

public fun smoothstep(edge0: Float4, edge1: Float4, x: Float4): Float4 = Float4(
    smoothstep(edge0.x, edge1.x, x.x),
    smoothstep(edge0.y, edge1.y, x.y),
    smoothstep(edge0.z, edge1.z, x.z),
    smoothstep(edge0.w, edge1.w, x.w)
)

public fun smoothstep(edge0: Float, edge1: Float, x: Float4): Float4 = x.map { smoothstep(edge0, edge1, it) }
