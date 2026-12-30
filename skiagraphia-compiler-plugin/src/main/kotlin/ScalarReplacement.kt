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

import org.jetbrains.kotlin.backend.common.IrElementTransformerVoidWithContext
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.backend.common.lower.DeclarationIrBuilder
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.IrStatement
import org.jetbrains.kotlin.ir.builders.IrBlockBuilder
import org.jetbrains.kotlin.ir.builders.irBlock
import org.jetbrains.kotlin.ir.builders.irCall
import org.jetbrains.kotlin.ir.builders.irCallConstructor
import org.jetbrains.kotlin.ir.builders.irComposite
import org.jetbrains.kotlin.ir.builders.irGet
import org.jetbrains.kotlin.ir.builders.irInt
import org.jetbrains.kotlin.ir.builders.irSet
import org.jetbrains.kotlin.ir.builders.irTemporary
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrConstructor
import org.jetbrains.kotlin.ir.declarations.IrDeclarationOrigin
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrPackageFragment
import org.jetbrains.kotlin.ir.declarations.IrParameterKind
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrValueDeclaration
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.declarations.IrVariable
import org.jetbrains.kotlin.ir.declarations.impl.IrVariableImpl
import org.jetbrains.kotlin.ir.expressions.IrBlock
import org.jetbrains.kotlin.ir.expressions.IrCall
import org.jetbrains.kotlin.ir.expressions.IrConst
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.expressions.IrFunctionAccessExpression
import org.jetbrains.kotlin.ir.expressions.IrGetValue
import org.jetbrains.kotlin.ir.expressions.IrSetValue
import org.jetbrains.kotlin.ir.expressions.IrWhen
import org.jetbrains.kotlin.ir.expressions.impl.IrBlockImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrBranchImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrConstImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrWhenImpl
import org.jetbrains.kotlin.ir.symbols.IrSimpleFunctionSymbol
import org.jetbrains.kotlin.ir.symbols.impl.IrVariableSymbolImpl
import org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classFqName
import org.jetbrains.kotlin.ir.types.isMarkedNullable
import org.jetbrains.kotlin.ir.util.deepCopyWithSymbols
import org.jetbrains.kotlin.ir.util.defaultType
import org.jetbrains.kotlin.ir.util.fqNameWhenAvailable
import org.jetbrains.kotlin.ir.util.functions
import org.jetbrains.kotlin.ir.util.isTrueConst
import org.jetbrains.kotlin.ir.util.parentClassOrNull
import org.jetbrains.kotlin.ir.util.primaryConstructor
import org.jetbrains.kotlin.ir.util.properties
import org.jetbrains.kotlin.ir.visitors.IrVisitorVoid
import org.jetbrains.kotlin.ir.visitors.acceptChildrenVoid
import org.jetbrains.kotlin.ir.visitors.acceptVoid
import org.jetbrains.kotlin.name.CallableId
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.Name

/**
 * Replaces local vectors and matrices with a number per component, so that the CPU does not have
 * to allocate them. Only the JVM and Wasm do it on their own.
 *
 * It is allowed because vectors are immutable and have no identity: when a vector is needed as
 * a whole, e.g. to pass it to a function, an equal one is created out of the components.
 * A variable used this way is not replaced, otherwise every such use would create a vector.
 *
 * Components are calculated by the same operations as in the math library, and in the same
 * order, therefore the results are the same to the last bit.
 */
internal fun replaceVectorsWithScalars(module: IrModuleFragment, context: IrPluginContext) {
    val operations = VectorOperations(context)
    val replaceable = findReplaceableVariables(module, operations)
    module.files.forEach { it.transform(ScalarReplacement(context, operations, replaceable), null) }
}

private val IrType.vectorOrMatrix: ShaderType?
    get() = builtInTypeOrNull()?.takeIf { it is ShaderType.Vector || it is ShaderType.Matrix }

private val ShaderType.componentCount: Int
    get() = when (this) {
        is ShaderType.Vector -> size
        is ShaderType.Matrix -> size * size
        else -> 1
    }

/** An operation on components, which stands for a call to the math library. */
private sealed interface Operation {

