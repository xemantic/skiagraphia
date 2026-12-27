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

/**
 * A vector of two floats, the counterpart of `float2` in Filament and `vec2` in GLSL.
 *
 * It is an immutable value class without identity, because shader vectors have value semantics: after `b = a`, changing `b` must
 * not alter `a`. Compound assignment, e.g. `v += u`, works on a `var`.
 *
 * Equality treats `0f` and `-0f` as equal, like shaders do, but `NaN` as equal to itself, which
 * the contract of [equals] requires.
 */
public value class Float2(
    public val x: Float,
    public val y: Float
) {

    /** Creates a vector with all the components set to [v]. */
    public constructor(v: Float) : this(v, v)

    public val r: Float get() = x
    public val g: Float get() = y

    public val s: Float get() = x
    public val t: Float get() = y

    /** Returns the component at the [index], counted from 0. */
    public operator fun get(index: Int): Float = when (index) {
        0 -> x
        1 -> y
        else -> throw IndexOutOfBoundsException("Float2 has no component $index")
    }

    public operator fun plus(v: Float2): Float2 = Float2(x + v.x, y + v.y)

    public operator fun minus(v: Float2): Float2 = Float2(x - v.x, y - v.y)

    public operator fun times(v: Float2): Float2 = Float2(x * v.x, y * v.y)

    public operator fun div(v: Float2): Float2 = Float2(x / v.x, y / v.y)

    public operator fun plus(s: Float): Float2 = Float2(x + s, y + s)

    public operator fun minus(s: Float): Float2 = Float2(x - s, y - s)

    public operator fun times(s: Float): Float2 = Float2(x * s, y * s)

    public operator fun div(s: Float): Float2 = Float2(x / s, y / s)

    public operator fun unaryMinus(): Float2 = Float2(-x, -y)

    override fun equals(other: Any?): Boolean = other is Float2
            && x sameAs other.x
            && y sameAs other.y

    override fun hashCode(): Int = 31 * x.normalizedHash() + y.normalizedHash()

}

public operator fun Float.plus(v: Float2): Float2 = Float2(this + v.x, this + v.y)

public operator fun Float.minus(v: Float2): Float2 = Float2(this - v.x, this - v.y)

public operator fun Float.times(v: Float2): Float2 = Float2(this * v.x, this * v.y)

public operator fun Float.div(v: Float2): Float2 = Float2(this / v.x, this / v.y)
