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

import org.jetbrains.kotlin.backend.common.extensions.IrGenerationExtension
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.backend.common.lower.DeclarationIrBuilder
import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.builders.irBlockBody
import org.jetbrains.kotlin.ir.builders.irCall
import org.jetbrains.kotlin.ir.builders.irGet
import org.jetbrains.kotlin.ir.builders.irString
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrDeclarationOrigin
import org.jetbrains.kotlin.ir.declarations.IrFile
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrParameterKind
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.expressions.IrCall
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.expressions.IrGetEnumValue
import org.jetbrains.kotlin.ir.expressions.impl.IrConstImpl
import org.jetbrains.kotlin.ir.symbols.IrSimpleFunctionSymbol
import org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.isDouble
import org.jetbrains.kotlin.ir.util.fileOrNull
import org.jetbrains.kotlin.ir.util.functions
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.visitors.IrTransformer
import org.jetbrains.kotlin.ir.visitors.IrVisitorVoid
import org.jetbrains.kotlin.ir.visitors.acceptChildrenVoid
import org.jetbrains.kotlin.ir.visitors.acceptVoid
import org.jetbrains.kotlin.name.CallableId
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.Name
import java.io.File

/**
 * Translates the shaders of a module, generates the binding of their uniforms, and replaces calls
 * of `glsl()` and `filamentMaterial()` with the translated source.
 */
