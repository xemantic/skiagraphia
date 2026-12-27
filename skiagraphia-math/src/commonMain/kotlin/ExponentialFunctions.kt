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

import kotlin.math.pow as toPower

/** Raises [x] to the power of [y]. */
public fun pow(x: Float, y: Float): Float = x.toPower(y)

public fun pow(x: Float2, y: Float2): Float2 = x.zip(y) { l, r -> pow(l, r) }

public fun pow(x: Float3, y: Float3): Float3 = x.zip(y) { l, r -> pow(l, r) }

public fun pow(x: Float4, y: Float4): Float4 = x.zip(y) { l, r -> pow(l, r) }

/** Natural exponentiation. */
public fun exp(x: Float2): Float2 = x.map { kotlin.math.exp(it) }

public fun exp(x: Float3): Float3 = x.map { kotlin.math.exp(it) }

public fun exp(x: Float4): Float4 = x.map { kotlin.math.exp(it) }

/** Natural logarithm, called `ln` in Kotlin. */
public fun log(x: Float): Float = kotlin.math.ln(x)

public fun log(x: Float2): Float2 = x.map { log(it) }

public fun log(x: Float3): Float3 = x.map { log(it) }

public fun log(x: Float4): Float4 = x.map { log(it) }

/** Raises 2 to the power of [x]. */
public fun exp2(x: Float): Float = 2f.toPower(x)

public fun exp2(x: Float2): Float2 = x.map { exp2(it) }

public fun exp2(x: Float3): Float3 = x.map { exp2(it) }

public fun exp2(x: Float4): Float4 = x.map { exp2(it) }

/** Base 2 logarithm. */
public fun log2(x: Float2): Float2 = x.map { kotlin.math.log2(it) }

public fun log2(x: Float3): Float3 = x.map { kotlin.math.log2(it) }

public fun log2(x: Float4): Float4 = x.map { kotlin.math.log2(it) }

/** Square root. */
public fun sqrt(x: Float2): Float2 = x.map { kotlin.math.sqrt(it) }

public fun sqrt(x: Float3): Float3 = x.map { kotlin.math.sqrt(it) }

public fun sqrt(x: Float4): Float4 = x.map { kotlin.math.sqrt(it) }

/** `1 / sqrt(x)` */
public fun inversesqrt(x: Float): Float = 1f / kotlin.math.sqrt(x)

public fun inversesqrt(x: Float2): Float2 = x.map { inversesqrt(it) }

public fun inversesqrt(x: Float3): Float3 = x.map { inversesqrt(it) }

public fun inversesqrt(x: Float4): Float4 = x.map { inversesqrt(it) }
