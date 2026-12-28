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

package com.xemantic.skiagraphia.compiler

import com.xemantic.kotlin.test.assert
import com.xemantic.kotlin.test.sameAs
import kotlin.test.Test

class FilamentMaterialTest {

    @Test
    fun `should translate a lit material`() {
        // when
        val mat = translate(
            """
            @MaterialSettings(
                blending = Blending.MASKED,
                maskThreshold = 0.5f,
                culling = Culling.FRONT_AND_BACK,
                variantFilter = [Variant.VSM, Variant.MOTION_VECTORS]
            )
            class CarPaint(
                @Uniform val baseColor: Float3,
                @Uniform val flakes: Sampler2D,
                @Uniform val layers: Int,
                @Uniform val isDirty: Boolean
            ) : LitMaterial {

                override fun SurfaceFragment.normal() = texture(flakes, getUV0()).xyz * 2f - 1f

                override fun MaterialFragment.material(): LitInputs {
                    if (isDirty) return LitInputs(baseColor = Float4(baseColor, 1f), roughness = 1f)
                    return LitInputs(
                        baseColor = Float4(tint(baseColor), getColor().a),
                        metallic = saturate(getNdotV()),
                        clearCoat = 1f
                    )
                }

                private fun tint(color: Float3) = color / layers.toFloat()

            }
            """.trimIndent()
        )

        // then
        mat sameAs """
            material {
                name : "CarPaint",
                shadingModel : lit,
                parameters : [
                    { type : float3, name : "baseColor", precision : high },
                    { type : sampler2d, name : "flakes", precision : high },
                    { type : int, name : "layers", precision : high },
                    { type : bool, name : "isDirty" }
                ],
                requires : [ color, uv0 ],
                blending : masked,
                maskThreshold : 0.5,
                culling : frontAndBack,
                variantFilter : [ vsm, motionVectors ]
            }

            fragment {
                highp vec3 carPaint_normal() {
                    return texture(materialParams_flakes, getUV0()).xyz * 2.0 - 1.0;
                }

                highp vec3 carPaint_tint(highp vec3 color) {
                    return color / float(materialParams.layers);
                }

                void material(inout MaterialInputs material) {
                    material.normal = carPaint_normal();
                    prepareMaterial(material);
                    if (materialParams.isDirty) {
                        material.baseColor = vec4(materialParams.baseColor, 1.0);
                        material.roughness = 1.0;
                        return;
                    }
                    material.baseColor = vec4(carPaint_tint(materialParams.baseColor), getColor().a);
                    material.metallic = saturate(getNdotV());
                    material.clearCoat = 1.0;
                }
            }

        """.trimIndent()
    }

    @Test
    fun `should translate the vertex function`() {
        // when
        val mat = translate(
            """
            @MaterialSettings(name = "Sea water", highPrecision = false)
            class Waves(@Uniform val height: Float) : UnlitMaterial {

                override fun MaterialFragment.material() = UnlitInputs(baseColor = Float4(getUV1(), 0f, 1f))

                override fun MaterialVertex.materialVertex(inputs: MaterialVertexInputs): MaterialVertexInputs {
                    if (height == 0f) return inputs
                    return inputs.copy(
                        uv1 = inputs.uv1.yx,
                        worldPosition = inputs.worldPosition + Float4(0f, sin(getUserTime().x + inputs.uv1.x) * height, 0f, 0f)
                    )
                }

            }
            """.trimIndent()
        )

        // then
        mat sameAs """
            material {
                name : "Sea water",
                shadingModel : unlit,
                parameters : [
                    { type : float, name : "height" }
                ],
                requires : [ uv1 ]
            }

            vertex {
                void materialVertex(inout MaterialVertexInputs material) {
                    if (materialParams.height == 0.0) {
                        return;
                    }
                    vec2 uv1 = material.uv1.yx;
                    vec4 worldPosition = material.worldPosition + vec4(0.0, sin(getUserTime().x + material.uv1.x) * materialParams.height, 0.0, 0.0);
                    material.uv1 = uv1;
                    material.worldPosition = worldPosition;
                }
            }

            fragment {
                void material(inout MaterialInputs material) {
                    prepareMaterial(material);
                    material.baseColor = vec4(getUV1(), 0.0, 1.0);
                }
            }

        """.trimIndent()
    }

