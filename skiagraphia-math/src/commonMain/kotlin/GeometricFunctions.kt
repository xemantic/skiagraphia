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

import kotlin.math.sqrt

/** Dot product. */
public fun dot(x: Float2, y: Float2): Float = x.x * y.x + x.y * y.y

public fun dot(x: Float3, y: Float3): Float = x.x * y.x + x.y * y.y + x.z * y.z

public fun dot(x: Float4, y: Float4): Float = x.x * y.x + x.y * y.y + x.z * y.z + x.w * y.w

/** Right-handed cross product. */
public fun cross(x: Float3, y: Float3): Float3 = Float3(
    x.y * y.z - x.z * y.y,
    x.z * y.x - x.x * y.z,
    x.x * y.y - x.y * y.x
)

/** Euclidean length. */
public fun length(x: Float2): Float = sqrt(dot(x, x))

public fun length(x: Float3): Float = sqrt(dot(x, x))

public fun length(x: Float4): Float = sqrt(dot(x, x))

/** Distance between two points. */
public fun distance(p0: Float2, p1: Float2): Float = length(p0 - p1)

public fun distance(p0: Float3, p1: Float3): Float = length(p0 - p1)

public fun distance(p0: Float4, p1: Float4): Float = length(p0 - p1)

/** Scales [x] to the length of 1. The result for a zero vector is undefined, as in GLSL. */
public fun normalize(x: Float2): Float2 = x / length(x)

public fun normalize(x: Float3): Float3 = x / length(x)

public fun normalize(x: Float4): Float4 = x / length(x)

/** Returns [n] if it faces against the incident vector [i], as told by [nref], `-n` otherwise. */
public fun faceforward(n: Float2, i: Float2, nref: Float2): Float2 = if (dot(nref, i) < 0f) n else -n

public fun faceforward(n: Float3, i: Float3, nref: Float3): Float3 = if (dot(nref, i) < 0f) n else -n

public fun faceforward(n: Float4, i: Float4, nref: Float4): Float4 = if (dot(nref, i) < 0f) n else -n

/** Reflects the incident vector [i] about the normalized [n]. */
public fun reflect(i: Float2, n: Float2): Float2 = i - 2f * dot(n, i) * n

public fun reflect(i: Float3, n: Float3): Float3 = i - 2f * dot(n, i) * n

public fun reflect(i: Float4, n: Float4): Float4 = i - 2f * dot(n, i) * n

/**
 * Refracts the normalized incident vector [i] on the surface with the normalized [n].
 * The [eta] is the ratio of refraction indices. Total internal reflection gives a zero vector.
 */
public fun refract(i: Float2, n: Float2, eta: Float): Float2 {
    val nDotI = dot(n, i)
    val k = 1f - eta * eta * (1f - nDotI * nDotI)
    return if (k < 0f) Float2(0f) else eta * i - (eta * nDotI + sqrt(k)) * n
}

public fun refract(i: Float3, n: Float3, eta: Float): Float3 {
    val nDotI = dot(n, i)
    val k = 1f - eta * eta * (1f - nDotI * nDotI)
    return if (k < 0f) Float3(0f) else eta * i - (eta * nDotI + sqrt(k)) * n
}

public fun refract(i: Float4, n: Float4, eta: Float): Float4 {
    val nDotI = dot(n, i)
    val k = 1f - eta * eta * (1f - nDotI * nDotI)
    return if (k < 0f) Float4(0f) else eta * i - (eta * nDotI + sqrt(k)) * n
}