    /** Lists the components of arguments, a single number is repeated [size] times. */
    class Construct(val size: Int) : Operation

    /** `Mat4f(2f)` */
    class Diagonal(val size: Int) : Operation

    /** A swizzle, a single component, or a column. */
    class Select(val indices: List<Int>) : Operation

    /** Calls the scalar [function] for each component, numbers are used for all of them. */
    class ComponentWise(val function: IrSimpleFunctionSymbol) : Operation

    object Dot : Operation
    object Length : Operation
    object Distance : Operation
    object Normalize : Operation
    object Cross : Operation
    object Reflect : Operation
    object MatrixTimesVector : Operation

}

/** Operations on numbers of the [type], which is either `Float` or `Double`. */
private class Arithmetic(private val context: IrPluginContext, scalar: IrClass) {

    val type: IrType = scalar.defaultType

    private val functions = scalar.functions.toList()

    private fun operator(name: String, parameters: Int) = functions.first {
        it.name.asString() == name && it.parameters.size == parameters &&
                it.parameters.all { parameter -> parameter.type == type }
    }.symbol

    val plus = operator("plus", 2)
    val minus = operator("minus", 2)
    val times = operator("times", 2)
    val div = operator("div", 2)

    val binaryOperators = mapOf("plus" to plus, "minus" to minus, "times" to times, "div" to div)

    val unaryMinus = operator("unaryMinus", 1)

    val toFloat = functions.first { it.name.asString() == "toFloat" }.symbol
    val toDouble = functions.first { it.name.asString() == "toDouble" }.symbol

    val sqrt by lazy { function("sqrt", 1)!! }

    private val mathFunctions = mutableMapOf<Pair<String, Int>, IrSimpleFunctionSymbol?>()

    /** The function which the one of the math library, having the same name, calls for every component. */
    fun function(name: String, parameters: Int): IrSimpleFunctionSymbol? =
        mathFunctions.getOrPut(name to parameters) {
            listOf(MATH, "kotlin.math").firstNotNullOfOrNull { packageName ->
                context.finderForBuiltins().findFunctions(
                    CallableId(FqName(packageName), Name.identifier(name))
                ).firstOrNull { symbol ->
                    val function = symbol.owner
                    function.parameters.size == parameters && function.returnType == type &&
                            function.parameters.all { it.kind == IrParameterKind.Regular && it.type == type }
                }
            }
        }

}

private class VectorOperations(context: IrPluginContext) {

    private val floats = Arithmetic(context, context.irBuiltIns.floatClass.owner)
    private val doubles = Arithmetic(context, context.irBuiltIns.doubleClass.owner)

    fun arithmetic(type: IrType): Arithmetic = if (type.consistsOfDoubles) doubles else floats

    private val operations = mutableMapOf<IrFunction, Operation?>()

    fun operationOrNull(expression: IrExpression): Operation? {
        val call = expression as? IrFunctionAccessExpression ?: return null
        val function = call.symbol.owner
        if (function.name.asString() == "get") return column(call, function)
        return operations.getOrPut(function) { find(function) }
    }

    /** `v[1]` or `m[1]`, when the index is known. */
    private fun column(call: IrFunctionAccessExpression, function: IrFunction): Operation? {
        val type = function.vectorClassOrNull() ?: return null
        val index = (call.arguments.getOrNull(1) as? IrConst)?.value as? Int ?: return null
        val size = if (type is ShaderType.Matrix) type.size else 1
        return if (index !in 0 until type.componentCount / size) null
        else Operation.Select(List(size) { index * size + it })
    }

    private fun IrFunction.vectorClassOrNull(): ShaderType? =
        parentClassOrNull?.let { parameters.firstOrNull()?.type?.vectorOrMatrix }

