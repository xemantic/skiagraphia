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
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrParameterKind
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI
import org.jetbrains.kotlin.ir.types.IrSimpleType
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.isUnit
import org.jetbrains.kotlin.ir.types.typeOrNull
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.name.FqName

/** A vertex or fragment shader, ready to be printed in any version of GLSL. */
internal class GlslShader(
    val kind: ShaderKind,
    val uniforms: List<Uniform>,
    val inputs: List<InterfaceVariable>,
    val outputs: List<InterfaceVariable>,
    val program: ShaderProgram
)

/** An `in` or `out` variable. */
internal class InterfaceVariable(
    val name: Name,
    val type: ShaderType,
    val location: Int?
)

@OptIn(UnsafeDuringIrConstructionAPI::class)
internal class GlslShaderTranslator(
    private val shader: ShaderClass,
    private val kind: ShaderKind,
    private val diagnostics: Diagnostics
) {

    private val lowering = ShaderLowering(
        shader.declaration, shader.uniforms, diagnostics,
        isFilament = false, isFragment = kind == ShaderKind.FRAGMENT
    )

    private var inputs = emptyList<InterfaceVariable>()

    private var outputs = emptyList<InterfaceVariable>()

    /** Returns `null` if there were errors. */
    fun translate(): GlslShader? {
        val errorsBefore = diagnostics.errorCount
        val main = shader.overriding("main", SHADER)
        if (main == null) {
            shader.error(shader.declaration, "The shader '${shader.name}' has to declare main() itself")
            return null
        }
        val function = Function(Name("main", "main"), emptyList(), ShaderType.Void)
        try {
            val input = main.parameters.last { it.kind == IrParameterKind.Regular }
            val bindings = shader.instanceBindings(main) + (input to inputBinding(input))
            lowering.entryPoint(main, function, bindings, sink = if (kind == ShaderKind.VERTEX) {
                val varyings = (main.returnType as? IrSimpleType)?.arguments?.singleOrNull()?.typeOrNull
                    ?: unsupported(main, "main() of a vertex shader has to return VertexOutput")
                VertexSink(outputVariables(varyings, main))
            } else {
                FragmentSink()
            })
        } catch (e: UnsupportedKotlinException) {
            shader.error(e.element, e.message!!)
        }
        if (diagnostics.errorCount > errorsBefore) return null
        return GlslShader(
            kind,
            shader.uniforms.values.toList(),
            inputs, outputs,
            lowering.program
        ).also(::allocateNames)
    }

    /**
     * The names of what is shared with the other stage go first and do not depend on anything
     * else, because both stages have to agree on them.
     */
    private fun allocateNames(result: GlslShader) {
        val names = NameAllocator(glslReservedNames)
        (result.outputs + result.inputs).forEach { names.allocateGlobal(it.name) }
        result.uniforms.forEach { names.allocateGlobal(it.name) }
        result.program.allocateNames(names)
    }

    // inputs

    private fun inputBinding(parameter: IrValueParameter): Binding {
        val type = parameter.type
        if (type.isUnit()) return Binding.Value(NoValue)
        val owner = interfaceClass(type, parameter)
        val variables = mutableListOf<InterfaceVariable>()
        var location = 0
        val fields = owner.constructorProperties().values.associateWith { property ->
            builtInInput(property) ?: run {
                val variableType = interfaceType(property)
                val isVertex = kind == ShaderKind.VERTEX
                val variable = InterfaceVariable(
                    Name((if (isVertex) "a_" else "v_") + property.name.asString()),
                    variableType,
                    if (isVertex) location else null
                )
                location += if (variableType is ShaderType.Matrix) variableType.size else 1
                variables += variable
                Variable(variable.name, variableType)
            }
        }
        inputs = variables
        return Binding.Interface(owner, fields)
    }

    private fun interfaceClass(type: IrType, element: IrElement): IrClass {
        val owner = type.classOwner
        // also checks the class
        if (type.builtInTypeOrNull() != null || lowering.typeOf(type, element) !is StructType) {
            unsupported(
                element,
                "The input of a shader has to be a class with properties, or Unit if there is none, but it is ${type.readable}"
            )
        }
        return owner!!
    }

    private fun interfaceType(property: IrProperty): ShaderType {
        val type = lowering.typeOf(property.backingField!!.type, property)
        if (type == ShaderType.Bool || type is StructType) unsupported(
            property, "'${property.name}' cannot be passed between the stages, only numbers, vectors and matrices can"
        )
        return type
    }

    private class BuiltIn(
        val annotation: FqName,
        val kind: ShaderKind,
        val variable: String,
        val type: ShaderType
    )

    private val builtIns = listOf(
        BuiltIn(Annotations.fragCoord, ShaderKind.FRAGMENT, "gl_FragCoord", ShaderType.Vector(4)),
        BuiltIn(Annotations.frontFacing, ShaderKind.FRAGMENT, "gl_FrontFacing", ShaderType.Bool),
        BuiltIn(Annotations.vertexId, ShaderKind.VERTEX, "gl_VertexID", ShaderType.Int),
        BuiltIn(Annotations.instanceId, ShaderKind.VERTEX, "gl_InstanceID", ShaderType.Int)
    )

    private fun IrProperty.builtInOrNull(stage: ShaderKind): BuiltIn? =
        builtIns.firstOrNull { it.kind == stage && isAnnotatedWith(it.annotation) }?.also {
            requireType(
                this, backingField!!.type, it.type,
                "'$name' has to be of the type ${if (it.type == ShaderType.Vector(4)) "Vec4 or Vec4f" else it.type}"
            )
        }

    private fun builtInInput(property: IrProperty): Expr? =
        property.builtInOrNull(kind)?.let { Variable(Name(it.variable, it.variable), it.type) }

    // outputs

    private fun outputVariables(varyings: IrType, element: IrElement): Map<IrProperty, Expr> {
        if (varyings.isUnit()) return emptyMap()
        val variables = mutableListOf<InterfaceVariable>()
        val fields = interfaceClass(varyings, element).constructorProperties().values
            .filter { it.builtInOrNull(ShaderKind.FRAGMENT) == null }
            .associateWith { property ->
                val type = interfaceType(property)
                val variable = InterfaceVariable(Name("v_" + property.name.asString()), type, null)
                variables += variable
                Variable(variable.name, type)
            }
        outputs = variables
        return fields
    }

    private inner class FragmentSink : Sink() {

        private val color = InterfaceVariable(Name("fragColor"), ShaderType.Vector(4), 0)
            .also { outputs = listOf(it) }

        override fun consume(value: Expr, element: IrExpression) {
            if (value === NoValue) return
            lowering.emit(Assignment(Variable(color.name, color.type), value))
            lowering.emit(Return(null))
        }

    }

    private inner class VertexSink(private val varyings: Map<IrProperty, Expr>) : Sink() {

        override val acceptsExpressions get() = false

        override fun consume(value: Expr, element: IrExpression) {
            val call = element.constructorCallOf("$SHADER.VertexOutput") ?: unsupported(
                element, "main() of a vertex shader has to return VertexOutput(...) directly"
            )
            val (position, varyingsArgument, pointSize) = call.arguments
            val values = lowering.operands(listOfNotNull(position, pointSize))
            val outputs = mutableListOf<Statement>()
            outputs += Assignment(global("gl_Position", ShaderType.Vector(4)), values[0])
            if (pointSize != null) outputs += Assignment(global("gl_PointSize", ShaderType.Float), values[1])
            outputs += varyings(varyingsArgument!!)
            outputs.forEach(lowering::emit)
            lowering.emit(Return(null))
        }

        private fun varyings(argument: IrExpression): List<Statement> {
            if (argument.type.isUnit()) return emptyList()
            val owner = argument.type.classOwner!!
            val call = argument.constructorCallOf(owner.kotlinFqName.asString())
            if (call != null && call.symbol.owner.isPrimary) {
                val arguments = owner.constructorProperties().map { (parameter, property) ->
                    property to call.arguments[parameter.indexInParameters]
                }
                arguments.forEach { (property, value) ->
                    if (value != null && property !in varyings) unsupported(
                        value, "'${property.name}' is provided by the GPU, a vertex shader cannot set it, omit it"
                    )
                }
                if (arguments.all { (property, value) -> value != null || property !in varyings }) {
                    val assigned = arguments.filter { it.second != null }
                    return assigned.map { it.first }.zip(lowering.operands(assigned.map { it.second!! }))
                        .map { (property, value) -> Assignment(varyings.getValue(property), value) }
                }
            }
            val value = lowering.atom(lowering.operands(listOf(argument)).single())
            val struct = value.type as StructType
            return owner.constructorProperties().values.mapIndexedNotNull { index, property ->
                val field = struct.fields[index]
                varyings[property]?.let { Assignment(it, Member(value, field.name, field.type)) }
            }
        }

        private fun global(name: String, type: ShaderType) = Variable(Name(name, name), type)

    }

}

