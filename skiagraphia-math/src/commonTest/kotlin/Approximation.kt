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

import kotlin.math.abs as absolute

private const val TOLERANCE = 1e-5f

/**
 * Compares with a tolerance, because the results of transcendental functions differ between
 * platforms, and because `Float` is a 64-bit number on JS.
 */
internal infix fun Float.isCloseTo(other: Float): Boolean = absolute(this - other) <= TOLERANCE

internal infix fun Float2.isCloseTo(
    other: Float2
): Boolean = (x isCloseTo other.x) && (y isCloseTo other.y)

internal infix fun Float3.isCloseTo(
    other: Float3
): Boolean = (xy isCloseTo other.xy) && (z isCloseTo other.z)

internal infix fun Float4.isCloseTo(
    other: Float4
): Boolean = (xyz isCloseTo other.xyz) && (w isCloseTo other.w)

internal infix fun Float3x3.isCloseTo(
    other: Float3x3
): Boolean = (0..2).all { this[it] isCloseTo other[it] }

internal infix fun Float4x4.isCloseTo(
    other: Float4x4
): Boolean = (0..3).all { this[it] isCloseTo other[it] }
