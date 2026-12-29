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

import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.declarations.IrFile
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrParameterKind
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.expressions.IrCall
import org.jetbrains.kotlin.ir.expressions.IrConst
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.expressions.IrGetEnumValue
import org.jetbrains.kotlin.ir.expressions.IrGetValue
import org.jetbrains.kotlin.ir.expressions.IrVararg
import org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI
import org.jetbrains.kotlin.ir.types.IrSimpleType
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.util.getAnnotation
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.util.primaryConstructor

/** The content of a `.mat` file. */
internal class FilamentMaterial(
    val name: String,
    val shadingModel: String,
    val uniforms: List<Uniform>,
    val requires: List<String>,
    /** The other settings, in the order of declaration, with the values as they should be printed. */
    val settings: Map<String, String>,
    val highPrecision: Boolean,
    val fragment: ShaderProgram,
    val vertex: ShaderProgram?
)

@OptIn(UnsafeDuringIrConstructionAPI::class)
internal class FilamentMaterialTranslator(
    private val shader: ShaderClass,
    private val diagnostics: Diagnostics
) {

    private val shadingModel = shadingModels.entries
        .first { shader.declaration.implements("$FILAMENT.${it.key}") }.value

    private val settings: Map<String, IrExpression> = settings()

    /** The inputs specified by at least one of the returns, along with one of the values. */
    private val specifiedInputs = mutableMapOf<String, IrElement>()

    private val material = Variable(Name("material", "material"), ShaderType.Void)

    private fun lowering(isFragment: Boolean) = ShaderLowering(
        shader.declaration, shader.uniforms, diagnostics, isFilament = true, isFragment
    )

    /** Returns `null` if there were errors. */
    fun translate(): FilamentMaterial? {
        val errorsBefore = diagnostics.errorCount
        val main = shader.overriding("material", FILAMENT)
        if (main == null) {
            shader.error(shader.declaration, "The material '${shader.name}' has to declare material() itself")
            return null
        }
        val fragment = lowering(isFragment = true)
        fragment(main, fragment)
        val vertexFunction = shader.overriding("materialVertex", FILAMENT)
        val vertex = vertexFunction?.let { function -> lowering(isFragment = false).also { vertex(function, it) } }
        val requires = requires(fragment, vertex)
        val printed = printedSettings()
        if (diagnostics.errorCount > errorsBefore) return null
        return FilamentMaterial(
            name = (settings["name"] as? IrConst)?.value?.toString()?.ifEmpty { null } ?: shader.name,
            shadingModel, shader.uniforms.values.toList(), requires, printed,
            highPrecision = (settings["highPrecision"] as? IrConst)?.value != false,
            fragment.program,
            vertex?.program
        ).also(::allocateNames)
    }

    private fun allocateNames(material: FilamentMaterial) {
        val parameters = NameAllocator(filamentReservedNames, avoidMacros = true)
        material.uniforms.forEach { parameters.allocateGlobal(it.name) }
        // Filament compiles its own shaders together with the material, and there is no way to know
        // what functions these shaders have, therefore the names have to be distinctive
        val prefix = shader.name.replaceFirstChar { it.lowercase() } + "_"
        listOfNotNull(material.fragment, material.vertex).forEach {
            it.allocateNames(NameAllocator(filamentReservedNames, avoidMacros = true), prefix)
        }
    }

    // fragment

    private fun fragment(main: IrSimpleFunction, lowering: ShaderLowering) {
        val prologue = mutableListOf<Statement>()
        // prepareMaterial() calculates everything what depends on the normals
        normals.forEach { name ->
            shader.overriding(name, FILAMENT)?.let { function ->
                val normal = lowering.function(function, shader.instanceBindings(function))
                val target = Member(material, Name(name, name), ShaderType.Vector(3))
                if (normal.discards) shader.error(function, "discard() can only be called by material()")
                prologue += Assignment(target, FunctionCall(normal, emptyList()))
                specifiedInputs[name] = function
            }
        }
        prologue += Evaluation(BuiltInCall("prepareMaterial", listOf(material), ShaderType.Void))
        val function = Function(Name("material", "material"), emptyList(), ShaderType.Void)
        function.signature = "void material(inout MaterialInputs material)"
        lowering.entryPoint(
            main, function, shader.instanceBindings(main), prologue, InputsSink(lowering, main)
        )
        checkInputs(main)
        checkApi(lowering)
    }

    private inner class InputsSink(
        private val lowering: ShaderLowering,
        main: IrFunction
    ) : Sink() {

        private val inputsClass = main.returnType.classFqNameString()

        override val acceptsExpressions get() = false

        override fun consume(value: Expr, element: IrExpression) {
            val call = element.constructorCallOf(inputsClass) ?: unsupported(
                element, "material() has to return ${inputsClass.substringAfterLast('.')}(...) directly"
            )
            val provided = call.symbol.owner.parameters.filter { call.arguments[it.indexInParameters] != null }
            val arguments = provided.map { call.arguments[it.indexInParameters]!! }
            provided.zip(lowering.operands(arguments)).forEachIndexed { index, (parameter, input) ->
                val name = parameter.name.asString()
                if (name !in specifiedInputs) specifiedInputs[name] = arguments[index]
                lowering.emit(Assignment(Member(material, Name(name, name), input.type), input))
            }
            lowering.emit(Return(null))
        }

    }

    /** Filament has no such inputs, or ignores them, unless the material is configured for them. */
    private fun checkInputs(main: IrSimpleFunction) {
        fun check(input: String, isAvailable: Boolean, condition: String) {
            val element = specifiedInputs[input] ?: return
            if (!isAvailable) diagnostics.error("'$input' requires $condition", shader.file, element, main)
        }
        val refraction = enumSetting("refractionMode") ?: "NONE"
        val hasRefraction = refraction != "NONE"
        val isThin = enumSetting("refractionType") == "THIN"
        val mode = "refractionMode of @MaterialSettings to be other than NONE"
        check("transmission", hasRefraction, mode)
        check("microThickness", hasRefraction && isThin, "$mode, and refractionType to be THIN")
        check("dispersion", hasRefraction && !isThin, "$mode, and refractionType to be SOLID")
        check("postLightingMixFactor", "postLightingColor" in specifiedInputs, "'postLightingColor' to be specified")
        check(
            "diffuseTransmission", "diffuseTransmissionColor" in specifiedInputs,
            "'diffuseTransmissionColor' to be specified"
        )
        check(
            "clearCoatNormal", "clearCoat" in specifiedInputs || "clearCoatRoughness" in specifiedInputs,
            "'clearCoat' or 'clearCoatRoughness' to be specified"
        )
    }

    private fun checkApi(lowering: ShaderLowering) {
        lowering.materialApi["getMaskThreshold"]?.let { (file, element) ->
            if (enumSetting("blending") != "MASKED") {
                diagnostics.error("getMaskThreshold() requires blending of @MaterialSettings to be MASKED", file, element)
            }
        }
        lowering.materialApi["getWorldTangentFrame"]?.let { (file, element) ->
            // it is not calculated otherwise
            if ((normals + "anisotropy").none { it in specifiedInputs }) diagnostics.error(
                "getWorldTangentFrame() is available only if the material overrides normal() or specifies 'anisotropy'",
                file, element
            )
        }
    }

    // vertex

    private fun vertex(declaration: IrSimpleFunction, lowering: ShaderLowering) {
        val function = Function(Name("materialVertex", "materialVertex"), emptyList(), ShaderType.Void)
        function.signature = "void materialVertex(inout MaterialVertexInputs material)"
        val inputs = declaration.parameters.last { it.kind == IrParameterKind.Regular }
        lowering.entryPoint(
            declaration, function,
            shader.instanceBindings(declaration) + (inputs to Binding.VertexInputs(material)),
            sink = VertexInputsSink(lowering, declaration)
        )
        lowering.materialApi["clipSpaceTransform"]?.let { (file, element) -> checkClipSpace(element, file) }
    }

    private fun checkClipSpace(element: IrElement, file: IrFile) {
        if (enumSetting("vertexDomain") != "DEVICE") diagnostics.error(
            "'clipSpaceTransform' requires vertexDomain of @MaterialSettings to be DEVICE", file, element
        )
    }

    private inner class VertexInputsSink(
        private val lowering: ShaderLowering,
        declaration: IrSimpleFunction
    ) : Sink() {

        private val inputs = declaration.parameters.last { it.kind == IrParameterKind.Regular }

        override val acceptsExpressions get() = false

        private fun IrExpression?.isInputs() = this is IrGetValue && symbol.owner === inputs

        override fun consume(value: Expr, element: IrExpression) {
            if (!element.isInputs()) copy(element)
            lowering.emit(Return(null))
        }

        private fun copy(element: IrExpression) {
            val call = (element as? IrCall)?.takeIf {
                it.symbol.owner.kotlinFqName.asString() == "$FILAMENT.MaterialVertexInputs.copy"
                        && it.arguments[0].isInputs()
            } ?: unsupported(
                element, "materialVertex() has to return either '${inputs.name}' or '${inputs.name}.copy(...)' directly"
            )
            val provided = call.symbol.owner.parameters.drop(1).filter { call.arguments[it.indexInParameters] != null }
            val arguments = provided.map { call.arguments[it.indexInParameters]!! }
            val values = lowering.operands(arguments).mapIndexed { index, input ->
                // an assignment must not change what the next one reads
                if (provided.size > 1 && input.any { it is Member && it.target === material }) {
                    lowering.spill(input, provided[index].name.asString())
                }
                else input
            }
            provided.zip(values).forEachIndexed { index, (parameter, input) ->
                val name = parameter.name.asString()
                lowering.usesMaterialApi(name, shader.file, arguments[index])
                lowering.emit(Assignment(Member(material, Name(name, name), input.type), input))
            }
        }

    }

    // settings

    private fun settings(): Map<String, IrExpression> {
        val annotation = shader.declaration.getAnnotation(Annotations.materialSettings) ?: return emptyMap()
        return annotation.type.classOwner!!.primaryConstructor!!.parameters.mapNotNull { parameter ->
            annotation.arguments[parameter.indexInParameters]?.let { parameter.name.asString() to it }
        }.toMap(LinkedHashMap())
    }

    private fun IrExpression.enumEntry(): String? = (this as? IrGetEnumValue)?.symbol?.owner?.name?.asString()

    private fun enumSetting(name: String): String? = settings[name]?.enumEntry()

    private fun enumArraySetting(name: String): List<String> =
        (settings[name] as? IrVararg)?.elements.orEmpty().mapNotNull { (it as? IrExpression)?.enumEntry() }

    /** Adds the attributes on which the called functions depend, for a material may not call them otherwise. */
    private fun requires(vararg stages: ShaderLowering?): List<String> {
        val api = stages.filterNotNull().flatMap { it.materialApi.keys }
        val needed = api.mapNotNullTo(mutableSetOf()) { function ->
            attributeByFunction[function]?.takeIf {
                // any lit material requires them already
                it != "TANGENTS" || shadingModel == "unlit"
            }
        }
        val declared = enumArraySetting("requires")
        return (declared + (needed - declared.toSet()).sorted()).distinct().map { it.lowercase() }
    }

    private fun printedSettings(): Map<String, String> {
        val name = (settings["name"] as? IrConst)?.value as? String
        if (name != null && !Regex("^[^\"\\\\\\n]*$").matches(name)) {
            diagnostics.error(
                "The name of a material cannot contain quotes, backslashes or line breaks",
                shader.file, settings.getValue("name"), shader.declaration
            )
        }
        return settings.filterKeys { it !in setOf("name", "requires", "highPrecision") }
            .mapValues { (_, value) ->
                when (value) {
                    is IrConst -> value.value.toString()
                    is IrGetEnumValue -> value.enumEntry()!!.toCamelCase()
                    is IrVararg -> value.elements.joinToString(", ", "[ ", " ]") {
                        (it as IrExpression).enumEntry()!!.toCamelCase()
                    }
                    else -> error("Unexpected value of a setting: $value")
                }
            }
    }

    private fun String.toCamelCase() = lowercase().replace(Regex("_([a-z])")) { it.groupValues[1].uppercase() }

}

