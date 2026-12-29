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

import com.xemantic.skiagraphia.math.Vec3
import com.xemantic.skiagraphia.math.Vec4

// The defaults are the ones set by initMaterial() of Filament. There are two places where the
// documentation of Filament states something else than its source code: ambientOcclusion, and
// sheenColor of the cloth shading model.

/**
 * What a material computes for a fragment. There is one class per shading model, because each of
 * them has different inputs, and some of the inputs they share have different defaults.
 */
public sealed interface MaterialInputs {

    /** The diffuse albedo, or the specular color of a metal, linear RGB with pre-multiplied alpha. */
    public val baseColor: Vec4

    /** Linear RGB in nits, alpha is the exposure weight. */
    public val emissive: Vec4

    /** Blended with the result of lighting as specified by [MaterialSettings.postLightingBlending]. */
    public val postLightingColor: Vec4

    /** How much of [postLightingColor] to apply, it needs that color to be specified. */
    public val postLightingMixFactor: Double

}

/** The inputs of the `lit` shading model. */
public class LitInputs(
    override val baseColor: Vec4 = Vec4(1.0),
    public val roughness: Double = 1.0,
    public val metallic: Double = 0.0,
    public val reflectance: Double = 0.5,
    public val ambientOcclusion: Double = 1.0,
    override val emissive: Vec4 = Vec4(0.0, 0.0, 0.0, 1.0),
    public val sheenColor: Vec3 = Vec3(0.0),
    public val sheenRoughness: Double = 0.0,
    /** There is no clear coat unless any of the properties of the clear coat is specified. */
    public val clearCoat: Double = 1.0,
    public val clearCoatRoughness: Double = 0.0,
    public val anisotropy: Double = 0.0,
    public val anisotropyDirection: Vec3 = Vec3(1.0, 0.0, 0.0),
    public val iridescence: Double = 0.0,
    public val iridescenceIor: Double = 1.3,
    /** In nanometers. */
    public val iridescenceThickness: Double = 400.0,
    public val retroreflection: Double = 0.0,
    public val diffuseTransmission: Double = 0.0,
    public val diffuseTransmissionColor: Vec3 = Vec3(1.0),
    public val specularFactor: Double = 1.0,
    public val specularColorFactor: Vec3 = Vec3(1.0),
    /** Deduced from [reflectance] unless specified. */
    public val ior: Double = 1.5,
    public val absorption: Vec3 = Vec3(0.0),
    public val thickness: Double = 0.5,
    /** Requires [MaterialSettings.refractionMode]. */
    public val transmission: Double = 1.0,
    /** Requires [MaterialSettings.refractionMode] and [RefractionType.THIN]. */
    public val microThickness: Double = 0.0,
    /** Requires [MaterialSettings.refractionMode] and [RefractionType.SOLID]. */
    public val dispersion: Double = 0.0,
    override val postLightingColor: Vec4 = Vec4(0.0),
    override val postLightingMixFactor: Double = 1.0,
    public val shadowStrength: Double = 0.0
) : MaterialInputs

/** The inputs of the `subsurface` shading model. */
public class SubsurfaceInputs(
    override val baseColor: Vec4 = Vec4(1.0),
    public val roughness: Double = 1.0,
    public val metallic: Double = 0.0,
    public val reflectance: Double = 0.5,
    public val ambientOcclusion: Double = 1.0,
    override val emissive: Vec4 = Vec4(0.0, 0.0, 0.0, 1.0),
    public val thickness: Double = 0.5,
    public val subsurfacePower: Double = 12.234,
    /** White by default, while the one of [ClothInputs] is black. */
    public val subsurfaceColor: Vec3 = Vec3(1.0),
    public val iridescence: Double = 0.0,
    public val iridescenceIor: Double = 1.3,
    /** In nanometers. */
    public val iridescenceThickness: Double = 400.0,
    override val postLightingColor: Vec4 = Vec4(0.0),
    override val postLightingMixFactor: Double = 1.0,
    public val shadowStrength: Double = 0.0
) : MaterialInputs

/** The inputs of the `cloth` shading model. */
public class ClothInputs(
    override val baseColor: Vec4 = Vec4(1.0),
    public val roughness: Double = 1.0,
    public val ambientOcclusion: Double = 1.0,
    override val emissive: Vec4 = Vec4(0.0, 0.0, 0.0, 1.0),
    /**
     * White by default, while the one of [LitInputs] is black.
     *
     * The documentation of Filament states that it defaults to `sqrt(baseColor)`, but that is
     * calculated before the material runs, so from the default base color, which is white.
     */
    public val sheenColor: Vec3 = Vec3(1.0),
    /** Black by default, while the one of [SubsurfaceInputs] is white. */
    public val subsurfaceColor: Vec3 = Vec3(0.0),
    override val postLightingColor: Vec4 = Vec4(0.0),
    override val postLightingMixFactor: Double = 1.0,
    public val shadowStrength: Double = 0.0
) : MaterialInputs

/** The inputs of the `specularGlossiness` shading model. */
public class SpecularGlossinessInputs(
    override val baseColor: Vec4 = Vec4(1.0),
    public val specularColor: Vec3 = Vec3(0.0),
    public val glossiness: Double = 0.0,
    public val ambientOcclusion: Double = 1.0,
    override val emissive: Vec4 = Vec4(0.0, 0.0, 0.0, 1.0),
    public val sheenColor: Vec3 = Vec3(0.0),
    public val sheenRoughness: Double = 0.0,
    /** There is no clear coat unless any of the properties of the clear coat is specified. */
    public val clearCoat: Double = 1.0,
    public val clearCoatRoughness: Double = 0.0,
    public val anisotropy: Double = 0.0,
    public val anisotropyDirection: Vec3 = Vec3(1.0, 0.0, 0.0),
    override val postLightingColor: Vec4 = Vec4(0.0),
    override val postLightingMixFactor: Double = 1.0,
    public val shadowStrength: Double = 0.0
) : MaterialInputs

/** The inputs of the `unlit` shading model. */
public class UnlitInputs(
    override val baseColor: Vec4 = Vec4(1.0),
    override val emissive: Vec4 = Vec4(0.0, 0.0, 0.0, 1.0),
    override val postLightingColor: Vec4 = Vec4(0.0),
    override val postLightingMixFactor: Double = 1.0,
    /** Has an effect only with [MaterialSettings.shadowMultiplier]. */
    public val shadowStrength: Double = 0.0
) : MaterialInputs
