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
 * A vector of three floats, the counterpart of `float3` in Filament and `vec3` in GLSL.
 *
 * It is an immutable value class without identity, because shader vectors have value semantics: after `b = a`, changing `b` must
 * not alter `a`. Compound assignment, e.g. `v += u`, works on a `var`.
 *
 * Equality treats `0f` and `-0f` as equal, like shaders do, but `NaN` as equal to itself, which
 * the contract of [equals] requires.
 */
public value class Float3(
    public val x: Float,
    public val y: Float,
    public val z: Float
) {

    /** Creates a vector with all the components set to [v]. */
    public constructor(v: Float) : this(v, v, v)

    public constructor(xy: Float2, z: Float) : this(xy.x, xy.y, z)

    public constructor(x: Float, yz: Float2) : this(x, yz.x, yz.y)

    public val r: Float get() = x
    public val g: Float get() = y
    public val b: Float get() = z

    public val s: Float get() = x
    public val t: Float get() = y
    public val p: Float get() = z

    /** Returns the component at the [index], counted from 0. */
    public operator fun get(index: Int): Float = when (index) {
        0 -> x
        1 -> y
        2 -> z
        else -> throw IndexOutOfBoundsException("Float3 has no component $index")
    }

    public operator fun plus(v: Float3): Float3 = Float3(x + v.x, y + v.y, z + v.z)

    public operator fun minus(v: Float3): Float3 = Float3(x - v.x, y - v.y, z - v.z)

    public operator fun times(v: Float3): Float3 = Float3(x * v.x, y * v.y, z * v.z)

    public operator fun div(v: Float3): Float3 = Float3(x / v.x, y / v.y, z / v.z)

    public operator fun plus(s: Float): Float3 = Float3(x + s, y + s, z + s)

    public operator fun minus(s: Float): Float3 = Float3(x - s, y - s, z - s)

    public operator fun times(s: Float): Float3 = Float3(x * s, y * s, z * s)

    public operator fun div(s: Float): Float3 = Float3(x / s, y / s, z / s)

    /** Multiplies this row vector by the matrix [m]. */
    public operator fun times(m: Float3x3): Float3 = Float3(dot(this, m[0]), dot(this, m[1]), dot(this, m[2]))

    public operator fun unaryMinus(): Float3 = Float3(-x, -y, -z)

    override fun equals(other: Any?): Boolean = other is Float3
            && x sameAs other.x
            && y sameAs other.y
            && z sameAs other.z

    override fun hashCode(): Int = 31 * (31 * x.normalizedHash() + y.normalizedHash()) + z.normalizedHash()

}

public operator fun Float.plus(v: Float3): Float3 = Float3(this + v.x, this + v.y, this + v.z)

public operator fun Float.minus(v: Float3): Float3 = Float3(this - v.x, this - v.y, this - v.z)

public operator fun Float.times(v: Float3): Float3 = Float3(this * v.x, this * v.y, this * v.z)

public operator fun Float.div(v: Float3): Float3 = Float3(this / v.x, this / v.y, this / v.z)
