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

// The constructors under the names which float vectors and matrices have in shading languages, so
// that an expression reads like the shader generated from it: float4(baseColor.rgb * light, 1f)

public fun float2(x: Float, y: Float): Float2 = Float2(x, y)

/** Creates a vector with all the components set to [v]. */
public fun float2(v: Float): Float2 = Float2(v)

public fun float3(x: Float, y: Float, z: Float): Float3 = Float3(x, y, z)

/** Creates a vector with all the components set to [v]. */
public fun float3(v: Float): Float3 = Float3(v)

public fun float3(xy: Float2, z: Float): Float3 = Float3(xy, z)

public fun float3(x: Float, yz: Float2): Float3 = Float3(x, yz)

public fun float4(x: Float, y: Float, z: Float, w: Float): Float4 = Float4(x, y, z, w)

/** Creates a vector with all the components set to [v]. */
public fun float4(v: Float): Float4 = Float4(v)

public fun float4(xyz: Float3, w: Float): Float4 = Float4(xyz, w)

public fun float4(x: Float, yzw: Float3): Float4 = Float4(x, yzw)

public fun float4(xy: Float2, zw: Float2): Float4 = Float4(xy, zw)

public fun float4(xy: Float2, z: Float, w: Float): Float4 = Float4(xy, z, w)

public fun float4(x: Float, yz: Float2, w: Float): Float4 = Float4(x, yz, w)

public fun float4(x: Float, y: Float, zw: Float2): Float4 = Float4(x, y, zw)

/** Creates a matrix from its columns. */
public fun float3x3(c0: Float3, c1: Float3, c2: Float3): Float3x3 = Float3x3(c0, c1, c2)

/** Creates a matrix from scalars listed column after column. */
public fun float3x3(
    m00: Float, m01: Float, m02: Float,
    m10: Float, m11: Float, m12: Float,
    m20: Float, m21: Float, m22: Float
): Float3x3 = Float3x3(
    m00, m01, m02,
    m10, m11, m12,
    m20, m21, m22
)

/** Creates a diagonal matrix, `1f` gives the identity. */
public fun float3x3(v: Float): Float3x3 = Float3x3(v)

/** Takes the upper-left 3x3 part of [m]. */
public fun float3x3(m: Float4x4): Float3x3 = Float3x3(m)

/** Creates a matrix from its columns. */
public fun float4x4(c0: Float4, c1: Float4, c2: Float4, c3: Float4): Float4x4 = Float4x4(c0, c1, c2, c3)

/** Creates a matrix from scalars listed column after column. */
public fun float4x4(
    m00: Float, m01: Float, m02: Float, m03: Float,
    m10: Float, m11: Float, m12: Float, m13: Float,
    m20: Float, m21: Float, m22: Float, m23: Float,
    m30: Float, m31: Float, m32: Float, m33: Float
): Float4x4 = Float4x4(
    m00, m01, m02, m03,
    m10, m11, m12, m13,
    m20, m21, m22, m23,
    m30, m31, m32, m33
)

/** Creates a diagonal matrix, `1f` gives the identity. */
public fun float4x4(v: Float): Float4x4 = Float4x4(v)

/** Extends [m] with the last row and column of the identity. */
public fun float4x4(m: Float3x3): Float4x4 = Float4x4(m)