/** Returns the expression if it creates an instance of the class with the given name. */
@OptIn(UnsafeDuringIrConstructionAPI::class)
internal fun IrExpression.constructorCallOf(className: String): IrConstructorCall? =
    (this as? IrConstructorCall)?.takeIf {
        it.symbol.owner.parentAsClass.kotlinFqName.asString() == className
    }

/** Allocates the names of everything but the interface of the shader, which goes first. */
internal fun ShaderProgram.allocateNames(names: NameAllocator, prefix: String = "") {
    structs.forEach { struct ->
        names.allocateGlobal(struct.name, prefix)
        names.allocateFields(struct.fields.map { it.name })
    }
    functions.forEach { names.allocateGlobal(it.name, prefix) }
    functions.forEach(names::allocateLocals)
}

internal enum class GlslVersion(val header: String, val fileSuffix: String) {

    ES_300("#version 300 es", ""),

    CORE_330("#version 330 core", ".330")

}

internal fun GlslShader.print(version: GlslVersion): String = buildString {
    appendLine(version.header)
    if (version == GlslVersion.ES_300 && kind == ShaderKind.FRAGMENT) {
        // there is no default for floats in this stage, and the one for integers is lower
        appendLine("precision highp float;")
        appendLine("precision highp int;")
    }
    appendLine()
    uniforms.forEach {
        val precision = if (it.type == ShaderType.Sampler2D) "highp " else ""
        appendLine("uniform $precision${it.type.glsl} ${it.name.text};")
    }
    if (uniforms.isNotEmpty()) appendLine()
    inputs.forEach { appendLine("${it.qualifiers()}in ${it.type.glsl} ${it.name.text};") }
    if (inputs.isNotEmpty()) appendLine()
    outputs.forEach { appendLine("${it.qualifiers()}out ${it.type.glsl} ${it.name.text};") }
    if (outputs.isNotEmpty()) appendLine()
    append(ShaderPrinter(uniformReference = { it.name.text }).print(program))
}

private fun InterfaceVariable.qualifiers(): String = when {
    location != null -> "layout(location = $location) "
    // integers cannot be interpolated
    type == ShaderType.Int -> "flat "
    else -> ""
}
