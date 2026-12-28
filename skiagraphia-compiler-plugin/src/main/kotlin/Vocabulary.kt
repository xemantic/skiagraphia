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

@file:OptIn(UnsafeDuringIrConstructionAPI::class)

package com.xemantic.skiagraphia.compiler

import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.declarations.IrAnnotationContainer
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrConstructor
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.expressions.IrGetValue
import org.jetbrains.kotlin.ir.expressions.IrStatementOrigin
import org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classFqName
import org.jetbrains.kotlin.ir.types.classOrNull
import org.jetbrains.kotlin.ir.types.isMarkedNullable
import org.jetbrains.kotlin.ir.util.fqNameWhenAvailable
import org.jetbrains.kotlin.ir.util.getAllSuperclasses
import org.jetbrains.kotlin.ir.util.hasAnnotation
import org.jetbrains.kotlin.ir.util.primaryConstructor
import org.jetbrains.kotlin.ir.util.properties
import org.jetbrains.kotlin.ir.util.render
import org.jetbrains.kotlin.name.FqName

internal const val MATH = "com.xemantic.skiagraphia.math"
internal const val SHADER = "com.xemantic.skiagraphia.shader"
internal const val FILAMENT = "com.xemantic.skiagraphia.filament"

internal object Annotations {
    val uniform = FqName("$SHADER.Uniform")
    val fragCoord = FqName("$SHADER.FragCoord")
    val frontFacing = FqName("$SHADER.FrontFacing")
    val vertexId = FqName("$SHADER.VertexId")
    val instanceId = FqName("$SHADER.InstanceId")
    val materialSettings = FqName("$FILAMENT.MaterialSettings")
}

/** There are only floats on the GPU, so types of both precisions have the same counterpart. */
private val builtInTypes: Map<String, ShaderType> = mapOf(
    "kotlin.Unit" to ShaderType.Void,
    "kotlin.Boolean" to ShaderType.Bool,
    "kotlin.Int" to ShaderType.Int,
    "kotlin.Float" to ShaderType.Float,
    "kotlin.Double" to ShaderType.Float,
    "$SHADER.Sampler2D" to ShaderType.Sampler2D
) + listOf("", "f").flatMap { precision ->
    (2..4).map { "$MATH.Vec$it$precision" to ShaderType.Vector(it) } +
            (3..4).map { "$MATH.Mat$it$precision" to ShaderType.Matrix(it) }
}

/** The members of these are operators and components. */
internal val vectorAndMatrixNames: Set<String> =
    builtInTypes.filterValues { it is ShaderType.Vector || it is ShaderType.Matrix }.keys

/** Whether it is `Double`, or consists of them. */
internal val IrType.consistsOfDoubles: Boolean
    get() = classFqName?.asString().let { it == "kotlin.Double" || (it in vectorAndMatrixNames && !it!!.endsWith("f")) }

internal fun IrType.builtInTypeOrNull(): ShaderType? =
    if (isMarkedNullable()) null else classFqName?.let { builtInTypes[it.asString()] }

/** The functions which a material can call, available through the receiver. */
internal val IrType.isMaterialContext: Boolean
    get() = classFqName?.asString() in materialContexts

private val materialContexts = setOf(
    "$FILAMENT.MaterialContext",
    "$FILAMENT.MaterialVertex",
    "$FILAMENT.SurfaceFragment",
    "$FILAMENT.MaterialFragment"
)

internal val IrClass.isMaterialContext: Boolean
    get() = fqNameWhenAvailable?.asString() in materialContexts

internal val IrType.isMaterialVertexInputs: Boolean
    get() = classFqName?.asString() == "$FILAMENT.MaterialVertexInputs"

internal fun IrClass.implements(fqName: String): Boolean =
    getAllSuperclasses().any { it.fqNameWhenAvailable?.asString() == fqName }

internal fun IrAnnotationContainer.isAnnotatedWith(annotation: FqName) = hasAnnotation(annotation)

/** Properties declared in the primary constructor, along with the parameters initializing them. */
internal fun IrClass.constructorProperties(): Map<IrValueParameter, IrProperty> {
    val constructor: IrConstructor = primaryConstructor ?: return emptyMap()
    val propertyByParameter = properties.mapNotNull { property ->
        val initializer = property.backingField?.initializer?.expression as? IrGetValue
        if (initializer?.origin != IrStatementOrigin.INITIALIZE_PROPERTY_FROM_PARAMETER) null
        else initializer.symbol.owner to property
    }.toMap()
    return constructor.parameters.mapNotNull { parameter ->
        propertyByParameter[parameter]?.let { parameter to it }
    }.toMap(LinkedHashMap())
}

/** The type as it should appear in a message. */
internal val IrType.readable: String
    get() = render().replace(packages, "")

private val packages = Regex("\\b(kotlin|$MATH|$SHADER|$FILAMENT)\\.")

internal val IrType.classOwner: IrClass? get() = classOrNull?.owner

internal fun requireType(element: IrElement, type: IrType, expected: ShaderType, what: String) {
    if (type.builtInTypeOrNull() != expected) unsupported(element, "$what, but it is ${type.readable}")
}
