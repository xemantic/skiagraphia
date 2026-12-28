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

import com.xemantic.skiagraphia.math.Float3
import com.xemantic.skiagraphia.math.Float4

// The defaults are the ones set by initMaterial() of Filament. There are two places where the
// documentation of Filament states something else than its source code: ambientOcclusion, and
// sheenColor of the cloth shading model.

/**
 * What a material computes for a fragment. There is one class per shading model, because each of
 * them has different inputs, and some of the inputs they share have different defaults.
 */
public sealed interface MaterialInputs {

    /** The diffuse albedo, or the specular color of a metal, linear RGB with pre-multiplied alpha. */
    public val baseColor: Float4

    /** Linear RGB in nits, alpha is the exposure weight. */
    public val emissive: Float4

    /** Blended with the result of lighting as specified by [MaterialSettings.postLightingBlending]. */
    public val postLightingColor: Float4

    /** How much of [postLightingColor] to apply, it needs that color to be specified. */
    public val postLightingMixFactor: Float

}

/** The inputs of the `lit` shading model. */
public class LitInputs(
    override val baseColor: Float4 = Float4(1f),
    public val roughness: Float = 1f,
    public val metallic: Float = 0f,
    public val reflectance: Float = 0.5f,
    public val ambientOcclusion: Float = 1f,
    override val emissive: Float4 = Float4(0f, 0f, 0f, 1f),
    public val sheenColor: Float3 = Float3(0f),
    public val sheenRoughness: Float = 0f,
    /** There is no clear coat unless any of the properties of the clear coat is specified. */
    public val clearCoat: Float = 1f,
    public val clearCoatRoughness: Float = 0f,
    public val anisotropy: Float = 0f,
    public val anisotropyDirection: Float3 = Float3(1f, 0f, 0f),
    public val iridescence: Float = 0f,
    public val iridescenceIor: Float = 1.3f,
    /** In nanometers. */
    public val iridescenceThickness: Float = 400f,
    public val retroreflection: Float = 0f,
    public val diffuseTransmission: Float = 0f,
    public val diffuseTransmissionColor: Float3 = Float3(1f),
    public val specularFactor: Float = 1f,
    public val specularColorFactor: Float3 = Float3(1f),
    /** Deduced from [reflectance] unless specified. */
    public val ior: Float = 1.5f,
    public val absorption: Float3 = Float3(0f),
    public val thickness: Float = 0.5f,
    /** Requires [MaterialSettings.refractionMode]. */
    public val transmission: Float = 1f,
    /** Requires [MaterialSettings.refractionMode] and [RefractionType.THIN]. */
    public val microThickness: Float = 0f,
    /** Requires [MaterialSettings.refractionMode] and [RefractionType.SOLID]. */
    public val dispersion: Float = 0f,
    override val postLightingColor: Float4 = Float4(0f),
    override val postLightingMixFactor: Float = 1f,
    public val shadowStrength: Float = 0f
) : MaterialInputs

/** The inputs of the `subsurface` shading model. */
public class SubsurfaceInputs(
    override val baseColor: Float4 = Float4(1f),
    public val roughness: Float = 1f,
    public val metallic: Float = 0f,
    public val reflectance: Float = 0.5f,
    public val ambientOcclusion: Float = 1f,
    override val emissive: Float4 = Float4(0f, 0f, 0f, 1f),
    public val thickness: Float = 0.5f,
    public val subsurfacePower: Float = 12.234f,
    /** White by default, while the one of [ClothInputs] is black. */
    public val subsurfaceColor: Float3 = Float3(1f),
    public val iridescence: Float = 0f,
    public val iridescenceIor: Float = 1.3f,
    /** In nanometers. */
    public val iridescenceThickness: Float = 400f,
    override val postLightingColor: Float4 = Float4(0f),
    override val postLightingMixFactor: Float = 1f,
    public val shadowStrength: Float = 0f
) : MaterialInputs

/** The inputs of the `cloth` shading model. */
public class ClothInputs(
    override val baseColor: Float4 = Float4(1f),
    public val roughness: Float = 1f,
    public val ambientOcclusion: Float = 1f,
    override val emissive: Float4 = Float4(0f, 0f, 0f, 1f),
    /**
     * White by default, while the one of [LitInputs] is black.
     *
     * The documentation of Filament states that it defaults to `sqrt(baseColor)`, but that is
     * calculated before the material runs, so from the default base color, which is white.
     */
    public val sheenColor: Float3 = Float3(1f),
    /** Black by default, while the one of [SubsurfaceInputs] is white. */
    public val subsurfaceColor: Float3 = Float3(0f),
    override val postLightingColor: Float4 = Float4(0f),
    override val postLightingMixFactor: Float = 1f,
    public val shadowStrength: Float = 0f
) : MaterialInputs

/** The inputs of the `specularGlossiness` shading model. */
public class SpecularGlossinessInputs(
    override val baseColor: Float4 = Float4(1f),
    public val specularColor: Float3 = Float3(0f),
    public val glossiness: Float = 0f,
    public val ambientOcclusion: Float = 1f,
    override val emissive: Float4 = Float4(0f, 0f, 0f, 1f),
    public val sheenColor: Float3 = Float3(0f),
    public val sheenRoughness: Float = 0f,
    /** There is no clear coat unless any of the properties of the clear coat is specified. */
    public val clearCoat: Float = 1f,
    public val clearCoatRoughness: Float = 0f,
    public val anisotropy: Float = 0f,
    public val anisotropyDirection: Float3 = Float3(1f, 0f, 0f),
    override val postLightingColor: Float4 = Float4(0f),
    override val postLightingMixFactor: Float = 1f,
    public val shadowStrength: Float = 0f
) : MaterialInputs

/** The inputs of the `unlit` shading model. */
public class UnlitInputs(
    override val baseColor: Float4 = Float4(1f),
    override val emissive: Float4 = Float4(0f, 0f, 0f, 1f),
    override val postLightingColor: Float4 = Float4(0f),
    override val postLightingMixFactor: Float = 1f,
    /** Has an effect only with [MaterialSettings.shadowMultiplier]. */
    public val shadowStrength: Float = 0f
) : MaterialInputs