    /** The point is to have it validated by matc. */
    @Test
    fun `should assign every input of every shading model`() {
        // given
        val common = "baseColor = Float4(1f), emissive = Float4(0f), postLightingColor = Float4(1f), postLightingMixFactor = 0.5f"
        val surface = "$common, ambientOcclusion = 0.9f"

        // when
        val compilation = compile(
            """
            class Lit : LitMaterial {
                override fun SurfaceFragment.normal() = Float3(0f, 0f, 1f)
                override fun SurfaceFragment.bentNormal() = Float3(0f, 0f, 1f)
                override fun SurfaceFragment.clearCoatNormal() = Float3(0f, 0f, 1f)
                override fun MaterialFragment.material() = LitInputs(
                    $surface, metallic = 1f, roughness = 0.5f, reflectance = 0.5f,
                    sheenColor = Float3(1f), sheenRoughness = 0.5f,
                    clearCoat = 1f, clearCoatRoughness = 0.1f,
                    anisotropy = 0.5f, anisotropyDirection = Float3(1f, 0f, 0f)
                )
            }
            class Exotic : LitMaterial {
                override fun MaterialFragment.material() = LitInputs(
                    iridescence = 1f, iridescenceIor = 1.4f, iridescenceThickness = 300f, retroreflection = 0.5f,
                    diffuseTransmission = 0.5f, diffuseTransmissionColor = Float3(1f),
                    specularFactor = 0.5f, specularColorFactor = Float3(1f)
                )
            }
            @MaterialSettings(refractionMode = RefractionMode.SCREENSPACE)
            class Glass : LitMaterial {
                override fun MaterialFragment.material() = LitInputs(
                    ior = 1.5f, transmission = 0.9f, absorption = Float3(0.1f), thickness = 1f, dispersion = 0.1f
                )
            }
            @MaterialSettings(refractionMode = RefractionMode.CUBEMAP, refractionType = RefractionType.THIN)
            class Bubble : LitMaterial {
                override fun MaterialFragment.material() = LitInputs(transmission = 0.9f, microThickness = 0.1f)
            }
            class Skin : SubsurfaceMaterial {
                override fun MaterialFragment.material() = SubsurfaceInputs(
                    $surface, metallic = 0f, roughness = 0.5f, reflectance = 0.5f,
                    thickness = 0.5f, subsurfacePower = 12f, subsurfaceColor = Float3(1f)
                )
            }
            class Velvet : ClothMaterial {
                override fun MaterialFragment.material() = ClothInputs(
                    $surface, roughness = 0.5f, sheenColor = Float3(1f), subsurfaceColor = Float3(1f)
                )
            }
            class Legacy : SpecularGlossinessMaterial {
                override fun MaterialFragment.material() = SpecularGlossinessInputs(
                    $surface, specularColor = Float3(0.5f), glossiness = 0.5f
                )
            }
            class Flat : UnlitMaterial {
                override fun MaterialFragment.material() = UnlitInputs($common)
            }
            """.trimIndent()
        )

        // then
        assert(compilation.errors == emptyList<String>())
        assert(compilation.shaders.size == 8)
    }

    /** The point is to have it validated by matc. */
    @Test
    fun `should call every function of Filament`() {
        // when
        val compilation = compile(
            """
            @MaterialSettings(blending = Blending.MASKED)
            class Fragments : LitMaterial {
                override fun SurfaceFragment.normal() = Float3(getUV0(), 1f)
                override fun MaterialFragment.material(): LitInputs {
                    val a = getWorldTangentFrame()[0] + getWorldPosition() + getWorldViewVector() +
                        getWorldNormalVector() + getWorldGeometricNormalVector() + getWorldReflectedVector() +
                        getNormalizedViewportCoord() + getWorldCameraPosition() +
                        getUserWorldPosition()
                    val index = getEyeIndex()
                    val uv = uvToRenderTargetUV(getUV0())
                    val globals = getMaterialGlobal0() + getMaterialGlobal1() + getMaterialGlobal2() + getMaterialGlobal3()
                    val c = getUserTimeMod(2f) + getObjectUserData() + getNdotV() + getUserTime().x + getMaskThreshold() + getTime() + getExposure() + getEV100()
                    val d = getColor() + Float4(getUV0(), getUV1()) + getResolution()
                    val e = (getViewFromWorldMatrix() * d + getWorldFromViewMatrix() * d + getClipFromViewMatrix() * d +
                        getViewFromClipMatrix() * d + getClipFromWorldMatrix() * d + getWorldFromClipMatrix() * d +
                        getEyeFromViewMatrix() * d + getUserWorldFromWorldMatrix() * d)
                    return LitInputs(baseColor = Float4(a, c) + e * Float4(uv, uv) + globals * index.toFloat())
                }
                override fun MaterialVertex.materialVertex(inputs: MaterialVertexInputs) = inputs.copy(
                    color = getCustom0() + getCustom1() + getCustom2() + getCustom3() + getCustom4() + getCustom5(),
                    uv0 = getPosition().xy * getVertexIndex().toFloat(),
                    uv1 = inputs.uv1 + getUserTime().xy,
                    worldNormal = getWorldFromModelNormalMatrix() * inputs.worldNormal,
                    worldPosition = getWorldFromModelMatrix() * getPosition()
                )
            }
            @MaterialSettings(vertexDomain = VertexDomain.DEVICE)
            class Screen : UnlitMaterial {
                override fun MaterialFragment.material() = UnlitInputs()
                override fun MaterialVertex.materialVertex(inputs: MaterialVertexInputs) = inputs.copy(
                    clipSpaceTransform = Float4x4(2f), color = getCustom6() + getCustom7() + inputs.color
                )
            }
            """.trimIndent()
        )

        // then
        assert(compilation.errors == emptyList<String>())
    }

