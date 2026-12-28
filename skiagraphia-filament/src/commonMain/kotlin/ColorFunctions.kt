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

// The functions of common_graphics.fs which Filament marks as its public API. Unlike the ones in
// MathFunctions.kt, they are available only in the fragment stage of a material,
// see https://google.github.io/filament/Materials.md.html#shaderpublicapis/fragmentonly

/** Computes the luminance of a [linear] sRGB color, using the coefficients of Rec. 709. */
public fun luminance(linear: Float3): Float = dot(linear, Float3(0.2126f, 0.7152f, 0.0722f))

/** Converts a full range [luminance] and [cbcr] pair, e.g. of a camera image, to a sRGB color. */
public fun ycbcrToRgb(luminance: Float, cbcr: Float2): Float3 = (Float4x4(
    1f, 1f, 1f, 0f,
    0f, -0.3441f, 1.772f, 0f,
    1.402f, -0.7141f, 0f, 0f,
    -0.701f, 0.5291f, -0.886f, 1f
) * Float4(luminance, cbcr, 1f)).rgb

/**
 * Applies the inverse of the filmic tone mapping to a [linear] color, clamped between 0 and 1, and
 * returns a linear color, which may exceed 1.
 *
 * Use it for a color which should look on the screen as specified, e.g. of a user interface.
 */
public fun inverseTonemap(linear: Float3): Float3 = inverseFilmic(clamp(linear, 0f, 1f))

/** Does the same as [inverseTonemap], but the [color] is a non-linear sRGB one. */
public fun inverseTonemapSRGB(color: Float3): Float3 =
    inverseFilmic(pow(clamp(color, 0f, 1f), Float3(2.2f)))

private fun inverseFilmic(x: Float3): Float3 =
    (0.03f - 0.59f * x - sqrt(0.0009f + 1.3702f * x - 1.0127f * x * x)) / (-5.02f + 4.86f * x)
