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

@file:Suppress("NOTHING_TO_INLINE") // see CLAUDE.md, it saves allocations

package com.xemantic.skiagraphia.math

// The constructors under the names which vectors and matrices have in shading languages, so
// that an expression reads like the shader generated from it: vec4(baseColor.rgb * light, 1.0)

public inline fun vec2(x: Double, y: Double): Vec2 = Vec2(x, y)

/** Creates a vector with all the components set to [v]. */
public inline fun vec2(v: Double): Vec2 = Vec2(v)

public inline fun vec3(x: Double, y: Double, z: Double): Vec3 = Vec3(x, y, z)

/** Creates a vector with all the components set to [v]. */
public inline fun vec3(v: Double): Vec3 = Vec3(v)

public inline fun vec3(xy: Vec2, z: Double): Vec3 = Vec3(xy, z)

public inline fun vec3(x: Double, yz: Vec2): Vec3 = Vec3(x, yz)

public inline fun vec4(x: Double, y: Double, z: Double, w: Double): Vec4 = Vec4(x, y, z, w)

/** Creates a vector with all the components set to [v]. */
public inline fun vec4(v: Double): Vec4 = Vec4(v)

public inline fun vec4(xyz: Vec3, w: Double): Vec4 = Vec4(xyz, w)

public inline fun vec4(x: Double, yzw: Vec3): Vec4 = Vec4(x, yzw)

public inline fun vec4(xy: Vec2, zw: Vec2): Vec4 = Vec4(xy, zw)

public inline fun vec4(xy: Vec2, z: Double, w: Double): Vec4 = Vec4(xy, z, w)

public inline fun vec4(x: Double, yz: Vec2, w: Double): Vec4 = Vec4(x, yz, w)

public inline fun vec4(x: Double, y: Double, zw: Vec2): Vec4 = Vec4(x, y, zw)

/** Creates a matrix from its columns. */
public inline fun mat3(c0: Vec3, c1: Vec3, c2: Vec3): Mat3 = Mat3(c0, c1, c2)

/** Creates a matrix from scalars listed column after column. */
public inline fun mat3(
    m00: Double, m01: Double, m02: Double,
    m10: Double, m11: Double, m12: Double,
    m20: Double, m21: Double, m22: Double
): Mat3 = Mat3(
    m00, m01, m02,
    m10, m11, m12,
    m20, m21, m22
)

/** Creates a diagonal matrix, `1.0` gives the identity. */
public inline fun mat3(v: Double): Mat3 = Mat3(v)

/** Takes the upper-left 3x3 part of [m]. */
public inline fun mat3(m: Mat4): Mat3 = Mat3(m)

/** Creates a matrix from its columns. */
public inline fun mat4(c0: Vec4, c1: Vec4, c2: Vec4, c3: Vec4): Mat4 = Mat4(c0, c1, c2, c3)

/** Creates a matrix from scalars listed column after column. */
public inline fun mat4(
    m00: Double, m01: Double, m02: Double, m03: Double,
    m10: Double, m11: Double, m12: Double, m13: Double,
    m20: Double, m21: Double, m22: Double, m23: Double,
    m30: Double, m31: Double, m32: Double, m33: Double
): Mat4 = Mat4(
    m00, m01, m02, m03,
    m10, m11, m12, m13,
    m20, m21, m22, m23,
    m30, m31, m32, m33
)

/** Creates a diagonal matrix, `1.0` gives the identity. */
public inline fun mat4(v: Double): Mat4 = Mat4(v)

/** Extends [m] with the last row and column of the identity. */
public inline fun mat4(m: Mat3): Mat4 = Mat4(m)