@OptIn(UnsafeDuringIrConstructionAPI::class)
internal class SkiagraphiaIrGenerationExtension(
    messageCollector: MessageCollector,
    private val outputDirectory: File?,
    private val scalarReplacement: Boolean
) : IrGenerationExtension {

    private val diagnostics = Diagnostics(messageCollector)

    override fun generate(moduleFragment: IrModuleFragment, pluginContext: IrPluginContext) {
        val shaders = findShaders(moduleFragment)
            .associateWith { TranslatedShader(it, it.shaderKindOrNull()!!) }
        shaders.values.forEach { it.generateUniformBinding(pluginContext) }
        val transformer = SourceIntrinsicTransformer(shaders, pluginContext)
        moduleFragment.files.forEach { it.transform(transformer, it) }
        if (outputDirectory != null && diagnostics.errorCount == 0) {
            // of shaders which were renamed or removed
            outputDirectory.listFiles { file -> file.extension in shaderExtensions }.orEmpty().forEach(File::delete)
            shaders.values.forEach { it.write(outputDirectory) }
        }
        // the shaders are translated from the original code, so it has to be the last
        if (scalarReplacement && diagnostics.errorCount == 0) replaceVectorsWithScalars(moduleFragment, pluginContext)
    }

    private fun findShaders(module: IrModuleFragment): List<IrClass> = buildList {
        module.acceptVoid(object : IrVisitorVoid() {
            override fun visitElement(element: IrElement) {
                element.acceptChildrenVoid(this)
            }

            override fun visitClass(declaration: IrClass) {
                if (declaration.shaderKindOrNull() != null) add(declaration)
                super.visitClass(declaration)
            }
        })
    }

    private inner class TranslatedShader(
        private val declaration: IrClass,
        val kind: ShaderKind
    ) {

        private val shader = ShaderClass(declaration, diagnostics)

        private val glsl: GlslShader? =
            if (kind == ShaderKind.MATERIAL) null
            else GlslShaderTranslator(shader, kind, diagnostics).translate()

        /** The source of the material, or `null` if it is not one, or if there were errors. */
        val material: String? =
            if (kind != ShaderKind.MATERIAL) null
            else FilamentMaterialTranslator(shader, diagnostics).translate()?.print()

        private val sources = mutableMapOf<GlslVersion, String?>()

        fun glsl(version: GlslVersion): String? = sources.getOrPut(version) { glsl?.print(version) }

        fun write(directory: File) {
            directory.mkdirs()
            val name = declaration.kotlinFqName.asString()
            fun write(suffix: String, source: String) = File(directory, name + suffix).writeText(source)
            material?.let { write(".mat", it) }
            if (glsl != null) {
                glsl(GlslVersion.ES_300)
                val extension = if (kind == ShaderKind.VERTEX) "vert" else "frag"
                sources.forEach { (version, source) -> write("${version.fileSuffix}.$extension", source!!) }
            }
        }

        /** Overrides `bindUniforms()` inherited from the interface. */
        fun generateUniformBinding(context: IrPluginContext) {
            val function = declaration.functions.firstOrNull {
                it.isFakeOverride && it.name.asString() == "bindUniforms"
            } ?: return
            if (shader.uniforms.values.any { !it.name.isAllocated }) return // there were errors
            val (receiver, binder) = function.parameters
            check(receiver.kind == IrParameterKind.DispatchReceiver)
            function.isFakeOverride = false
            function.origin = IrDeclarationOrigin.DEFINED
            function.modality = Modality.FINAL
            receiver.type = checkNotNull(declaration.thisReceiver).type
            val binderFunctions = binder.type.classOwner!!.functions
                .filter { it.name.asString() == "bind" }
                .associateBy { it.parameters.last().type.builtInTypeOrNull() }
            function.body = DeclarationIrBuilder(context, function.symbol).irBlockBody {
                shader.uniforms.forEach { (property: IrProperty, uniform: Uniform) ->
                    +irCall(binderFunctions.getValue(uniform.type)).apply {
                        arguments[0] = irGet(binder)
                        arguments[1] = irString(uniform.name.text)
                        val value = irCall(property.getter!!).apply { arguments[0] = irGet(receiver) }
                        arguments[2] =
                            if (!value.type.consistsOfDoubles) value
                            else irCall(context.conversionToFloats(value.type)).apply { arguments[0] = value }
                    }
                }
            }
        }

    }

    private inner class SourceIntrinsicTransformer(
        private val shaders: Map<IrClass, TranslatedShader>,
        private val context: IrPluginContext
    ) : IrTransformer<IrFile>() {

        override fun visitCall(expression: IrCall, data: IrFile): IrElement {
            expression.transformChildren(this, data)
            val source = when (expression.symbol.owner.kotlinFqName.asString()) {
                "$SHADER.glsl" -> shaderOf(expression, data, "glsl")?.let { shader ->
                    version(expression, data)?.let { shader.glsl(it) }
                }
                "$FILAMENT.filamentMaterial" -> shaderOf(expression, data, "filamentMaterial")?.material
                else -> return expression
            }
            // when it is missing, an error was reported already, so the compilation fails anyway
            return IrConstImpl.string(
                expression.startOffset, expression.endOffset, context.irBuiltIns.stringType, source.orEmpty()
            )
        }

        private fun shaderOf(call: IrCall, file: IrFile, function: String): TranslatedShader? {
            val type = call.typeArguments[0]
            val declaration = type?.classOwner
            if (declaration == null) {
                diagnostics.error("$function() needs a concrete class instead of a type parameter", file, call)
                return null
            }
            shaders[declaration]?.let { return it }
            val name = declaration.name
            diagnostics.error(
                when {
                    declaration.shaderKindOrNull() == null ->
                        "'$name' is not a concrete shader class, $function() needs one"
                    declaration.fileOrNull == null ->
                        "'$name' is declared in another module, so its code is not available here," +
                                " store the result of $function<$name>() in a property next to the class and use it instead"
                    else -> "'$name' was not translated"
                },
                file, call
            )
            return null
        }

        private fun version(call: IrCall, file: IrFile): GlslVersion? {
            val argument: IrExpression = call.arguments.firstOrNull() ?: return GlslVersion.ES_300
            val entry = (argument as? IrGetEnumValue)?.symbol?.owner?.name?.asString()
            if (entry == null) {
                diagnostics.error(
                    "The version has to be specified in place, e.g. GlslVersion.CORE_330, because the source is generated during the compilation",
                    file, argument
                )
                return null
            }
            return GlslVersion.valueOf(entry)
        }

    }

}

/** Returns `toFloat()`, `toVec3f()` and so on. */
@OptIn(UnsafeDuringIrConstructionAPI::class)
private fun IrPluginContext.conversionToFloats(type: IrType): IrSimpleFunctionSymbol {
    if (type.isDouble()) return irBuiltIns.doubleClass.owner.functions.single { it.name.asString() == "toFloat" }.symbol
    val name = type.classOwner!!.name.asString()
    return finderForBuiltins()
        .findFunctions(CallableId(FqName(MATH), Name.identifier("to${name}f")))
        .single()
}

private val shaderExtensions = setOf("vert", "frag", "mat")
