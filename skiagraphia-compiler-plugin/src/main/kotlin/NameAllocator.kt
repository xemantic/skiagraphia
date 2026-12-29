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

/**
 * Turns Kotlin names into identifiers which are legal, not reserved and unique in their scope.
 *
 * Shadowing is avoided altogether, even though GLSL allows it, because a name hidden by a local
 * variable might be the one of a function which has to be called there.
 */
internal class NameAllocator(
    private val reserved: Set<String>,
    /** Whether names written in capitals may be macros of the target. */
    private val avoidMacros: Boolean = false
) {

    private val globals = mutableSetOf<String>()

    fun allocateGlobal(name: Name, prefix: String = "") {
        if (name.isAllocated) return
        name.text = unique(prefix + legalize(name.hint), globals::contains)
        globals += name.text
    }

    /** Fields have a namespace of their own, only words with a special meaning are off limits. */
    fun allocateFields(names: List<Name>) {
        val taken = mutableSetOf<String>()
        names.forEach { name ->
            name.text = unique(legalize(name.hint), taken::contains)
            taken += name.text
        }
    }

    fun allocateLocals(function: Function) {
        val scope = Scope(null)
        function.parameters.forEach(scope::declare)
        allocate(function.body, scope)
    }

    private fun allocate(statements: List<Statement>, scope: Scope) {
        statements.forEach { statement ->
            when (statement) {
                is Declaration -> scope.declare(statement.variable)
                is Conditional -> {
                    allocate(statement.then, Scope(scope))
                    allocate(statement.otherwise, Scope(scope))
                }
                is Counting -> {
                    val loopScope = Scope(scope)
                    loopScope.declare(statement.variable)
                    allocate(statement.body, loopScope)
                }
                is While -> allocate(statement.body, Scope(scope))
                is DoWhile -> allocate(statement.body, Scope(scope))
                is Assignment, is Evaluation, is Return, Break, Continue, Discard -> {}
            }
        }
    }

    private inner class Scope(private val parent: Scope?) {

        private val names = mutableSetOf<String>()

        fun declare(variable: Variable) {
            if (variable.name.isAllocated) return
            variable.name.text = unique(legalize(variable.name.hint), ::isVisible)
            names += variable.name.text
        }

        private fun isVisible(name: String): Boolean =
            name in names || parent?.isVisible(name) ?: (name in globals)

    }

    private fun unique(base: String, isTaken: (String) -> Boolean): String {
        fun isForbidden(name: String) = name in reserved || (avoidMacros && name.isMacroLike)
        if (!isForbidden(base) && !isTaken(base)) return base
        val stem = base.trimEnd('_').ifEmpty { "x" }
        var i = 1
        while (true) {
            // a suffixed name does not look like a macro anymore, even if the stem does
            val candidate = "${stem}_$i"
            if (candidate !in reserved && !isTaken(candidate)) return candidate
            i++
        }
    }

    private val String.isMacroLike
        get() = length > 1 && any { it.isLetter() } && none { it.isLowerCase() }

    private fun legalize(hint: String): String {
        val legal = hint
            .map { if (it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9') it else '_' }
            .joinToString("")
            // two consecutive underscores are reserved
            .replace(repeatedUnderscores, "_")
        return when {
            legal.isEmpty() || legal == "_" -> "x"
            legal.first().isDigit() -> "x$legal"
            reservedPrefixes.any { legal.startsWith(it) } -> "x_" + legal.trimStart('_')
            else -> legal
        }
    }

}

private val repeatedUnderscores = Regex("_{2,}")

/** `gl_` is reserved by GLSL, the others by WebGL. */
private val reservedPrefixes = listOf("gl_", "webgl_", "_webgl_")

internal val glslReservedNames: Set<String> = """
    main
    attribute const uniform varying buffer shared layout centroid flat smooth noperspective patch
    sample subroutine coherent volatile restrict readonly writeonly atomic_uint invariant precise
    break continue do for while switch case default if else in out inout discard return struct
    void bool int uint float double true false lowp mediump highp precision
    vec2 vec3 vec4 bvec2 bvec3 bvec4 ivec2 ivec3 ivec4 uvec2 uvec3 uvec4 dvec2 dvec3 dvec4
    mat2 mat3 mat4 mat2x2 mat2x3 mat2x4 mat3x2 mat3x3 mat3x4 mat4x2 mat4x3 mat4x4
    dmat2 dmat3 dmat4 dmat2x2 dmat2x3 dmat2x4 dmat3x2 dmat3x3 dmat3x4 dmat4x2 dmat4x3 dmat4x4
    sampler1D sampler2D sampler3D samplerCube sampler1DShadow sampler2DShadow samplerCubeShadow
    sampler1DArray sampler2DArray sampler1DArrayShadow sampler2DArrayShadow samplerCubeArray
    samplerCubeArrayShadow samplerBuffer sampler2DRect sampler2DRectShadow sampler2DMS
    sampler2DMSArray samplerExternalOES sampler3DRect texture2D texture3D textureCube
    texture2DArray texture2DMS subpassInput sampler samplerShadow
    isampler1D isampler2D isampler3D isamplerCube isampler1DArray isampler2DArray
    isamplerBuffer isampler2DRect isampler2DMS isampler2DMSArray isamplerCubeArray
    usampler1D usampler2D usampler3D usamplerCube usampler1DArray usampler2DArray
    usamplerBuffer usampler2DRect usampler2DMS usampler2DMSArray usamplerCubeArray
    image1D image2D image3D image2DRect imageCube imageBuffer image1DArray image2DArray
    image1DShadow image2DShadow image1DArrayShadow image2DArrayShadow imageCubeArray image2DMS
    image2DMSArray iimage1D iimage2D iimage3D iimage2DRect iimageCube iimageBuffer iimage1DArray
    iimage2DArray iimageCubeArray iimage2DMS iimage2DMSArray uimage1D uimage2D uimage3D
    uimage2DRect uimageCube uimageBuffer uimage1DArray uimage2DArray uimageCubeArray uimage2DMS
    uimage2DMSArray
    common partition active asm class union enum typedef template this packed resource goto inline
    noinline public static extern external interface long short half fixed unsigned superp input
    output hvec2 hvec3 hvec4 fvec2 fvec3 fvec4 filter sizeof cast namespace using row_major
    radians degrees sin cos tan asin acos atan sinh cosh tanh asinh acosh atanh
    pow exp log exp2 log2 sqrt inversesqrt abs sign floor trunc round roundEven ceil fract mod
    modf min max clamp mix step smoothstep isnan isinf floatBitsToInt floatBitsToUint
    intBitsToFloat uintBitsToFloat fma frexp ldexp packSnorm2x16 unpackSnorm2x16 packUnorm2x16
    unpackUnorm2x16 packHalf2x16 unpackHalf2x16 packUnorm4x8 packSnorm4x8 unpackUnorm4x8
    unpackSnorm4x8 packDouble2x32 unpackDouble2x32
    length distance dot cross normalize ftransform faceforward reflect refract
    matrixCompMult outerProduct transpose determinant inverse
    lessThan lessThanEqual greaterThan greaterThanEqual equal notEqual any all not
    uaddCarry usubBorrow umulExtended imulExtended bitfieldExtract bitfieldInsert bitfieldReverse
    bitCount findLSB findMSB
    textureSize textureQueryLod textureQueryLevels texture textureProj textureLod textureOffset
    texelFetch texelFetchOffset textureProjOffset textureLodOffset textureProjLod
    textureProjLodOffset textureGrad textureGradOffset textureProjGrad textureProjGradOffset
    textureGather textureGatherOffset textureGatherOffsets shadow1D shadow2D
    dFdx dFdy dFdxFine dFdyFine dFdxCoarse dFdyCoarse fwidth fwidthFine fwidthCoarse
    interpolateAtCentroid interpolateAtSample interpolateAtOffset noise1 noise2 noise3 noise4
    EmitVertex EndPrimitive barrier memoryBarrier defined
""".split(Regex("\\s+")).filterTo(mutableSetOf()) { it.isNotEmpty() }

/** On top of [glslReservedNames], macros in capitals are dealt with by [NameAllocator]. */
internal val filamentReservedNames: Set<String> = glslReservedNames + """
    material materialVertex materialParams materialConstants prepareMaterial
    float2 float3 float4 float3x3 float4x4 bool2 bool3 bool4 int2 int3 int4 uint2 uint3 uint4
    highp_mat4 saturate sq pow4 pow5 max3 min3 vmax vmin mulMat4x4Float3 mulMat3x3Float3
    luminance ycbcrToRgb inverseTonemap inverseTonemapSRGB Inverse_Tonemap_Filmic
    clipSpacePosition secondRoughness secondRoughnessWeight getWorldRayFromClip
    morphData2 morphData3 morphData4
    getResolution getWorldCameraPosition getTime getUserTime getUserTimeMod getExposure getEV100
    getViewFromWorldMatrix getWorldFromViewMatrix getClipFromViewMatrix getViewFromClipMatrix
    getEyeFromViewMatrix getClipFromWorldMatrix getWorldFromClipMatrix getUserWorldFromWorldMatrix
    getEyeIndex getObjectUserData getMaterialGlobal0 getMaterialGlobal1 getMaterialGlobal2
    getMaterialGlobal3 uvToRenderTargetUV getPosition getVertexIndex getWorldFromModelMatrix
    getWorldFromModelNormalMatrix getCustom0 getCustom1 getCustom2 getCustom3 getCustom4 getCustom5
    getCustom6 getCustom7 getColor getUV0 getUV1 getMaskThreshold getWorldTangentFrame
    getWorldPosition getUserWorldPosition getWorldViewVector getWorldGeometricNormalVector
    getNormalizedViewportCoord getWorldNormalVector getWorldReflectedVector getNdotV
""".split(Regex("\\s+")).filter { it.isNotEmpty() }
