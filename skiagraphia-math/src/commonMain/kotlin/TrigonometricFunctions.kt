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

/** Converts degrees to radians. */
public fun radians(x: Float): Float = x * (kotlin.math.PI / 180.0).toFloat()

public fun radians(x: Float2): Float2 = x.map { radians(it) }

public fun radians(x: Float3): Float3 = x.map { radians(it) }

public fun radians(x: Float4): Float4 = x.map { radians(it) }

/** Converts radians to degrees. */
public fun degrees(x: Float): Float = x * (180.0 / kotlin.math.PI).toFloat()

public fun degrees(x: Float2): Float2 = x.map { degrees(it) }

public fun degrees(x: Float3): Float3 = x.map { degrees(it) }

public fun degrees(x: Float4): Float4 = x.map { degrees(it) }

/** Sine of the angle [x] in radians. */
public fun sin(x: Float2): Float2 = x.map { kotlin.math.sin(it) }

public fun sin(x: Float3): Float3 = x.map { kotlin.math.sin(it) }

public fun sin(x: Float4): Float4 = x.map { kotlin.math.sin(it) }

/** Cosine of the angle [x] in radians. */
public fun cos(x: Float2): Float2 = x.map { kotlin.math.cos(it) }

public fun cos(x: Float3): Float3 = x.map { kotlin.math.cos(it) }

public fun cos(x: Float4): Float4 = x.map { kotlin.math.cos(it) }

/** Tangent of the angle [x] in radians. */
public fun tan(x: Float2): Float2 = x.map { kotlin.math.tan(it) }

public fun tan(x: Float3): Float3 = x.map { kotlin.math.tan(it) }

public fun tan(x: Float4): Float4 = x.map { kotlin.math.tan(it) }

/** Arc sine, in radians. */
public fun asin(x: Float2): Float2 = x.map { kotlin.math.asin(it) }

public fun asin(x: Float3): Float3 = x.map { kotlin.math.asin(it) }

public fun asin(x: Float4): Float4 = x.map { kotlin.math.asin(it) }

/** Arc cosine, in radians. */
public fun acos(x: Float2): Float2 = x.map { kotlin.math.acos(it) }

public fun acos(x: Float3): Float3 = x.map { kotlin.math.acos(it) }

public fun acos(x: Float4): Float4 = x.map { kotlin.math.acos(it) }

/** Arc tangent, in radians. */
public fun atan(x: Float2): Float2 = x.map { kotlin.math.atan(it) }

public fun atan(x: Float3): Float3 = x.map { kotlin.math.atan(it) }

public fun atan(x: Float4): Float4 = x.map { kotlin.math.atan(it) }

/** Angle of the vector `(x, y)` in radians, called `atan2` outside of GLSL. */
public fun atan(y: Float, x: Float): Float = kotlin.math.atan2(y, x)

public fun atan(y: Float2, x: Float2): Float2 = y.zip(x) { l, r -> atan(l, r) }

public fun atan(y: Float3, x: Float3): Float3 = y.zip(x) { l, r -> atan(l, r) }

public fun atan(y: Float4, x: Float4): Float4 = y.zip(x) { l, r -> atan(l, r) }

/** Hyperbolic sine. */
public fun sinh(x: Float2): Float2 = x.map { kotlin.math.sinh(it) }

public fun sinh(x: Float3): Float3 = x.map { kotlin.math.sinh(it) }

public fun sinh(x: Float4): Float4 = x.map { kotlin.math.sinh(it) }

/** Hyperbolic cosine. */
public fun cosh(x: Float2): Float2 = x.map { kotlin.math.cosh(it) }

public fun cosh(x: Float3): Float3 = x.map { kotlin.math.cosh(it) }

public fun cosh(x: Float4): Float4 = x.map { kotlin.math.cosh(it) }

/** Hyperbolic tangent. */
public fun tanh(x: Float2): Float2 = x.map { kotlin.math.tanh(it) }

public fun tanh(x: Float3): Float3 = x.map { kotlin.math.tanh(it) }

public fun tanh(x: Float4): Float4 = x.map { kotlin.math.tanh(it) }

/** Inverse hyperbolic sine. */
public fun asinh(x: Float2): Float2 = x.map { kotlin.math.asinh(it) }

public fun asinh(x: Float3): Float3 = x.map { kotlin.math.asinh(it) }

public fun asinh(x: Float4): Float4 = x.map { kotlin.math.asinh(it) }

/** Inverse hyperbolic cosine. */
public fun acosh(x: Float2): Float2 = x.map { kotlin.math.acosh(it) }

public fun acosh(x: Float3): Float3 = x.map { kotlin.math.acosh(it) }

public fun acosh(x: Float4): Float4 = x.map { kotlin.math.acosh(it) }

/** Inverse hyperbolic tangent. */
public fun atanh(x: Float2): Float2 = x.map { kotlin.math.atanh(it) }

public fun atanh(x: Float3): Float3 = x.map { kotlin.math.atanh(it) }

public fun atanh(x: Float4): Float4 = x.map { kotlin.math.atanh(it) }