    private fun find(function: IrFunction): Operation? {
        val name = function.name.asString()
        if (function is IrConstructor) {
            return construct(function.returnType.vectorOrMatrix ?: return null, function)
        }
        val packageName = (function.parentClassOrNull?.parent ?: function.parent) as? IrPackageFragment
        if (packageName?.packageFqName?.asString() != MATH) return null
        val property = (function as? IrSimpleFunction)?.correspondingPropertySymbol?.owner
        if (property != null) return select(property.name.asString(), function)
        val types = function.parameters.map { it.type.builtInTypeOrNull() ?: return null }
        val result = function.returnType.builtInTypeOrNull() ?: return null
        val vectors = types.filter { it != ShaderType.Float }
        val arithmetic = arithmetic(function.parameters.firstOrNull()?.type ?: return null)
        return when {
            name in factories -> construct(result, function)
            vectors.isEmpty() -> null
            name in conversions -> Operation.ComponentWise(
                if (function.returnType.consistsOfDoubles) arithmetic.toDouble else arithmetic.toFloat
            )
            name == "dot" -> Operation.Dot
            name == "length" -> Operation.Length
            name == "distance" -> Operation.Distance
            name == "normalize" -> Operation.Normalize
            name == "cross" -> Operation.Cross
            name == "reflect" -> Operation.Reflect
            name == "times" && types[0] is ShaderType.Matrix && types[1] is ShaderType.Vector ->
                Operation.MatrixTimesVector
            // the rest works on every component separately
            vectors.any { it != result } -> null
            name == "times" && vectors.size == 2 && result is ShaderType.Matrix -> null
            name == "unaryMinus" -> Operation.ComponentWise(arithmetic.unaryMinus)
            types.size == 2 && name in arithmetic.binaryOperators ->
                Operation.ComponentWise(arithmetic.binaryOperators.getValue(name))
            result is ShaderType.Matrix -> null
            else -> arithmetic.function(name, types.size)?.let { Operation.ComponentWise(it) }
        }
    }

    private fun construct(type: ShaderType, function: IrFunction): Operation? {
        val types = function.parameters.map { it.type.builtInTypeOrNull() ?: return null }
        return when {
            types.singleOrNull() == ShaderType.Float ->
                if (type is ShaderType.Matrix) Operation.Diagonal(type.size) else Operation.Construct(type.componentCount)
            types.sumOf { it.componentCount } == type.componentCount -> Operation.Construct(type.componentCount)
            else -> null // a matrix out of a one of a different size
        }
    }

    private fun select(name: String, function: IrFunction): Operation? {
        val type = function.parameters.singleOrNull()?.type?.vectorOrMatrix as? ShaderType.Vector ?: return null
        val names = componentNames.firstOrNull { names -> name.all { it in names } } ?: return null
        return Operation.Select(name.map { names.indexOf(it) }.onEach { if (it >= type.size) return null })
    }

    private companion object {
        val factories = setOf("vec2", "vec3", "vec4", "mat3", "mat4").flatMapTo(mutableSetOf()) { listOf(it, "${it}f") }
        val conversions = setOf("Vec2", "Vec3", "Vec4", "Mat3", "Mat4")
            .flatMapTo(mutableSetOf()) { listOf("to$it", "to${it}f") }
        val componentNames = listOf("xyzw", "rgba", "stpq")
    }

}

/**
 * Finds the variables which are used only through their components, that is, by [Operation]s and
 * by assignments to other variables of this kind.
 */
private fun findReplaceableVariables(module: IrModuleFragment, operations: VectorOperations): Set<IrVariable> {
    val candidates = mutableSetOf<IrVariable>()
    module.acceptVoid(object : IrVisitorVoid() {
        override fun visitElement(element: IrElement) = element.acceptChildrenVoid(this)
        override fun visitVariable(declaration: IrVariable) {
            if (declaration.type.vectorOrMatrix != null &&
                declaration.initializer != null &&
                declaration.origin in replaceableOrigins
            ) candidates += declaration
            super.visitVariable(declaration)
        }
    })
    // when a variable is dropped, the ones assigned to it are used as a whole, so it has to be repeated
    do {
        val sizeBefore = candidates.size
        module.acceptVoid(WholeUseVisitor(operations, candidates))
    } while (candidates.size != sizeBefore)
    return candidates
}

// a loop variable is among the others, because only the backend recognizes the shape of a loop
private val replaceableOrigins = setOf(
    IrDeclarationOrigin.DEFINED,
    IrDeclarationOrigin.IR_TEMPORARY_VARIABLE
)