private fun IrType.classFqNameString(): String =
    ((this as IrSimpleType).classOwner)!!.kotlinFqName.asString()

private val shadingModels = mapOf(
    "LitMaterial" to "lit",
    "SubsurfaceMaterial" to "subsurface",
    "ClothMaterial" to "cloth",
    "SpecularGlossinessMaterial" to "specularGlossiness",
    "UnlitMaterial" to "unlit"
)

private val normals = listOf("normal", "bentNormal", "clearCoatNormal")

private val attributeByFunction: Map<String, String> = mapOf(
    "getColor" to "COLOR", "color" to "COLOR",
    "getUV0" to "UV0", "uv0" to "UV0",
    "getUV1" to "UV1", "uv1" to "UV1",
    "worldNormal" to "TANGENTS",
    "getWorldTangentFrame" to "TANGENTS",
    "getWorldNormalVector" to "TANGENTS",
    "getWorldGeometricNormalVector" to "TANGENTS",
    "getWorldReflectedVector" to "TANGENTS",
    "getNdotV" to "TANGENTS"
) + (0..7).associate { "getCustom$it" to "CUSTOM$it" }

internal fun FilamentMaterial.print(): String = buildString {
    appendLine("material {")
    val entries = buildList {
        add("name : \"$name\"")
        add("shadingModel : $shadingModel")
        if (uniforms.isNotEmpty()) add(uniforms.joinToString(",\n", "parameters : [\n", "\n$INDENT]") { parameter(it) })
        if (requires.isNotEmpty()) add(requires.joinToString(", ", "requires : [ ", " ]"))
        settings.forEach { (key, value) -> add("$key : $value") }
    }
    appendLine(entries.joinToString(",\n") { INDENT + it })
    appendLine("}")
    vertex?.let {
        appendLine()
        appendLine("vertex {")
        // everything is highp there by default
        append(printer("").print(it))
        appendLine("}")
    }
    appendLine()
    appendLine("fragment {")
    append(printer(if (highPrecision) "highp" else "").print(fragment))
    appendLine("}")
}

private fun FilamentMaterial.parameter(uniform: Uniform): String {
    val type = when (val type = uniform.type) {
        ShaderType.Sampler2D -> "sampler2d"
        is ShaderType.Vector -> "float${type.size}"
        is ShaderType.Matrix -> "float${type.size}x${type.size}"
        else -> type.glsl
    }
    val precision = if (highPrecision && uniform.type != ShaderType.Bool) ", precision : high" else ""
    // without quotes matc would take a name like `n` for the beginning of `null`
    return "$INDENT$INDENT{ type : $type, name : \"${uniform.name.text}\"$precision }"
}

private fun printer(precision: String) = ShaderPrinter(
    uniformReference = {
        if (it.type == ShaderType.Sampler2D) "materialParams_${it.name.text}"
        else "materialParams.${it.name.text}"
    },
    precision = precision,
    baseIndent = INDENT
)

private const val INDENT = "    "
