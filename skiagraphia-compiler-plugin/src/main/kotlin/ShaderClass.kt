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

import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrFile
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI
import org.jetbrains.kotlin.ir.types.classFqName
import org.jetbrains.kotlin.ir.util.file
import org.jetbrains.kotlin.ir.util.functions
import org.jetbrains.kotlin.ir.util.isAnonymousObject
import org.jetbrains.kotlin.ir.util.isInterface
import org.jetbrains.kotlin.ir.util.kotlinFqName

/** The kinds of shaders, each of them with an interface to implement. */
internal enum class ShaderKind(val interfaceName: String) {
    FRAGMENT("$SHADER.FragmentShader"),
    VERTEX("$SHADER.VertexShader"),
    MATERIAL("$FILAMENT.Material")
}

/** Returns what kind of shader it is, or `null` if it is not a class which can be translated. */
internal fun IrClass.shaderKindOrNull(): ShaderKind? =
    if (isInterface || modality == Modality.ABSTRACT || modality == Modality.SEALED || isAnonymousObject) null
    else ShaderKind.entries.firstOrNull { implements(it.interfaceName) }

/** What all the kinds of shaders have in common. */
@OptIn(UnsafeDuringIrConstructionAPI::class)
internal class ShaderClass(
    val declaration: IrClass,
    private val diagnostics: Diagnostics
) {

    val file: IrFile = declaration.file

    val name: String = declaration.name.asString()

    val uniforms: Map<IrProperty, Uniform> = findUniforms()

    fun error(element: IrElement, message: String) = diagnostics.error(message, file, element, declaration)

    private fun findUniforms(): Map<IrProperty, Uniform> {
        if (declaration.typeParameters.isNotEmpty()) error(declaration, "The shader '$name' cannot be generic")
        declaration.superTypes
            .firstOrNull { it.classOwner?.isInterface == false && it.classFqName?.asString() != "kotlin.Any" }
            ?.let { error(declaration, "The shader '$name' cannot extend a class, share code using top level functions") }
        val inConstructor = declaration.constructorProperties().values
        val uniforms = LinkedHashMap<IrProperty, Uniform>()
        declaration.declarations.filterIsInstance<IrProperty>()
            .filter { it.isAnnotatedWith(Annotations.uniform) }
            .forEach { property ->
                val type = property.backingField?.type?.builtInTypeOrNull()
                when {
                    property !in inConstructor ->
                        error(property, "The uniform '${property.name}' has to be declared in the primary constructor")
                    property.isVar ->
                        error(property, "The uniform '${property.name}' has to be a val, create another instance to change it")
                    type == null || type == ShaderType.Void -> error(
                        property,
                        "The uniform '${property.name}' cannot be of the type ${property.backingField!!.type.readable}," +
                                " use Float, Double, Int, Boolean, a vector, a matrix or Sampler2D"
                    )
                    else -> uniforms[property] = Uniform(Name(property.name.asString()), type)
                }
            }
        return uniforms
    }

    /** Finds what overrides a function of the API, or `null` if the class leaves the default one. */
    fun overriding(name: String, api: String): IrSimpleFunction? = declaration.functions.firstOrNull {
        !it.isFakeOverride && it.name.asString() == name && it.overridesFunctionOf(api)
    }

    private fun IrSimpleFunction.overridesFunctionOf(api: String): Boolean = overriddenSymbols.any {
        val overridden = it.owner
        (overridden.parent as? IrClass)?.kotlinFqName?.asString()?.startsWith(api) == true
                || overridden.overridesFunctionOf(api)
    }

    /** Binds all the parameters which do not exist in the shader. */
    fun instanceBindings(function: IrFunction): Map<IrValueParameter, Binding> =
        function.parameters.mapNotNull { parameter ->
            when {
                parameter.type.classOwner === declaration -> parameter to Binding.Shader
                parameter.type.isMaterialContext -> parameter to Binding.Context
                else -> null
            }
        }.toMap()

}