/** Removes variables used as a whole from [candidates]. */
private class WholeUseVisitor(
    private val operations: VectorOperations,
    private val candidates: MutableSet<IrVariable>
) : IrVisitorVoid() {

    override fun visitElement(element: IrElement) = element.acceptChildrenVoid(this)

    override fun visitGetValue(expression: IrGetValue) {
        candidates.remove(expression.symbol.owner)
    }

    override fun visitVariable(declaration: IrVariable) {
        visitValue(declaration, declaration.initializer)
    }

    override fun visitSetValue(expression: IrSetValue) {
        visitValue(expression.symbol.owner, expression.value)
    }

    private fun visitValue(variable: IrValueDeclaration, value: IrExpression?) {
        if (variable in candidates) visitComponents(value!!) else value?.acceptVoid(this)
    }

    override fun visitFunctionAccess(expression: IrFunctionAccessExpression) {
        if (operations.operationOrNull(expression) == null) super.visitFunctionAccess(expression)
        else expression.arguments.filterNotNull().forEach(::visitComponents)
    }

    private fun visitComponents(expression: IrExpression) {
        when {
            expression is IrGetValue -> {}
            expression is IrWhen && expression.hasComponents -> expression.branches.forEach {
                it.condition.acceptVoid(this)
                visitComponents(it.result)
            }
            expression is IrBlock && expression.hasComponents -> {
                expression.statements.dropLast(1).forEach { it.acceptVoid(this) }
                visitComponents(expression.statements.last() as IrExpression)
            }
            else -> expression.acceptVoid(this)
        }
    }

}

/** Whether the result of every branch can be split into components. */
private val IrWhen.hasComponents: Boolean
    get() = type.vectorOrMatrix != null
            && branches.lastOrNull()?.condition?.isTrueConst() == true
            && branches.all { it.result.type.vectorOrMatrix == type.vectorOrMatrix }

private val IrBlock.hasComponents: Boolean
    get() = this::class == IrBlockImpl::class
            && type.vectorOrMatrix != null
            && (statements.lastOrNull() as? IrExpression)?.type?.vectorOrMatrix == type.vectorOrMatrix

/** A constant, or an immutable value, which can be read many times and at any moment. */
private typealias Atom = IrExpression

