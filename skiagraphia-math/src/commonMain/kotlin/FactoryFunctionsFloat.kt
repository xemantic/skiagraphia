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

// The constructors under the names which float vectors and matrices have in shading languages, so
// that an expression reads like the shader generated from it: vec4f(baseColor.rgb * light, 1f)

public inline fun vec2f(x: Float, y: Float): Vec2f = Vec2f(x, y)

/** Creates a vector with all the components set to [v]. */
public inline fun vec2f(v: Float): Vec2f = Vec2f(v)

public inline fun vec3f(x: Float, y: Float, z: Float): Vec3f = Vec3f(x, y, z)

/** Creates a vector with all the components set to [v]. */
public inline fun vec3f(v: Float): Vec3f = Vec3f(v)

public inline fun vec3f(xy: Vec2f, z: Float): Vec3f = Vec3f(xy, z)

public inline fun vec3f(x: Float, yz: Vec2f): Vec3f = Vec3f(x, yz)

public inline fun vec4f(x: Float, y: Float, z: Float, w: Float): Vec4f = Vec4f(x, y, z, w)

/** Creates a vector with all the components set to [v]. */
public inline fun vec4f(v: Float): Vec4f = Vec4f(v)

public inline fun vec4f(xyz: Vec3f, w: Float): Vec4f = Vec4f(xyz, w)

public inline fun vec4f(x: Float, yzw: Vec3f): Vec4f = Vec4f(x, yzw)

public inline fun vec4f(xy: Vec2f, zw: Vec2f): Vec4f = Vec4f(xy, zw)

public inline fun vec4f(xy: Vec2f, z: Float, w: Float): Vec4f = Vec4f(xy, z, w)

public inline fun vec4f(x: Float, yz: Vec2f, w: Float): Vec4f = Vec4f(x, yz, w)

public inline fun vec4f(x: Float, y: Float, zw: Vec2f): Vec4f = Vec4f(x, y, zw)

/** Creates a matrix from its columns. */
public inline fun mat3f(c0: Vec3f, c1: Vec3f, c2: Vec3f): Mat3f = Mat3f(c0, c1, c2)

/** Creates a matrix from scalars listed column after column. */
public inline fun mat3f(
    m00: Float, m01: Float, m02: Float,
    m10: Float, m11: Float, m12: Float,
    m20: Float, m21: Float, m22: Float
): Mat3f = Mat3f(
    m00, m01, m02,
    m10, m11, m12,
    m20, m21, m22
)

/** Creates a diagonal matrix, `1f` gives the identity. */
public inline fun mat3f(v: Float): Mat3f = Mat3f(v)

/** Takes the upper-left 3x3 part of [m]. */
public inline fun mat3f(m: Mat4f): Mat3f = Mat3f(m)

/** Creates a matrix from its columns. */
public inline fun mat4f(c0: Vec4f, c1: Vec4f, c2: Vec4f, c3: Vec4f): Mat4f = Mat4f(c0, c1, c2, c3)

/** Creates a matrix from scalars listed column after column. */
public inline fun mat4f(
    m00: Float, m01: Float, m02: Float, m03: Float,
    m10: Float, m11: Float, m12: Float, m13: Float,
    m20: Float, m21: Float, m22: Float, m23: Float,
    m30: Float, m31: Float, m32: Float, m33: Float
): Mat4f = Mat4f(
    m00, m01, m02, m03,
    m10, m11, m12, m13,
    m20, m21, m22, m23,
    m30, m31, m32, m33
)

/** Creates a diagonal matrix, `1f` gives the identity. */
public inline fun mat4f(v: Float): Mat4f = Mat4f(v)

/** Extends [m] with the last row and column of the identity. */
public inline fun mat4f(m: Mat3f): Mat4f = Mat4f(m)
