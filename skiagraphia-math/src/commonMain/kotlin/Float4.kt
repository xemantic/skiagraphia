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
 * A vector of four floats, the counterpart of `float4` in Filament and `vec4` in GLSL.
 *
 * It is an immutable value class without identity, because shader vectors have value semantics: after `b = a`, changing `b` must
 * not alter `a`. Compound assignment, e.g. `v += u`, works on a `var`.
 *
 * Equality treats `0f` and `-0f` as equal, like shaders do, but `NaN` as equal to itself, which
 * the contract of [equals] requires.
 */
public value class Float4(
    public val x: Float,
    public val y: Float,
    public val z: Float,
    public val w: Float
) {

    /** Creates a vector with all the components set to [v]. */
    public constructor(v: Float) : this(v, v, v, v)

    public constructor(xyz: Float3, w: Float) : this(xyz.x, xyz.y, xyz.z, w)

    public constructor(x: Float, yzw: Float3) : this(x, yzw.x, yzw.y, yzw.z)

    public constructor(xy: Float2, zw: Float2) : this(xy.x, xy.y, zw.x, zw.y)

    public constructor(xy: Float2, z: Float, w: Float) : this(xy.x, xy.y, z, w)

    public constructor(x: Float, yz: Float2, w: Float) : this(x, yz.x, yz.y, w)

    public constructor(x: Float, y: Float, zw: Float2) : this(x, y, zw.x, zw.y)

    public val r: Float get() = x
    public val g: Float get() = y
    public val b: Float get() = z
    public val a: Float get() = w

    public val s: Float get() = x
    public val t: Float get() = y
    public val p: Float get() = z
    public val q: Float get() = w

    /** Returns the component at the [index], counted from 0. */
    public operator fun get(index: Int): Float = when (index) {
        0 -> x
        1 -> y
        2 -> z
        3 -> w
        else -> throw IndexOutOfBoundsException("Float4 has no component $index")
    }

    public operator fun plus(v: Float4): Float4 = Float4(x + v.x, y + v.y, z + v.z, w + v.w)

    public operator fun minus(v: Float4): Float4 = Float4(x - v.x, y - v.y, z - v.z, w - v.w)

    public operator fun times(v: Float4): Float4 = Float4(x * v.x, y * v.y, z * v.z, w * v.w)

    public operator fun div(v: Float4): Float4 = Float4(x / v.x, y / v.y, z / v.z, w / v.w)

    public operator fun plus(s: Float): Float4 = Float4(x + s, y + s, z + s, w + s)

    public operator fun minus(s: Float): Float4 = Float4(x - s, y - s, z - s, w - s)

    public operator fun times(s: Float): Float4 = Float4(x * s, y * s, z * s, w * s)

    public operator fun div(s: Float): Float4 = Float4(x / s, y / s, z / s, w / s)

    /** Multiplies this row vector by the matrix [m]. */
    public operator fun times(m: Float4x4): Float4 = Float4(dot(this, m[0]), dot(this, m[1]), dot(this, m[2]), dot(this, m[3]))

    public operator fun unaryMinus(): Float4 = Float4(-x, -y, -z, -w)

    override fun equals(other: Any?): Boolean = other is Float4
            && x sameAs other.x
            && y sameAs other.y
            && z sameAs other.z
            && w sameAs other.w

    override fun hashCode(): Int = 31 * (31 * (31 * x.normalizedHash() + y.normalizedHash()) + z.normalizedHash()) + w.normalizedHash()

}

public operator fun Float.plus(v: Float4): Float4 = Float4(this + v.x, this + v.y, this + v.z, this + v.w)

public operator fun Float.minus(v: Float4): Float4 = Float4(this - v.x, this - v.y, this - v.z, this - v.w)

public operator fun Float.times(v: Float4): Float4 = Float4(this * v.x, this * v.y, this * v.z, this * v.w)

public operator fun Float.div(v: Float4): Float4 = Float4(this / v.x, this / v.y, this / v.z, this / v.w)