private class ScalarReplacement(
    private val context: IrPluginContext,
    private val operations: VectorOperations,
    private val replaceable: Set<IrVariable>
) : IrElementTransformerVoidWithContext() {

    private val components = mutableMapOf<IrValueDeclaration, List<IrVariable>>()

    private fun builder(element: IrElement) = DeclarationIrBuilder(
        context, currentScope!!.scope.scopeOwnerSymbol, element.startOffset, element.endOffset
    )

    override fun visitVariable(declaration: IrVariable): IrStatement {
        if (declaration !in replaceable) return super.visitVariable(declaration)
        return builder(declaration).irComposite(resultType = context.irBuiltIns.unitType) {
            val values = split(declaration.initializer!!)
            components[declaration] = values.mapIndexed { index, value ->
                // the origin has to stay, because the JVM backend omits the initial value 0f of a mutable
                // temporary variable captured by an inlined lambda
                IrVariableImpl(
                    startOffset, endOffset, declaration.origin, IrVariableSymbolImpl(),
                    Name.identifier("${declaration.name.asStringStripSpecialMarkers()}_$index"),
                    value.type, isVar = declaration.isVar, isConst = false, isLateinit = false
                ).apply {
                    parent = declaration.parent
                    initializer = value
                    +this
                }
            }
        }
    }

    override fun visitSetValue(expression: IrSetValue): IrExpression {
        val variable = expression.symbol.owner
        if (variable !in replaceable) return super.visitSetValue(expression)
        return builder(expression).irBlock(resultType = context.irBuiltIns.unitType) {
            val values = split(expression.value)
            components.getValue(variable).forEachIndexed { index, component -> +irSet(component.symbol, values[index]) }
        }
    }

    override fun visitFunctionAccess(expression: IrFunctionAccessExpression): IrExpression {
        if (!isWorthReplacing(expression)) return super.visitFunctionAccess(expression)
        val type = expression.type.vectorOrMatrix
        return builder(expression).irBlock(resultType = expression.type) {
            val values = split(expression)
            +if (type == null) values.single() else whole(expression.type, values)
        }
    }

    /** The code stays as it is when there would be no fewer vectors. */
    private fun isWorthReplacing(expression: IrFunctionAccessExpression): Boolean {
        if (operations.operationOrNull(expression) == null) return false
        return expression.arguments.any {
            it != null && it.type.vectorOrMatrix != null && when (it) {
                is IrGetValue -> it.symbol.owner in replaceable
                is IrFunctionAccessExpression -> operations.operationOrNull(it) != null
                is IrWhen -> it.hasComponents
                is IrBlock -> it.hasComponents
                else -> false
            }
        }
    }

    private fun IrBlockBuilder.whole(type: IrType, values: List<Atom>): IrExpression {
        val constructor = type.classOwner!!.primaryConstructor!!
        val parts = constructor.parameters
        val size = values.size / parts.size
        return irCallConstructor(constructor.symbol, emptyList()).apply {
            parts.forEachIndexed { index, parameter ->
                arguments[index] = if (size == 1) values[index]
                else whole(parameter.type, values.subList(index * size, (index + 1) * size))
            }
        }
    }

    /** Evaluates the [expression] and returns its components, just one if it is a number. */
    private fun IrBlockBuilder.split(expression: IrExpression): List<Atom> {
        val type = expression.type.vectorOrMatrix
        val operation = operations.operationOrNull(expression)
        return when {
            operation != null -> calculate(operation, expression as IrFunctionAccessExpression)
            type == null -> listOf(atom(expression.transform(this@ScalarReplacement, null)))
            expression is IrGetValue && expression.symbol.owner in replaceable ->
                // a mutable one can change before the value is used
                components.getValue(expression.symbol.owner).map { atom(irGet(it)) }
            expression is IrWhen && expression.hasComponents -> split(expression, type.componentCount, operations.arithmetic(expression.type))
            expression is IrBlock && expression.hasComponents -> {
                expression.statements.dropLast(1).forEach { +(it.transform(this@ScalarReplacement, null) as IrStatement) }
                split(expression.statements.last() as IrExpression)
            }
            else -> {
                val vector = expression.transform(this@ScalarReplacement, null)
                val source = (vector as? IrGetValue)?.symbol?.owner?.takeIf { it.isImmutable } ?: irTemporary(vector)
                read({ irGet(source) }, vector.type)
            }
        }
    }

    private fun IrBlockBuilder.split(expression: IrWhen, count: Int, arithmetic: Arithmetic): List<Atom> {
        val results = List(count) {
            // the initial value is never used, but not every backend accepts a variable without it
            irTemporary(constant(0, arithmetic), nameHint = "when_$it", isMutable = true)
        }
        +IrWhenImpl(startOffset, endOffset, context.irBuiltIns.unitType, expression.origin).apply {
            expression.branches.mapTo(branches) { branch ->
                IrBranchImpl(
                    branch.startOffset, branch.endOffset,
                    branch.condition.transform(this@ScalarReplacement, null),
                    this@split.irBlock(resultType = context.irBuiltIns.unitType) {
                        val values = split(branch.result)
                        results.forEachIndexed { index, result -> +irSet(result.symbol, values[index]) }
                    }
                )
            }
        }
        return results.map { atom(irGet(it)) }
    }

    /** Reads all the components of an object. */
    private fun IrBlockBuilder.read(source: () -> IrExpression, type: IrType): List<Atom> {
        val shaderType = type.vectorOrMatrix!!
        val owner = type.classOwner!!
        if (shaderType is ShaderType.Matrix) {
            val get = owner.functions.first { it.name.asString() == "get" }
            return List(shaderType.size) { index ->
                val column = irTemporary(irCall(get).apply {
                    arguments[0] = source()
                    arguments[1] = irInt(index)
                })
                read({ irGet(column) }, get.returnType)
            }.flatten()
        }
        return "xyzw".take(shaderType.componentCount).map { name ->
            val getter = owner.properties.first { it.name.asString() == name.toString() }.getter!!
            atom(irCall(getter).apply { arguments[0] = source() })
        }
    }

    private val IrValueDeclaration.isImmutable: Boolean
        get() = when (this) {
            is IrVariable -> !isVar
            is IrValueParameter -> !isAssignable
            else -> false
        }

    private fun IrBlockBuilder.atom(expression: IrExpression): Atom =
        if (expression is IrConst || (expression is IrGetValue && expression.symbol.owner.isImmutable)) expression
        else irGet(irTemporary(expression))

    private fun IrBlockBuilder.constant(value: Int, arithmetic: Arithmetic): Atom =
        if (arithmetic.type.consistsOfDoubles) IrConstImpl.double(startOffset, endOffset, arithmetic.type, value.toDouble())
        else IrConstImpl.float(startOffset, endOffset, arithmetic.type, value.toFloat())

    private fun IrBlockBuilder.call(function: IrSimpleFunctionSymbol, vararg values: Atom): Atom =
        atom(irCall(function, function.owner.returnType).apply {
            // an element of the tree can have only one parent
            values.forEachIndexed { index, value -> arguments[index] = value.deepCopyWithSymbols() }
        })

    private fun IrBlockBuilder.calculate(operation: Operation, call: IrFunctionAccessExpression): List<Atom> {
        val values = call.arguments.mapIndexed { index, argument ->
            // the only other argument is the index of a column
            if (operation is Operation.Select && index > 0) emptyList() else split(argument!!)
        }
        val a = values[0]
        val b = values.getOrElse(1) { emptyList() }
        val arithmetic = operations.arithmetic(call.arguments[0]!!.type)
        return when (operation) {
            is Operation.Construct -> values.flatten().let { all ->
                if (all.size == 1) List(operation.size) { all[0].deepCopyWithSymbols() } else all
            }
            is Operation.Diagonal -> List(operation.size * operation.size) {
                if (it % (operation.size + 1) == 0) a[0].deepCopyWithSymbols() else constant(0, arithmetic)
            }
            is Operation.Select -> operation.indices.map { a[it].deepCopyWithSymbols() }
            is Operation.ComponentWise -> List(values.maxOf { it.size }) { index ->
                call(operation.function, *Array(values.size) { values[it].let { value -> value.getOrNull(index) ?: value[0] } })
            }
            Operation.Dot -> listOf(dot(a, b, arithmetic))
            Operation.Length -> listOf(length(a, arithmetic))
            Operation.Distance -> listOf(length(a.zip(b) { l, r -> call(arithmetic.minus, l, r) }, arithmetic))
            Operation.Normalize -> length(a, arithmetic).let { length -> a.map { call(arithmetic.div, it, length) } }
            Operation.Cross -> listOf(1 to 2, 2 to 0, 0 to 1).map { (i, j) ->
                call(arithmetic.minus, call(arithmetic.times, a[i], b[j]), call(arithmetic.times, b[i], a[j]))
            }
            Operation.Reflect -> {
                val factor = call(arithmetic.times, constant(2, arithmetic), dot(b, a, arithmetic))
                a.zip(b) { i, n -> call(arithmetic.minus, i, call(arithmetic.times, factor, n)) }
            }
            Operation.MatrixTimesVector -> List(b.size) { row ->
                b.mapIndexed { column, value -> call(arithmetic.times, a[column * b.size + row], value) }
                    .reduce { sum, value -> call(arithmetic.plus, sum, value) }
            }
        }
    }

    private fun IrBlockBuilder.dot(a: List<Atom>, b: List<Atom>, arithmetic: Arithmetic): Atom =
        a.zip(b) { l, r -> call(arithmetic.times, l, r) }.reduce { sum, value -> call(arithmetic.plus, sum, value) }

    private fun IrBlockBuilder.length(a: List<Atom>, arithmetic: Arithmetic): Atom =
        call(arithmetic.sqrt, dot(a, a, arithmetic))

}
