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
 * A 4x4 float matrix, the counterpart of `float4x4` in Filament and `mat4` in GLSL.
 *
 * It is column-major: `m[i]` is a column, and `m[i][j]` is the component in the column `i` and
 * the row `j`.
 */
public value class Float4x4(
    private val c0: Float4,
    private val c1: Float4,
    private val c2: Float4,
    private val c3: Float4
) {

    /** Creates a matrix from scalars listed column after column. */
    public constructor(
        m00: Float, m01: Float, m02: Float, m03: Float,
        m10: Float, m11: Float, m12: Float, m13: Float,
        m20: Float, m21: Float, m22: Float, m23: Float,
        m30: Float, m31: Float, m32: Float, m33: Float
    ) : this(
        Float4(m00, m01, m02, m03),
        Float4(m10, m11, m12, m13),
        Float4(m20, m21, m22, m23),
        Float4(m30, m31, m32, m33)
    )

    /** Creates a diagonal matrix, `1f` gives the identity. */
    public constructor(v: Float) : this(
        Float4(v, 0f, 0f, 0f),
        Float4(0f, v, 0f, 0f),
        Float4(0f, 0f, v, 0f),
        Float4(0f, 0f, 0f, v)
    )

    /** Extends [m] with the last row and column of the identity matrix. */
    public constructor(m: Float3x3) : this(
        Float4(m[0], 0f),
        Float4(m[1], 0f),
        Float4(m[2], 0f),
        Float4(0f, 0f, 0f, 1f)
    )

    /** Returns the column at the [index], counted from 0. */
    public operator fun get(index: Int): Float4 = when (index) {
        0 -> c0
        1 -> c1
        2 -> c2
        3 -> c3
        else -> throw IndexOutOfBoundsException("Float4x4 has no column $index")
    }

    public operator fun plus(m: Float4x4): Float4x4 = Float4x4(c0 + m.c0, c1 + m.c1, c2 + m.c2, c3 + m.c3)

    public operator fun minus(m: Float4x4): Float4x4 = Float4x4(c0 - m.c0, c1 - m.c1, c2 - m.c2, c3 - m.c3)

    public operator fun times(s: Float): Float4x4 = Float4x4(c0 * s, c1 * s, c2 * s, c3 * s)

    public operator fun div(s: Float): Float4x4 = Float4x4(c0 / s, c1 / s, c2 / s, c3 / s)

    /** Multiplies this matrix by the column vector [v]. */
    public operator fun times(v: Float4): Float4 = c0 * v.x + c1 * v.y + c2 * v.z + c3 * v.w

    /** Linear algebraic product, for a component-wise one see [matrixCompMult]. */
    public operator fun times(m: Float4x4): Float4x4 = Float4x4(this * m.c0, this * m.c1, this * m.c2, this * m.c3)

    public operator fun unaryMinus(): Float4x4 = Float4x4(-c0, -c1, -c2, -c3)

    override fun equals(other: Any?): Boolean = other is Float4x4
            && c0 == other.c0
            && c1 == other.c1
            && c2 == other.c2
            && c3 == other.c3

    override fun hashCode(): Int = 31 * (31 * (31 * c0.hashCode() + c1.hashCode()) + c2.hashCode()) + c3.hashCode()

    override fun toString(): String = "Float4x4($c0, $c1, $c2, $c3)"

}

public operator fun Float.times(m: Float4x4): Float4x4 = m * this