    @Test
    fun `should call the functions which Filament has instead of expanding them`() {
        // when
        val mat = translate(
            """
            class Subject(@Uniform val c: Float3, @Uniform val m: Float4x4) : UnlitMaterial {
                override fun MaterialFragment.material() = UnlitInputs(
                    baseColor = mulMat4x4Float3(m, ycbcrToRgb(pow4(c.x), sq(c.xy))),
                    emissive = Float4(inverseTonemap(c) + inverseTonemapSRGB(c), luminance(c) + min3(c)),
                    postLightingColor = Float4(mulMat3x3Float3(m, saturate(c)), pow5(max3(c)))
                )
                override fun MaterialVertex.materialVertex(inputs: MaterialVertexInputs) = inputs.copy(
                    worldPosition = mulMat4x4Float3(m, Float3(pow4(min3(c))))
                )
            }
            """.trimIndent()
        )

        // then
        val c = "materialParams.c"
        val m = "materialParams.m"
        assert("mulMat4x4Float3($m, ycbcrToRgb(pow4($c.x), sq($c.xy)))" in mat)
        assert("vec4(inverseTonemap($c) + inverseTonemapSRGB($c), luminance($c) + min3($c))" in mat)
        assert("vec4(mulMat3x3Float3($m, saturate($c)), pow5(max3($c)))" in mat)
        assert("mulMat4x4Float3($m, vec3(pow4(min3($c))))" in mat)
    }

    @Test
    fun `should reject color functions in the vertex stage`() {
        // when
        val errors = compile(
            """
            class Subject : UnlitMaterial {
                override fun MaterialFragment.material() = UnlitInputs()
                override fun MaterialVertex.materialVertex(inputs: MaterialVertexInputs) = inputs.copy(
                    color = Float4(inverseTonemap(inputs.color.rgb), 1f)
                )
            }
            """.trimIndent()
        ).errors

        // then
        assert(errors == listOf("4:24 inverseTonemap() is available only in the fragment stage of a Filament material"))
    }

    @Test
    fun `should require tangents when an unlit material depends on the normal`() {
        // when
        val mat = translate(
            """
            class Rim : UnlitMaterial {
                override fun MaterialFragment.material() = UnlitInputs(baseColor = Float4(1f - getNdotV()))
            }
            """.trimIndent()
        )

        // then
        assert("requires : [ tangents ]" in mat)
    }

    @Test
    fun `should reject what depends on other settings`() {
        // when
        val errors = compile(
            """
            class Glass : LitMaterial {
                override fun MaterialFragment.material() = LitInputs(
                    transmission = 1f, postLightingMixFactor = 1f, diffuseTransmission = 1f
                )
                override fun SurfaceFragment.clearCoatNormal() = Float3(1f)
            }
            class Masked : LitMaterial {
                override fun MaterialFragment.material(): LitInputs {
                    val frame = getWorldTangentFrame()
                    return LitInputs(baseColor = Float4(frame[0], getMaskThreshold()))
                }
                override fun MaterialVertex.materialVertex(inputs: MaterialVertexInputs) =
                    inputs.copy(clipSpaceTransform = Float4x4(1f))
            }
            """.trimIndent()
        ).errors

        // then
        assert(
            errors == listOf(
                "3:24 'transmission' requires refractionMode of @MaterialSettings to be other than NONE",
                "3:52 'postLightingMixFactor' requires 'postLightingColor' to be specified",
                "3:78 'diffuseTransmission' requires 'diffuseTransmissionColor' to be specified",
                "5:14 'clearCoatNormal' requires 'clearCoat' or 'clearCoatRoughness' to be specified",
                "10:55 getMaskThreshold() requires blending of @MaterialSettings to be MASKED",
                "9:21 getWorldTangentFrame() is available only if the material overrides normal() or specifies 'anisotropy'",
                "13:42 'clipSpaceTransform' requires vertexDomain of @MaterialSettings to be DEVICE"
            )
        )
    }

    @Test
    fun `should reject inputs which are not returned directly`() {
        // when
        val errors = compile(
            """
            class Stored : UnlitMaterial {
                override fun MaterialFragment.material(): UnlitInputs {
                    val inputs = UnlitInputs()
                    return inputs
                }
                override fun MaterialVertex.materialVertex(inputs: MaterialVertexInputs) = MaterialVertexInputs()
            }
            """.trimIndent()
        ).errors

        // then
        assert(
            errors == listOf(
                "3:9 'UnlitInputs' is not supported in a shader, it can only be created and returned at once",
                "4:16 material() has to return UnlitInputs(...) directly",
                "6:80 materialVertex() has to return either 'inputs' or 'inputs.copy(...)' directly"
            )
        )
    }

}
