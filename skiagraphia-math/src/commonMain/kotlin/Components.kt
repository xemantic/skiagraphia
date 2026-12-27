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

/** Compares components for `equals`: `0f` equals `-0f`, and `NaN` equals `NaN`. */
internal infix fun Float.sameAs(
    other: Float
): Boolean = this == other || (isNaN() && other.isNaN())

/** Hashes a component consistently with [sameAs]: adding `0f` turns `-0f` into `0f`. */
internal fun Float.normalizedHash(): Int = (this + 0f).hashCode()

internal inline fun Float2.map(
    f: (Float) -> Float
): Float2 = Float2(f(x), f(y))

internal inline fun Float2.zip(
    other: Float2,
    f: (Float, Float) -> Float
): Float2 = Float2(f(x, other.x), f(y, other.y))

internal inline fun Float3.map(
    f: (Float) -> Float
): Float3 = Float3(f(x), f(y), f(z))

internal inline fun Float3.zip(
    other: Float3,
    f: (Float, Float) -> Float
): Float3 = Float3(f(x, other.x), f(y, other.y), f(z, other.z))

internal inline fun Float4.map(
    f: (Float) -> Float
): Float4 = Float4(f(x), f(y), f(z), f(w))

internal inline fun Float4.zip(
    other: Float4,
    f: (Float, Float) -> Float
): Float4 = Float4(f(x, other.x), f(y, other.y), f(z, other.z), f(w, other.w))
