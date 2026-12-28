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

package com.xemantic.skiagraphia.filament

/**
 * The options of the material block of a `.mat` file, see
 * [the documentation of Filament](https://google.github.io/filament/Materials.md.html#materialdefinitions/materialblock).
 *
 * Only the options which are specified end up in the generated material, because the defaults of
 * some of them depend on the others. The shading model is not among them, it results from the
 * interface which the class implements, and the parameters are its uniforms.
 *
 * @param name the name of the material, by default the one of the class.
 * @param requires the vertex attributes. The ones which the functions called by the material need,
 *   e.g. `uv0` in case of `getUV0()`, are added automatically.
 * @param highPrecision whether to declare variables and parameters as `highp`, to have the same
 *   precision which `Float` has on the CPU. Otherwise it is up to Filament, which defaults to a
 *   lower precision on mobile, faster but not enough for e.g. world positions.
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.BINARY)
public annotation class MaterialSettings(
    val name: String = "",
    val requires: Array<VertexAttribute> = [],
    val vertexDomain: VertexDomain = VertexDomain.OBJECT,
    val blending: Blending = Blending.OPAQUE,
    val postLightingBlending: PostLightingBlending = PostLightingBlending.TRANSPARENT,
    val transparency: Transparency = Transparency.DEFAULT,
    val maskThreshold: Float = 0.4f,
    val refractionMode: RefractionMode = RefractionMode.NONE,
    val refractionType: RefractionType = RefractionType.SOLID,
    val culling: Culling = Culling.BACK,
    val colorWrite: Boolean = true,
    val depthWrite: Boolean = true,
    val depthCulling: Boolean = true,
    val doubleSided: Boolean = false,
    val alphaToCoverage: Boolean = false,
    val reflections: Reflections = Reflections.DEFAULT,
    val shadowMultiplier: Boolean = false,
    val transparentShadow: Boolean = false,
    val clearCoatIorChange: Boolean = true,
    val multiBounceAmbientOcclusion: Boolean = false,
    val specularAmbientOcclusion: SpecularAmbientOcclusion = SpecularAmbientOcclusion.NONE,
    val specularAntiAliasing: Boolean = false,
    val specularAntiAliasingVariance: Float = 0.15f,
    val specularAntiAliasingThreshold: Float = 0.2f,
    val variantFilter: Array<Variant> = [],
    val flipUV: Boolean = true,
    val quality: Quality = Quality.DEFAULT,
    val highPrecision: Boolean = true
)

public enum class VertexAttribute {
    UV0, UV1, COLOR, POSITION, TANGENTS,
    CUSTOM0, CUSTOM1, CUSTOM2, CUSTOM3, CUSTOM4, CUSTOM5, CUSTOM6, CUSTOM7
}

public enum class VertexDomain { OBJECT, WORLD, VIEW, DEVICE }

public enum class Blending { OPAQUE, TRANSPARENT, FADE, ADD, MASKED, MULTIPLY, SCREEN }

public enum class PostLightingBlending { OPAQUE, TRANSPARENT, ADD, MULTIPLY, SCREEN }

public enum class Transparency { DEFAULT, TWO_PASSES_ONE_SIDE, TWO_PASSES_TWO_SIDES }

public enum class RefractionMode { NONE, CUBEMAP, SCREENSPACE }

public enum class RefractionType { SOLID, THIN }

public enum class Culling { NONE, FRONT, BACK, FRONT_AND_BACK }

public enum class Reflections { DEFAULT, SCREENSPACE }

public enum class SpecularAmbientOcclusion { NONE, SIMPLE, BENT_NORMALS }

public enum class Variant { SHADOW_RECEIVER, SKINNING, VSM, FOG, SSR, STEREO, MOTION_VECTORS }

public enum class Quality { LOW, NORMAL, HIGH, DEFAULT }
