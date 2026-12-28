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

package com.xemantic.skiagraphia.shader

import com.xemantic.skiagraphia.math.Float4

/** A shader which [glsl] can translate, either a [VertexShader] or a [FragmentShader]. */
public sealed interface GlslShader : Shader

/**
 * Computes the color of a fragment.
 *
 * ```
 * class Copper(
 *     @Uniform val baseColor: Float3
 * ) : FragmentShader<Copper.Varyings> {
 *
 *     class Varyings(val normal: Float3)
 *
 *     override fun main(input: Varyings): Float4 =
 *         Float4(baseColor * saturate(normalize(input.normal).y), 1f)
 *
 * }
 *
 * val source: String = glsl<Copper>()
 * ```
 *
 * @param V the class of values interpolated between vertices. Its constructor properties become
 *   the `in` variables, prefixed with `v_`. Use `Unit` if there are none.
 */
public interface FragmentShader<in V> : GlslShader {

    public fun main(input: V): Float4

}

/**
 * Computes the position of a vertex.
 *
 * @param A the class of vertex attributes. Its constructor properties become the `in` variables,
 *   prefixed with `a_`, with locations assigned in the order of declaration, starting from 0, a
 *   matrix taking as many of them as it has columns. Use `Unit` if there are none.
 * @param V the class of values interpolated between vertices, the same which the [FragmentShader]
 *   declares, this is what keeps both stages consistent.
 */
public interface VertexShader<in A, V> : GlslShader {

    public fun main(input: A): VertexOutput<V>

}

/**
 * The result of a [VertexShader].
 *
 * @param position the position in the clip space.
 * @param varyings the values to interpolate between vertices.
 * @param pointSize the size in pixels, needed only when points are drawn.
 */
public class VertexOutput<out V>(
    public val position: Float4,
    public val varyings: V,
    public val pointSize: Float = 1f
)

/**
 * Marks a `Float4` property of the varyings as the window coordinates of the fragment
 * (`gl_FragCoord`) instead of an interpolated value.
 *
 * The property needs a default value, because it is not up to a vertex shader to provide it:
 *
 * ```
 * class Varyings(
 *     val uv: Float2,
 *     @FragCoord val fragCoord: Float4 = Float4(0f)
 * )
 * ```
 */
@Target(AnnotationTarget.PROPERTY)
@Retention(AnnotationRetention.BINARY)
public annotation class FragCoord

/**
 * Marks a `Boolean` property of the varyings as telling whether the fragment belongs to a front
 * facing primitive (`gl_FrontFacing`). It needs a default value, see [FragCoord].
 */
@Target(AnnotationTarget.PROPERTY)
@Retention(AnnotationRetention.BINARY)
public annotation class FrontFacing

/** Marks an `Int` property of the vertex attributes as the index of the vertex (`gl_VertexID`). */
@Target(AnnotationTarget.PROPERTY)
@Retention(AnnotationRetention.BINARY)
public annotation class VertexId

/** Marks an `Int` property of the vertex attributes as the index of the instance (`gl_InstanceID`). */
@Target(AnnotationTarget.PROPERTY)
@Retention(AnnotationRetention.BINARY)
public annotation class InstanceId

/** The version of GLSL to generate. */
public enum class GlslVersion {

    /** GLSL ES 3.00, for OpenGL ES 3.0 and WebGL 2. */
    ES_300,

    /** GLSL 3.30, for the core profile of the desktop OpenGL. */
    CORE_330

}

/**
 * Returns the GLSL source of the shader [S].
 *
 * The compiler plugin replaces the call with a constant, therefore [S] has to be a concrete class
 * declared in the module calling this function, and the [version] a literal.
 *
 * @throws IllegalStateException if the compiler plugin was not applied.
 */
public fun <S : GlslShader> glsl(
    version: GlslVersion = GlslVersion.ES_300
): String = pluginNotApplied("glsl()")
