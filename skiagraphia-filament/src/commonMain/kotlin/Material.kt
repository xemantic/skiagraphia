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
import com.xemantic.skiagraphia.shader.Shader

/**
 * A Filament material written in Kotlin.
 *
 * The constructor properties annotated with [com.xemantic.skiagraphia.shader.Uniform] are the
 * parameters of the material, so an instance is both a function which can be called on the CPU
 * and a set of parameter values. The rest of the material block of a `.mat` file is configured
 * with [MaterialSettings].
 *
 * Which shading model is used, and which inputs it has, depends on the interface to implement:
 * [LitMaterial], [SubsurfaceMaterial], [ClothMaterial], [SpecularGlossinessMaterial] or
 * [UnlitMaterial].
 *
 * ```
 * @MaterialSettings(culling = Culling.NONE)
 * class Gold(
 *     @Uniform val roughness: Float
 * ) : LitMaterial {
 *
 *     override fun MaterialFragment.material() = LitInputs(
 *         baseColor = Float4(1f, 0.71f, 0.29f, 1f),
 *         metallic = 1f,
 *         roughness = mix(roughness, 1f, getUV0().y)
 *     )
 *
 * }
 *
 * val source: String = filamentMaterial<Gold>()
 * ```
 */
public sealed interface Material<out I : MaterialInputs> : Shader {

    /**
     * Computes the inputs of the shading model for a fragment.
     *
     * An input which is not passed to the constructor of [I] is left alone, so that Filament does
     * not enable the feature related to it.
     */
    public fun MaterialFragment.material(): I

    /**
     * Alters a vertex, override it to have the vertex block in the generated material. The result
     * has to be either the [inputs] or their [copy][MaterialVertexInputs.copy].
     */
    public fun MaterialVertex.materialVertex(
        inputs: MaterialVertexInputs
    ): MaterialVertexInputs = inputs

}

/** A material which responds to light, or in other words any but [UnlitMaterial]. */
public sealed interface SurfaceMaterial<out I : MaterialInputs> : Material<I> {

    /**
     * Returns the normal in the tangent space, override it to use normal mapping.
     *
     * It is separate from [material], because Filament has to know the normal before anything
     * which depends on it, like [MaterialFragment.getNdotV], can be called. That is why
     * these functions are missing in [SurfaceFragment].
     */
    public fun SurfaceFragment.normal(): Float3 = Float3(0f, 0f, 1f)

    /** Returns the average unoccluded direction in the tangent space. */
    public fun SurfaceFragment.bentNormal(): Float3 = Float3(0f, 0f, 1f)

}

/** A material which may have a clear coat layer. */
public sealed interface CoatedMaterial<out I : MaterialInputs> : SurfaceMaterial<I> {

    /**
     * Returns the normal of the clear coat layer in the tangent space. When it is overridden, the
     * inputs have to include `clearCoat` or `clearCoatRoughness`.
     */
    public fun SurfaceFragment.clearCoatNormal(): Float3 = Float3(0f, 0f, 1f)

}

/** A material using the `lit` shading model, the standard one. */
public interface LitMaterial : CoatedMaterial<LitInputs>

/** A material using the `subsurface` shading model. */
public interface SubsurfaceMaterial : SurfaceMaterial<SubsurfaceInputs>

/** A material using the `cloth` shading model. */
public interface ClothMaterial : SurfaceMaterial<ClothInputs>

/** A material using the `specularGlossiness` shading model, meant for legacy assets. */
public interface SpecularGlossinessMaterial : CoatedMaterial<SpecularGlossinessInputs>

/** A material using the `unlit` shading model. */
public interface UnlitMaterial : Material<UnlitInputs>

/**
 * Returns the material [M] in the `.mat` format, which is the input of `matc`.
 *
 * The compiler plugin replaces the call with a constant, therefore [M] has to be a concrete class
 * declared in the module calling this function.
 *
 * @throws IllegalStateException if the compiler plugin was not applied.
 */
public fun <M : Material<*>> filamentMaterial(): String = throw IllegalStateException(
    "filamentMaterial() is implemented by the skiagraphia compiler plugin, which was not applied" +
            " to the module calling it, add the Gradle plugin id(\"com.xemantic.skiagraphia\") there"
)
