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

import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.IrStatement
import org.jetbrains.kotlin.ir.declarations.IrAnonymousInitializer
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrConstructor
import org.jetbrains.kotlin.ir.declarations.IrDeclarationOrigin
import org.jetbrains.kotlin.ir.declarations.IrFile
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrParameterKind
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrValueDeclaration
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.declarations.IrVariable
import org.jetbrains.kotlin.ir.expressions.IrBlock
import org.jetbrains.kotlin.ir.expressions.IrBlockBody
import org.jetbrains.kotlin.ir.expressions.IrBranch
import org.jetbrains.kotlin.ir.expressions.IrBreak
import org.jetbrains.kotlin.ir.expressions.IrBreakContinue
import org.jetbrains.kotlin.ir.expressions.IrCall
import org.jetbrains.kotlin.ir.expressions.IrConst
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.expressions.IrContainerExpression
import org.jetbrains.kotlin.ir.expressions.IrDoWhileLoop
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.expressions.IrExpressionBody
import org.jetbrains.kotlin.ir.expressions.IrFunctionAccessExpression
import org.jetbrains.kotlin.ir.expressions.IrFunctionExpression
import org.jetbrains.kotlin.ir.expressions.IrGetObjectValue
import org.jetbrains.kotlin.ir.expressions.IrGetValue
import org.jetbrains.kotlin.ir.expressions.IrLoop
import org.jetbrains.kotlin.ir.expressions.IrReturn
import org.jetbrains.kotlin.ir.expressions.IrSetField
import org.jetbrains.kotlin.ir.expressions.IrSetValue
import org.jetbrains.kotlin.ir.expressions.IrStatementOrigin
import org.jetbrains.kotlin.ir.expressions.IrStringConcatenation
import org.jetbrains.kotlin.ir.expressions.IrThrow
import org.jetbrains.kotlin.ir.expressions.IrTry
import org.jetbrains.kotlin.ir.expressions.IrTypeOperator
import org.jetbrains.kotlin.ir.expressions.IrTypeOperatorCall
import org.jetbrains.kotlin.ir.expressions.IrWhen
import org.jetbrains.kotlin.ir.expressions.IrWhileLoop
import org.jetbrains.kotlin.ir.symbols.IrReturnTargetSymbol
import org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classFqName
import org.jetbrains.kotlin.ir.types.isMarkedNullable
import org.jetbrains.kotlin.ir.types.isNothing
import org.jetbrains.kotlin.ir.types.isUnit
import org.jetbrains.kotlin.ir.util.fileOrNull
import org.jetbrains.kotlin.ir.util.functions
import org.jetbrains.kotlin.ir.util.isAnonymousObject
import org.jetbrains.kotlin.ir.util.isFunction
import org.jetbrains.kotlin.ir.util.isObject
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.util.overrides
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.ir.util.parentClassOrNull
import org.jetbrains.kotlin.ir.util.primaryConstructor
import org.jetbrains.kotlin.ir.util.properties
import org.jetbrains.kotlin.ir.util.resolveFakeOverride
import org.jetbrains.kotlin.ir.visitors.IrVisitorVoid
import org.jetbrains.kotlin.ir.visitors.acceptChildrenVoid
import org.jetbrains.kotlin.name.Name as KotlinName

/** What a Kotlin value is in the shader. */
internal sealed interface Binding {

    class Value(val expression: Expr) : Binding

    /** `this` of the shader class, it does not exist in the shader. */
    data object Shader : Binding

    /** The receiver giving access to the API of Filament, it does not exist in the shader. */
    data object Context : Binding

    /** `inputs` of `materialVertex()`, which are the `material` parameter in the shader. */
    class VertexInputs(val material: Variable) : Binding

    /** An instance of a class whose properties are separate global variables of the shader. */
    class Interface(val owner: IrClass, val fields: Map<IrProperty, Expr>) : Binding

    /** A lambda, to be inlined wherever it is called. */
    class Lambda(
        val function: IrFunction,
        val environment: Map<IrValueDeclaration, Binding>
    ) : Binding

    /** Declared by a statement with an error, which was reported already. */
    data object Broken : Binding

}

/** What to do with the value of an expression. */
internal abstract class Sink {

    /** Whether the value can be an arbitrary expression, unlike the result of a material. */
    open val acceptsExpressions: Boolean get() = true

    abstract fun consume(value: Expr, element: IrExpression)

    data object Ignore : Sink() {
        override fun consume(value: Expr, element: IrExpression) = Unit
    }

}

/**
 * Translates the bodies of functions, starting with an entry point and following the calls.
 *
 * The translation is direct: one GLSL statement per Kotlin statement. Only where Kotlin has a
 * statement inside an expression, this statement is moved in front of the one it is a part of,
 * preceded by everything what Kotlin evaluates before it.
 */
@OptIn(UnsafeDuringIrConstructionAPI::class)
internal class ShaderLowering(
    private val shaderClass: IrClass,
    private val uniforms: Map<IrProperty, Uniform>,
    private val diagnostics: Diagnostics,
    val isFilament: Boolean,
    val isFragment: Boolean
) {

    /** In an order such that whatever is called precedes the caller. */
    private val functions = mutableListOf<Function>()

    private val structs = mutableListOf<StructType>()

    /** The interface between the stages consists of classes as well, but rarely needs structures. */
    val program: ShaderProgram get() = ShaderProgram(structs.usedBy(functions), functions)

    /** The functions of Filament which are called, e.g. `getUV0`. */
    val materialApi = mutableMapOf<String, Pair<IrFile, IrElement>>()

    fun usesMaterialApi(name: String, file: IrFile, element: IrElement) {
        if (name !in materialApi) materialApi[name] = file to element
    }

    val support = SupportFunctions(functions::add)

    private val intrinsics = Intrinsics(this)

    private val functionByDeclaration = mutableMapOf<Any, Function>()

    private val inProgress = mutableSetOf<Any>()

    private val structByClass = mutableMapOf<IrClass, StructType>()

    private var environment: MutableMap<IrValueDeclaration, Binding> = mutableMapOf()

    private var frame = Frame(checkNotNull(shaderClass.fileOrNull), shaderClass)

    /** The state of the function being translated. */
    private class Frame(var file: IrFile, val declaration: IrElement) {
        var statements = mutableListOf<Statement>()
        val returns = mutableMapOf<IrReturnTargetSymbol, ReturnHandler>()
        val loops = mutableListOf<Any>()
        var discards = false
    }

    private sealed interface ReturnHandler {

        /** Leaves the function of the shader. */
        class Exit(val sink: Sink) : ReturnHandler

        /** Leaves an inlined function, so only as its last statement. */
        class Inlined(val sink: Sink) : ReturnHandler

        /** Leaves a lambda called in a loop, which continues it. */
        class Iteration(val loop: Any) : ReturnHandler

    }

    // functions

    /**
     * Translates an entry point.
     *
     * @param bindings what the parameters are, including the receivers.
     * @param prologue the statements to put before the body.
     * @param sink creates the consumer of the result.
     */
    fun entryPoint(
        declaration: IrFunction,
        function: Function,
        bindings: Map<IrValueParameter, Binding>,
        prologue: List<Statement> = emptyList(),
        sink: Sink
    ) {
        define(function, declaration, bindings, prologue, sink)
    }

    /** Translates a function which overrides one of the API, to be called by an entry point. */
    fun function(
        declaration: IrFunction,
        bindings: Map<IrValueParameter, Binding>
    ): Function {
        val function = Function(Name(declaration.name.asString()), emptyList(), typeOf(declaration.returnType, declaration))
        define(function, declaration, bindings, emptyList(), returnSink)
        return function
    }

    private val returnSink = object : Sink() {
        override fun consume(value: Expr, element: IrExpression) {
            if (value !== NoValue) emit(Return(value))
        }
    }

    private fun define(
        function: Function,
        declaration: IrFunction,
        bindings: Map<IrValueParameter, Binding>,
        prologue: List<Statement>,
        sink: Sink
    ) = define(function, declaration, checkNotNull(declaration.fileOrNull)) {
        environment += bindings
        prologue.forEach(::emit)
        frame.returns[declaration.symbol] = ReturnHandler.Exit(sink)
        body(declaration, sink = Sink.Ignore, tail = false)
    }

    private fun define(
        function: Function,
        declaration: IrElement,
        file: IrFile,
        content: () -> Unit
    ) {
        val callerFrame = frame
        val callerEnvironment = environment
        frame = Frame(file, declaration)
        environment = mutableMapOf()
        try {
            guarded(declaration, content)
            function.body = frame.statements.withoutTrailingReturn()
            function.discards = frame.discards
            functions += function
        } finally {
            frame = callerFrame
            environment = callerEnvironment
        }
    }

    private fun List<Statement>.withoutTrailingReturn(): List<Statement> =
        if ((lastOrNull() as? Return)?.value == null && lastOrNull() is Return) dropLast(1) else this

    private fun body(declaration: IrFunction, sink: Sink, tail: Boolean) {
        when (val body = declaration.body) {
            is IrBlockBody -> block(body.statements, sink, tail)
            is IrExpressionBody -> guarded(body.expression) { into(body.expression, sink, tail) }
            else -> unsupported(declaration, "'${declaration.name}' has no body to translate")
        }
    }

    /** Reports what is wrong with the [element] and carries on, to find all the errors at once. */
    private inline fun guarded(element: IrElement, action: () -> Unit) {
        try {
            action()
        } catch (e: UnsupportedKotlinException) {
            report(e, element)
        } catch (_: AlreadyReportedException) {
            // nothing to add
        }
    }

    private fun report(e: UnsupportedKotlinException, statement: IrElement) {
        diagnostics.error(
            e.message!!, frame.file, e.element,
            fallback = statement.takeIf { it.startOffset >= 0 } ?: frame.declaration
        )
    }

    fun error(element: IrElement, message: String) {
        diagnostics.error(message, frame.file, element, fallback = frame.declaration)
    }

    // statements

    fun emit(statement: Statement) {
        if (statement === Discard) frame.discards = true
        frame.statements += statement
    }

    private inline fun <T> buffered(action: () -> T): Pair<List<Statement>, T> {
        val outer = frame.statements
        val buffer = mutableListOf<Statement>()
        frame.statements = buffer
        try {
            val result = action()
            return buffer to result
        } finally {
            frame.statements = outer
        }
    }

    private fun block(statements: List<IrStatement>, sink: Sink, tail: Boolean) {
        statements.forEachIndexed { index, statement ->
            guarded(statement) {
                if (index == statements.lastIndex) statement(statement, sink, tail)
                else statement(statement, Sink.Ignore, tail = false)
            }
        }
    }

    private fun statement(statement: IrStatement, sink: Sink, tail: Boolean) {
        when (statement) {
            is IrVariable -> variable(statement)
            is IrExpression -> into(statement, sink, tail)
            // translated once it is called
            is IrSimpleFunction -> {}
            is IrClass -> unsupported(statement, "A class cannot be declared inside a function of a shader, move it to the top level")
            else -> unsupported(statement, "This declaration has no counterpart in a shader")
        }
    }

    private fun variable(declaration: IrVariable) {
        environment[declaration] = Binding.Broken
        if (declaration.isLateinit) unsupported(declaration, "'lateinit' is not supported in a shader")
        val initializer = declaration.initializer
        if (initializer is IrFunctionExpression) {
            unsupported(initializer, "A lambda can only be passed to an inline function, use a local or private function instead")
        }
        val type = typeOf(declaration.type, declaration)
        val variable = Variable(
            Name(declaration.name.readable),
            type,
            // a value without an initializer is assigned later
            mutable = declaration.isVar || initializer == null
        )
        if (initializer == null) {
            emit(Declaration(variable, null))
        } else {
            if (type == ShaderType.Sampler2D) {
                unsupported(declaration, "GLSL has no variables of the sampler type, use the uniform directly")
            }
            if (type == ShaderType.Void) {
                into(initializer, Sink.Ignore, tail = false)
                return
            }
            if (declaration.isTemporary && isPlain(initializer)) {
                val value = expression(initializer)
                if (value.isAtom && !value.isVolatile) {
                    environment[declaration] = Binding.Value(value)
                    return
                }
                emit(Declaration(variable, value))
            } else {
                declare(variable, initializer)
            }
        }
        environment[declaration] = Binding.Value(variable)
    }

    private val IrVariable.isTemporary get() = !isVar && origin != IrDeclarationOrigin.DEFINED

    /** Emits a declaration of the [variable] having the value of the [initializer]. */
    private fun declare(variable: Variable, initializer: IrExpression) {
        if (isPlain(initializer)) {
            emit(Declaration(variable, expression(initializer)))
        } else {
            declare(variable) { into(initializer, it, tail = false) }
        }
    }

    private fun declare(variable: Variable, assign: (Sink) -> Unit) {
        val index = frame.statements.size
        emit(Declaration(variable, null))
        assign(AssignmentSink(variable))
        // merge the declaration with the assignment, if there is just one
        val last = frame.statements.last()
        val isLastTheOnlyUse = last is Assignment && last.target === variable &&
                frame.statements.subList(index + 1, frame.statements.size - 1)
                    .none { it.assigns(variable) }
        if (isLastTheOnlyUse) {
            frame.statements.removeAt(index)
            frame.statements[frame.statements.lastIndex] = Declaration(variable, last.value)
        }
    }

    private fun Statement.assigns(variable: Variable): Boolean = when (this) {
        is Assignment -> target === variable
        is Conditional -> then.any { it.assigns(variable) } || otherwise.any { it.assigns(variable) }
        is Counting -> body.any { it.assigns(variable) }
        is While -> body.any { it.assigns(variable) }
        is DoWhile -> body.any { it.assigns(variable) }
        is Declaration, is Evaluation, is Return, Break, Continue, Discard -> false
    }

    private inner class AssignmentSink(private val variable: Variable) : Sink() {
        override fun consume(value: Expr, element: IrExpression) {
            if (value !== NoValue) emit(Assignment(variable, value))
        }
    }

    /**
     * Translates the [expression] into statements, handing over its value to the [sink].
     *
     * @param tail whether nothing follows it in the function being inlined, so that a return is
     *   the same as passing the value to the [sink].
     */
    private fun into(expression: IrExpression, sink: Sink, tail: Boolean) {
        when (expression) {
            is IrReturn -> returned(expression, tail)
            is IrBlock if expression.origin == IrStatementOrigin.FOR_LOOP -> forLoop(expression)
            is IrBlock if sink === Sink.Ignore && expression.isPostfix -> postfix(expression)
            is IrContainerExpression -> block(expression.statements, sink, tail)
            is IrWhen -> conditional(expression, sink, tail)
            is IrTypeOperatorCall if expression.operator == IrTypeOperator.IMPLICIT_COERCION_TO_UNIT ->
                into(expression.argument, Sink.Ignore, tail)
            is IrTypeOperatorCall if expression.isNoOp -> into(expression.argument, sink, tail)
            is IrWhileLoop -> whileLoop(expression)
            is IrDoWhileLoop -> doWhileLoop(expression)
            is IrBreakContinue -> jump(expression)
            is IrSetValue -> assignment(expression)
            is IrCall if isInlined(expression) -> inline(expression, sink)
            else -> sink.consume(
                if (sink.acceptsExpressions) expression(expression) else NoValue,
                expression
            )
        }
    }

    private fun assignment(assignment: IrSetValue) {
        val declaration = assignment.symbol.owner
        val variable = (binding(declaration, assignment) as? Binding.Value)?.expression as? Variable
            ?: unsupported(assignment, "'${declaration.name}' cannot be assigned in a shader")
        if (isPlain(assignment.value)) emit(Assignment(variable, expression(assignment.value)))
        else into(assignment.value, AssignmentSink(variable), tail = false)
    }

    private val IrBlock.isPostfix
        get() = (origin == IrStatementOrigin.POSTFIX_INCR || origin == IrStatementOrigin.POSTFIX_DECR)
                && (statements.first() as? IrVariable)?.initializer is IrGetValue

    /** `x++` as a statement, so the previous value does not have to be stored. */
    private fun postfix(block: IrBlock) {
        val previous = block.statements.first() as IrVariable
        environment[previous] = binding((previous.initializer as IrGetValue).symbol.owner, block)
        into(block.statements[1] as IrExpression, Sink.Ignore, tail = false)
    }

    private fun returned(expression: IrReturn, tail: Boolean) {
        when (val handler = frame.returns[expression.returnTargetSymbol]) {
            is ReturnHandler.Exit -> if (expression.value.type.isUnit()) {
                into(expression.value, Sink.Ignore, tail = false)
                emit(Return(null))
            } else {
                into(expression.value, handler.sink, tail = false)
            }
            is ReturnHandler.Inlined -> {
                if (!tail) unsupported(
                    expression,
                    "An early return from an inlined function is not supported in a shader, use if-else to make it the last expression"
                )
                into(expression.value, handler.sink, tail = true)
            }
            is ReturnHandler.Iteration -> {
                if (frame.loops.lastOrNull() !== handler.loop) unsupported(
                    expression,
                    "GLSL cannot leave a lambda from inside a nested loop"
                )
                into(expression.value, Sink.Ignore, tail = false)
                if (!tail) emit(Continue)
            }
            null -> unsupported(expression, "GLSL cannot return from an enclosing function")
        }
    }

    // branches

    private val IrWhen.isLogical
        get() = origin == IrStatementOrigin.ANDAND || origin == IrStatementOrigin.OROR

    private val IrBranch.isElse get() = (condition as? IrConst)?.value == true

    /** The branches with the last one being unconditional, provided that `when` is exhaustive. */
    private fun IrWhen.normalizedBranches(): List<Pair<IrExpression?, IrExpression>> {
        val all = branches.takeWhile { !it.isElse }.map { it.condition to it.result }
        val otherwise = branches.firstOrNull { it.isElse }?.result
        return when {
            otherwise == null -> all
            // added by the compiler when all the cases are covered
            otherwise is IrCall && otherwise.symbol.owner.name.asString().endsWith("oWhenBranchMatchedException")
                    && all.isNotEmpty() -> all.dropLast(1) + (null to all.last().second)
            else -> all + (null to otherwise)
        }
    }

    private fun conditional(expression: IrWhen, sink: Sink, tail: Boolean) {
        if (expression.isLogical || (sink.acceptsExpressions && sink !== Sink.Ignore && isPlain(expression))) {
            sink.consume(expression(expression), expression)
        } else {
            branches(expression.normalizedBranches(), sink, tail)
        }
    }

    private fun branches(
        branches: List<Pair<IrExpression?, IrExpression>>,
        sink: Sink,
        tail: Boolean
    ) {
        val (condition, result) = branches.firstOrNull() ?: return
        if (condition == null) {
            guarded(result) { into(result, sink, tail) }
        } else {
            // even if the condition is broken, the errors in the branches are worth reporting
            var value: Expr = BoolLiteral(true)
            guarded(condition) { value = expression(condition) }
            val (then, _) = buffered { guarded(result) { into(result, sink, tail) } }
            val (otherwise, _) = buffered { branches(branches.drop(1), sink, tail) }
            if (then.isEmpty() && otherwise.isEmpty()) return
            if (then.isEmpty()) emit(Conditional(not(value), otherwise, emptyList()))
            else emit(Conditional(value, then, otherwise))
        }
    }

    /**
     * Whether an expression is likely to end up as a single GLSL expression. If the guess turns
     * out to be wrong, the result is still correct, only with more temporary variables.
     */
    private fun isPlain(expression: IrExpression): Boolean = when (expression) {
        is IrWhen -> {
            val branches = expression.normalizedBranches()
            expression.isLogical || (
                    branches.size == 2 && branches.last().first == null && branches.all { (_, result) ->
                        !result.type.isNothing() && !result.type.isUnit()
                                && result.unwrapped().let { it !is IrWhen || it.isLogical }
                                && isPlain(result)
                    })
        }
        is IrContainerExpression -> expression.statements.singleOrNull().let { it is IrExpression && isPlain(it) }
        is IrCall -> !isInlined(expression)
        is IrReturn, is IrLoop, is IrBreakContinue, is IrSetValue, is IrThrow -> false
        else -> true
    }

    private fun IrExpression.unwrapped(): IrExpression =
        if (this is IrContainerExpression) (statements.singleOrNull() as? IrExpression)?.unwrapped() ?: this
        else this

    private fun conditionalValue(expression: IrWhen): Expr {
        if (expression.isLogical) return logical(expression)
        val branches = expression.normalizedBranches()
        if (branches.size == 1 && branches[0].first == null) return expression(branches[0].second)
        val type = typeOf(expression.type, expression)
        if (type == ShaderType.Void || expression.type.isNothing()) {
            branches(branches, Sink.Ignore, tail = false)
            return NoValue
        }
        // WebGL does not allow the ternary operator for structures
        if (type !is StructType && isPlain(expression)) {
            val condition = expression(branches[0].first!!)
            val (thenStatements, then) = buffered { expression(branches[0].second) }
            val (otherwiseStatements, otherwise) = buffered { expression(branches[1].second) }
            if (thenStatements.isEmpty() && otherwiseStatements.isEmpty()) {
                return Ternary(condition, then, otherwise)
            }
            val result = Variable(Name("value"), type)
            emit(Declaration(result, null))
            emit(
                Conditional(
                    condition,
                    thenStatements + Assignment(result, then),
                    otherwiseStatements + Assignment(result, otherwise)
                )
            )
            return result
        }
        val result = Variable(Name("value"), type)
        declare(result) { branches(branches, it, tail = false) }
        return result
    }

    /** `&&` and `||`, where the right side is evaluated only if the left one does not decide. */
    private fun logical(expression: IrWhen): Expr {
        val isAnd = expression.origin == IrStatementOrigin.ANDAND
        val left = expression(expression.branches[0].condition)
        val (statements, right) = buffered {
            expression(if (isAnd) expression.branches[0].result else expression.branches[1].result)
        }
        if (statements.isEmpty()) {
            return Binary(if (isAnd) "&&" else "||", left, right, ShaderType.Bool)
        }
        val result = Variable(Name("condition"), ShaderType.Bool)
        emit(Declaration(result, left))
        val then = if (right === NoValue) statements else statements + Assignment(result, right)
        emit(Conditional(if (isAnd) result else not(result), then, emptyList()))
        return result
    }

    // loops

    private fun whileLoop(loop: IrWhileLoop) {
        val (conditionStatements, condition) = buffered { expression(loop.condition) }
        val body = loopBody(loop) { loop.body?.let { into(it, Sink.Ignore, tail = false) } }
        if (conditionStatements.isEmpty()) {
            emit(While(condition, body))
        } else {
            emit(While(BoolLiteral(true), conditionStatements + breakUnless(condition) + body))
        }
    }

    private fun doWhileLoop(loop: IrDoWhileLoop) {
        val body = loopBody(loop) { loop.body?.let { into(it, Sink.Ignore, tail = false) } }
        val (conditionStatements, condition) = buffered { expression(loop.condition) }
        val local = body.filterIsInstance<Declaration>().mapTo(mutableSetOf()) { it.variable }
        // in Kotlin the condition can use what is declared in the body, but not in GLSL
        if (conditionStatements.isEmpty() && !condition.any { it in local }) {
            emit(DoWhile(body, condition))
        } else {
            if (body.any { it.continues() }) unsupported(
                loop.condition,
                "'continue' cannot be used in a do-while loop with a condition which has no direct counterpart in GLSL, use a while loop"
            )
            emit(While(BoolLiteral(true), body + conditionStatements + breakUnless(condition)))
        }
    }

    private fun Statement.continues(): Boolean = when (this) {
        Continue -> true
        is Conditional -> then.any { it.continues() } || otherwise.any { it.continues() }
        // it belongs to the inner loop
        else -> false
    }

    private fun breakUnless(condition: Expr) = Conditional(not(condition), listOf(Break), emptyList())

    private fun loopBody(loop: Any, action: () -> Unit): List<Statement> {
        frame.loops += loop
        try {
            return buffered(action).first
        } finally {
            frame.loops.removeLast()
        }
    }

    private fun jump(expression: IrBreakContinue) {
        if (frame.loops.lastOrNull() !== expression.loop) unsupported(
            expression, "GLSL can only break and continue the innermost loop"
        )
        emit(if (expression is IrBreak) Break else Continue)
    }

    private fun forLoop(block: IrBlock) {
        val iterator = (block.statements[0] as IrVariable).initializer as IrCall
        val loop = block.statements[1] as IrWhileLoop
        val body = (loop.body as IrContainerExpression).statements
        val variable = body[0] as IrVariable
        counting(
            iterator.arguments[0]!!, variable, loop
        ) {
            block(body.drop(1), Sink.Ignore, tail = false)
        }
    }

    /** Emits a loop over the integers in the [range], with the [declaration] being the current one. */
    private fun counting(
        range: IrExpression,
        declaration: IrValueDeclaration,
        loop: Any,
        body: () -> Unit
    ) {
        val progression = progression(range)
        val (start, limit) = operands(listOf(progression.start, progression.end))
        // the end is evaluated once, no matter what happens in the loop
        val end = if (limit.isVolatile || !limit.isCheap) spill(limit, "end") else limit
        progression.checkOverflow(end)
        val variable = Variable(Name(declaration.name.readable), ShaderType.Int)
        environment[declaration] = Binding.Value(variable)
        val statements = loopBody(loop, body)
        emit(Counting(variable, start, progression.relation, end, progression.step, statements))
    }

    private val Expr.isCheap: Boolean
        get() = isAtom || (this is Binary && left.isAtom && right.isAtom)

    private inner class Progression(
        val start: IrExpression,
        val end: IrExpression,
        val relation: String,
        val step: Int
    ) {
        /** Kotlin counts up to `Int.MAX_VALUE`, while GLSL would never stop. */
        fun checkOverflow(limit: Expr) {
            val last = (limit as? IntLiteral)?.value?.toLong() ?: return
            val beyond = if (relation == "<") last - 1 + step else last + step
            if (beyond !in Int.MIN_VALUE..Int.MAX_VALUE) {
                unsupported(end, "The loop variable would overflow in GLSL, where the loop would never end")
            }
        }
    }

    private fun progression(range: IrExpression): Progression {
        val call = range.unwrapped() as? IrCall ?: unsupportedRange(range)
        val name = call.symbol.owner.kotlinFqName.asString()
        val arguments = call.arguments
        fun of(relation: String, step: Int): Progression {
            val (start, end) = arguments.map { it ?: unsupportedRange(range) }
            requireType(start, start.type, ShaderType.Int, "A loop in a shader has to count integers")
            requireType(end, end.type, ShaderType.Int, "A loop in a shader has to count integers")
            return Progression(start, end, relation, step)
        }
        return when (name) {
            "kotlin.Int.rangeTo" -> of("<=", 1)
            "kotlin.Int.rangeUntil", "kotlin.ranges.until" -> of("<", 1)
            "kotlin.ranges.downTo" -> of(">=", -1)
            "kotlin.ranges.step" -> {
                val progression = progression(arguments[0]!!)
                val step = (arguments[1] as? IrConst)?.value as? Int
                if (step == null || step <= 0 || progression.step !in -1..1) unsupported(
                    arguments[1]!!, "The step of a loop in a shader has to be a positive constant"
                )
                Progression(progression.start, progression.end, progression.relation, progression.step * step)
            }
            else -> unsupportedRange(range)
        }
    }

    private fun unsupportedRange(range: IrElement): Nothing = unsupported(
        range,
        "A loop in a shader has to count integers, using a range like '0..<n', 'n downTo 0' or '0..n step 2' in place"
    )

    // expressions

    fun expression(expression: IrExpression): Expr = when (expression) {
        is IrConst -> constant(expression)
        is IrGetValue -> value(expression)
        is IrBlock if expression.origin == IrStatementOrigin.FOR_LOOP -> statementOnly(expression)
        is IrContainerExpression -> {
            val statements = expression.statements
            statements.dropLast(1).forEach { statement(it, Sink.Ignore, tail = false) }
            when (val last = statements.lastOrNull()) {
                null -> NoValue
                is IrExpression -> expression(last)
                else -> {
                    statement(last, Sink.Ignore, tail = false)
                    NoValue
                }
            }
        }
        is IrWhen -> conditionalValue(expression)
        is IrTypeOperatorCall -> when {
            expression.operator == IrTypeOperator.IMPLICIT_COERCION_TO_UNIT -> statementOnly(expression)
            expression.isNoOp -> expression(expression.argument)
            else -> unsupported(expression, "Types cannot be checked or cast in a shader")
        }
        is IrReturn, is IrLoop, is IrBreakContinue, is IrSetValue -> statementOnly(expression)
        is IrConstructorCall -> construction(expression)
        is IrCall -> if (isInlined(expression)) inlinedValue(expression) else call(expression)
        is IrGetObjectValue -> if (expression.type.isUnit()) NoValue else unsupported(
            expression, "An object cannot be used as a value in a shader, only its functions and properties can"
        )
        is IrThrow -> unsupported(expression, "A shader cannot throw exceptions, use discard() to abandon the fragment")
        is IrTry -> unsupported(expression, "'try' has no counterpart in a shader")
        is IrStringConcatenation -> unsupported(expression, "Strings are not supported in a shader")
        is IrFunctionExpression -> unsupported(
            expression, "A lambda can only be passed to an inline function, use a local or private function instead"
        )
        is IrSetField -> unsupported(expression, "A property cannot be assigned in a shader, use a local variable")
        else -> unsupported(expression, "This expression has no counterpart in a shader")
    }

    private fun statementOnly(expression: IrExpression): Expr {
        into(expression, Sink.Ignore, tail = false)
        return NoValue
    }

    /** Smart casts change nothing about the representation of a value. */
    private val IrTypeOperatorCall.isNoOp: Boolean
        get() = operator == IrTypeOperator.IMPLICIT_CAST && !argument.type.isMarkedNullable()

    private fun constant(constant: IrConst): Expr = when (val value = constant.value) {
        is Float -> floatLiteral(value.toDouble(), constant)
        is Int -> IntLiteral(value)
        is Boolean -> BoolLiteral(value)
        null -> unsupported(constant, "There is no null in a shader")
        is Double -> floatLiteral(value, constant)
        else -> unsupported(constant, "'${constant.type.readable}' is not supported in a shader")
    }

    fun floatLiteral(value: Double, element: IrElement): FloatLiteral {
        if (value.isNaN()) unsupported(element, "GLSL does not guarantee the support for NaN, so it cannot be a constant")
        val float = value.toFloat()
        if (float.isInfinite() != value.isInfinite() || (float == 0f) != (value == 0.0)) unsupported(
            element, "$value does not fit into a float, which is what a shader calculates with"
        )
        return FloatLiteral(float)
    }

    private fun binding(declaration: IrValueDeclaration, element: IrElement): Binding =
        when (val binding = environment[declaration]) {
            null -> constructorParameter(declaration)?.let { Binding.Value(property(it, element)) } ?: unsupported(
                element,
                "'${declaration.name.readable}' is declared outside of the function, which cannot capture it in a shader, pass it as a parameter"
            )
            Binding.Broken -> throw AlreadyReportedException()
            else -> binding
        }

    /** An initializer of a property refers to a parameter of the constructor, not to the property. */
    private fun constructorParameter(declaration: IrValueDeclaration): IrProperty? =
        if (declaration.parent !== shaderClass.primaryConstructor) null
        else shaderClass.constructorProperties()[declaration]
            ?: unsupported(declaration, "'${declaration.name}' has to be a property annotated with @Uniform to be used in a shader")

    private fun value(expression: IrGetValue): Expr {
        val name = expression.symbol.owner.name.readable
        return when (val binding = binding(expression.symbol.owner, expression)) {
            is Binding.Value -> binding.expression
            is Binding.Interface -> Construction(
                structOf(binding.owner, expression),
                binding.owner.constructorProperties().values.map(binding.fields::getValue)
            )
            is Binding.Lambda -> unsupported(expression, "The lambda '$name' can only be called in a shader")
            is Binding.VertexInputs -> unsupported(
                expression, "'$name' can only be returned, copied, or have its properties read, pass the properties instead"
            )
            Binding.Shader -> unsupported(expression, "'this' cannot be used as a value in a shader")
            Binding.Context -> unsupported(expression, "The receiver giving access to Filament cannot be used as a value")
            Binding.Broken -> throw AlreadyReportedException()
        }
    }

    private fun bindingOf(expression: IrExpression?): Binding? =
        (expression?.unwrapped() as? IrGetValue)?.let { environment[it.symbol.owner] }

    /**
     * Evaluates the [expressions] from left to right. If any of them needs statements, then the
     * preceding ones are stored first, in case these statements change what they depend on.
     */
    fun operands(expressions: List<IrExpression>): List<Expr> {
        val evaluated = expressions.map { expression ->
            val (statements, value) = buffered { expression(expression) }
            if (value === NoValue) unsupported(expression, "An expression without a value cannot be used here in a shader")
            statements to value
        }
        val last = evaluated.indexOfLast { (statements, _) -> statements.isNotEmpty() }
        return evaluated.mapIndexed { index, (statements, value) ->
            statements.forEach(::emit)
            if (index < last && value.isVolatile) spill(value) else value
        }
    }

    /** Stores the [value] in a temporary variable. */
    fun spill(value: Expr, name: String = "value"): Variable {
        val variable = Variable(Name(name), value.type)
        emit(Declaration(variable, value))
        return variable
    }

    /** Makes it possible to use the [value] many times. */
    fun atom(value: Expr): Expr = if (value.isAtom) value else spill(value)

    // calls

    private fun call(call: IrCall): Expr {
        val callee = call.symbol.owner
        val receiver = call.arguments.firstOrNull()
        val receiverBinding = if (callee.hasReceiver) bindingOf(receiver) else null
        val name = callee.kotlinFqName.asString()

        if (receiverBinding === Binding.Broken) throw AlreadyReportedException()

        if (callee.parentClassOrNull?.kotlinFqName?.asString()?.startsWith("$FILAMENT.") == true) {
            materialCall(call, callee, receiverBinding)?.let { return it }
        }

        intrinsics.translate(name, call)?.let { return it }

        val target = if (receiverBinding === Binding.Shader && call.superQualifierSymbol == null) {
            shaderMember(callee)
        } else callee.realOrSelf()

        target.correspondingPropertySymbol?.owner?.let { property ->
            if (target === property.setter) unsupported(call, "A property cannot be assigned in a shader, use a local variable")
            return propertyCall(call, target, property, receiverBinding)
        }

        val owner = target.parentClassOrNull
        if (owner != null && target.origin == IrDeclarationOrigin.GENERATED_DATA_CLASS_MEMBER) {
            return dataClassCall(call, target, owner)
        }
        return userCall(target, call)
    }

    private val IrFunction.hasReceiver: Boolean
        get() = parameters.firstOrNull()?.kind.let {
            it == IrParameterKind.DispatchReceiver || it == IrParameterKind.ExtensionReceiver
        }

    private fun IrSimpleFunction.realOrSelf(): IrSimpleFunction =
        if (isFakeOverride) resolveFakeOverride() ?: this else this

    /** Finds what a call on `this` ends up with, because the callee may belong to an interface. */
    private fun shaderMember(callee: IrSimpleFunction): IrSimpleFunction {
        val candidates = shaderClass.functions + shaderClass.properties.mapNotNull { it.getter }
        return (candidates.firstOrNull { it === callee || it.overrides(callee) } ?: callee).realOrSelf()
    }

    private fun materialCall(call: IrCall, callee: IrSimpleFunction, receiver: Binding?): Expr? {
        val owner = callee.parentAsClass
        return when {
            owner.isMaterialContext -> {
                if (receiver !== Binding.Context) unsupported(
                    call, "'${callee.name}' can only be called on the receiver passed to the material"
                )
                usesMaterialApi(callee.name.asString(), frame.file, call)
                BuiltInCall(
                    callee.name.asString(),
                    operands(call.arguments.drop(1).map { it!! }),
                    typeOf(call.type, call)
                )
            }
            receiver is Binding.VertexInputs -> {
                val property = callee.correspondingPropertySymbol?.owner
                    ?: unsupported(call, "'inputs.copy()' has to be the result of materialVertex() returned directly")
                val name = property.name.asString()
                usesMaterialApi(name, frame.file, call)
                // the inputs are assigned at the very end, so reading them is not volatile
                Member(receiver.material, Name(name, name), typeOf(call.type, call))
            }
            else -> null
        }
    }

    private fun propertyCall(
        call: IrCall,
        getter: IrSimpleFunction,
        property: IrProperty,
        receiver: Binding?
    ): Expr {
        val owner = property.parent as? IrClass
        if (receiver is Binding.Interface) {
            receiver.fields[property]?.let { return it }
        }
        if (receiver === Binding.Shader || owner == null || owner.isObject || owner.kind == ClassKind.ENUM_CLASS) {
            if (owner != null && receiver !== Binding.Shader) requireObject(call.arguments.firstOrNull())
            // an extension property is the same as a function
            if (getter.parameters.none { it.kind == IrParameterKind.ExtensionReceiver || it.kind == IrParameterKind.Context }) {
                return property(property, call)
            }
        }
        if (getter.origin == IrDeclarationOrigin.DEFAULT_PROPERTY_ACCESSOR && owner != null) {
            val struct = structOf(owner, call)
            val index = owner.constructorProperties().values.indexOf(property)
            if (index < 0) unsupported(call, "'${property.name}' is not declared in the constructor, so it is not available in a shader")
            val field = struct.fields[index]
            return Member(operands(listOf(call.arguments[0]!!)).single(), field.name, field.type)
        }
        return userCall(getter, call)
    }

    private fun requireObject(receiver: IrExpression?) {
        if (receiver != null && receiver.unwrapped() !is IrGetObjectValue && environment[(receiver.unwrapped() as? IrGetValue)?.symbol?.owner] == null) {
            unsupported(receiver, "Only an object declared in this module can be used here in a shader")
        }
    }

    /** Reads a property which belongs to the shader, to an object, or to no class at all. */
    private fun property(property: IrProperty, element: IrElement): Expr {
        uniforms[property]?.let { return UniformReference(it) }
        val field = property.backingField
        val name = property.name
        if (property.isVar || property.isLateinit) {
            unsupported(element, "'$name' is mutable, a shader can only use immutable properties")
        }
        if (property.isDelegated) unsupported(element, "'$name' is delegated, which is not supported in a shader")
        val initializer = field?.initializer?.expression
        (initializer as? IrConst)?.takeIf { property.isConst }?.let { return constant(it) }
        val getter = property.getter
        if (getter != null && getter.origin != IrDeclarationOrigin.DEFAULT_PROPERTY_ACCESSOR && getter.body != null) {
            return invoke(functionOf(getter, element), emptyList())
        }
        val file = property.fileOrNull ?: unsupported(
            element, "'$name' is declared in another module, so its value is not available, declare it in this module or make it const"
        )
        if (property.parent === shaderClass && (initializer as? IrGetValue)?.origin == IrStatementOrigin.INITIALIZE_PROPERTY_FROM_PARAMETER) {
            unsupported(element, "'$name' has to be annotated with @Uniform to be used in a shader")
        }
        if (initializer == null) unsupported(element, "'$name' has no initializer, so it cannot be used in a shader")
        if (initializer is IrConst) return constant(initializer)
        // it is immutable and calculated out of immutable values, so evaluating it again is safe
        val function = translate(property, element, Name(name.asString()), emptyList(), property.type(element)) { function ->
            define(function, property, file) {
                shaderClass.thisReceiver?.let { environment[it] = Binding.Shader }
                into(initializer, returnSink, tail = false)
            }
        }
        return invoke(function, emptyList())
    }

    private fun IrProperty.type(element: IrElement) =
        typeOf(backingField!!.type, element)

    private fun dataClassCall(call: IrCall, callee: IrSimpleFunction, owner: IrClass): Expr {
        val struct = structOf(owner, call)
        val name = callee.name.asString()
        return when {
            name.startsWith("component") -> {
                val field = struct.fields[name.removePrefix("component").toInt() - 1]
                Member(operands(listOf(call.arguments[0]!!)).single(), field.name, field.type)
            }
            name == "copy" -> {
                val provided = call.arguments.filterNotNull()
                val values = operands(provided).toMutableList()
                val receiver = atom(values.removeFirst())
                Construction(struct, struct.fields.mapIndexed { index, field ->
                    if (call.arguments[index + 1] == null) Member(receiver, field.name, field.type)
                    else values.removeFirst()
                })
            }
            else -> unsupported(call, "'$name()' of a data class is not available in a shader")
        }
    }

    private fun userCall(callee: IrSimpleFunction, call: IrCall): Expr =
        invoke(functionOf(callee, call), arguments(callee, call))

    private fun invoke(function: Function, arguments: List<Expr>): Expr {
        val call = FunctionCall(function, arguments)
        if (function.discards) frame.discards = true
        return when {
            function.returnType == ShaderType.Void -> {
                emit(Evaluation(call))
                NoValue
            }
            // it must not be moved behind anything, nor skipped
            function.discards -> spill(call)
            else -> call
        }
    }

    private fun functionOf(declaration: IrSimpleFunction, element: IrElement): Function {
        val name = declaration.kotlinFqName.asString()
        if (declaration.fileOrNull == null) unsupported(
            element,
            "'$name' has no counterpart in a shader, and its body is not available, because it belongs to another module"
        )
        if (declaration.isSuspend) unsupported(element, "'$name' is suspending, which is not supported in a shader")
        if (declaration.typeParameters.isNotEmpty()) unsupported(element, "'$name' is generic, which is not supported in a shader")
        if (declaration.body == null) unsupported(element, "'$name' has no body to translate")
        if (declaration.returnType.isNothing()) {
            unsupported(element, "'$name' never returns, which GLSL cannot express, call discard() directly")
        }
        val parameters = mutableListOf<Variable>()
        val bindings = declaration.parameters.associateWith { parameter ->
            instanceBinding(parameter) ?: Binding.Value(
                Variable(Name(parameter.name.readable), typeOf(parameter.type, parameter.locatedOr(element)))
                    .also(parameters::add)
            )
        }
        val hint = declaration.correspondingPropertySymbol?.owner?.name ?: declaration.name
        return translate(
            declaration, element, Name(hint.asString()), parameters,
            typeOf(declaration.returnType, declaration)
        ) { function ->
            define(function, declaration, bindings, emptyList(), returnSink)
        }
    }

    private fun IrValueParameter.locatedOr(element: IrElement): IrElement = if (startOffset >= 0) this else element

    private fun translate(
        key: Any,
        element: IrElement,
        name: Name,
        parameters: List<Variable>,
        returnType: ShaderType,
        define: (Function) -> Unit
    ): Function {
        if (key in inProgress) unsupported(element, "'${name.hint}' is recursive, which GLSL does not support")
        return functionByDeclaration.getOrPut(key) {
            inProgress += key
            try {
                Function(name, parameters, returnType).also(define)
            } finally {
                inProgress -= key
            }
        }
    }

    /** What a parameter is, if there is no counterpart of it in the shader. */
    private fun instanceBinding(parameter: IrValueParameter): Binding? {
        val type = parameter.type
        val owner = type.classOwner
        return when {
            type.isMaterialContext -> Binding.Context
            owner == null -> null
            owner === shaderClass -> Binding.Shader
            parameter.kind == IrParameterKind.DispatchReceiver &&
                    (owner.isObject || shaderClass.implements(owner.kotlinFqName.asString())) -> Binding.Shader
            else -> null
        }
    }

    /** Evaluates arguments, along with the default values of the omitted ones. */
    private fun arguments(callee: IrFunction, call: IrFunctionAccessExpression): List<Expr> {
        val parameters = callee.parameters.filter { parameter ->
            val expected = instanceBinding(parameter)
            if (expected != null) requireInstance(call.arguments[parameter.indexInParameters], expected, call)
            expected == null
        }
        val provided = parameters.filter { call.arguments[it.indexInParameters] != null }
        var values = operands(provided.map { call.arguments[it.indexInParameters]!! })
        if (provided.size == parameters.size) return values

        if (callee.fileOrNull == null) unsupported(call, "Default values of '${callee.name}' are not available, specify all the arguments")
        val omitted = parameters - provided.toSet()
        val defaults = omitted.map {
            it.defaultValue?.expression ?: unsupported(call, "A value of '${it.name}' is missing")
        }
        values = provided.zip(values) { parameter, value ->
            if (defaults.any { it.refersTo(parameter) }) atom(value) else value
        }
        val result = provided.zip(values).toMap(mutableMapOf<IrValueParameter, Expr>())
        val (statements, _) = buffered {
            inlining(environment, callee.fileOrNull!!) {
                callee.parameters.forEach { parameter ->
                    instanceBinding(parameter)?.let { environment[parameter] = it }
                }
                result.forEach { (parameter, value) -> environment[parameter] = Binding.Value(value) }
                omitted.zip(defaults).forEach { (parameter, default) ->
                    val value = expression(default)
                    result[parameter] = value
                    environment[parameter] = Binding.Value(value)
                }
            }
        }
        if (statements.isNotEmpty()) {
            provided.forEach { parameter ->
                val value = result.getValue(parameter)
                if (value.isVolatile) result[parameter] = spill(value)
            }
            statements.forEach(::emit)
        }
        return parameters.map(result::getValue)
    }

    private fun IrElement.refersTo(declaration: IrValueDeclaration): Boolean {
        var found = false
        accept(object : IrVisitorVoid() {
            override fun visitElement(element: IrElement) {
                if (element is IrGetValue && element.symbol.owner === declaration) found = true
                element.acceptChildrenVoid(this)
            }
        }, null)
        return found
    }

    private fun requireInstance(argument: IrExpression?, expected: Binding, call: IrElement) {
        val actual = argument?.unwrapped()
        if (actual is IrGetObjectValue || bindingOf(actual) === expected) return
        unsupported(
            argument ?: call,
            if (expected === Binding.Context) "Only the receiver passed to the material can be used here"
            else "A shader can only call its own functions, not the ones of another instance"
        )
    }

    // classes

    fun typeOf(type: IrType, element: IrElement): ShaderType {
        type.builtInTypeOrNull()?.let { return it }
        // what follows it is never executed
        if (type.isNothing()) return ShaderType.Void
        if (type.isMarkedNullable()) unsupported(element, "'${type.readable}' is nullable, and there is no null in a shader")
        if (type.isFunction()) unsupported(element, "A function can only be a parameter of an inline function in a shader")
        val name = type.classFqName?.asString()
        val hint = when (name) {
            "kotlin.Long", "kotlin.Short", "kotlin.Byte", "kotlin.UInt", "kotlin.ULong" -> ", use Int"
            "kotlin.Array", "kotlin.FloatArray", "kotlin.IntArray", "kotlin.collections.List" ->
                ", there are no arrays, use vectors or a function with 'when'"
            else if name?.startsWith("$FILAMENT.") == true -> ", it can only be created and returned at once"
            else -> ""
        }
        val owner = type.classOwner
        if (hint.isEmpty() && owner != null && owner.fileOrNull != null) return structOf(owner, element)
        unsupported(element, "'${type.readable}' is not supported in a shader$hint")
    }

    /** A class which only holds values becomes a structure. */
    private fun structOf(owner: IrClass, element: IrElement): StructType {
        structByClass[owner]?.let { return it }
        val name = owner.name
        fun reject(reason: String): Nothing =
            unsupported(element, "'$name' cannot be used in a shader, because $reason")
        when {
            owner.isAnonymousObject -> unsupported(element, "An object cannot be created in a shader")
            owner.fileOrNull == null -> reject("it is declared in another module")
            owner.kind == ClassKind.ENUM_CLASS || owner.kind == ClassKind.ENUM_ENTRY ->
                reject("enums are not supported, use Int constants")
            owner.kind != ClassKind.CLASS -> reject("it is not a class")
            owner.isInner -> reject("it is an inner class")
            owner.typeParameters.isNotEmpty() -> reject("it is generic")
            owner.superTypes.any { it.classFqName?.asString() != "kotlin.Any" } -> reject("it has a supertype")
            owner.declarations.any { it is IrAnonymousInitializer } -> reject("it has an init block")
            !inProgress.add(owner) -> reject("it contains itself")
        }
        try {
            val constructor = owner.primaryConstructor ?: reject("it has no primary constructor")
            val properties = owner.constructorProperties()
            constructor.parameters.forEach {
                if (it !in properties) reject("the parameter '${it.name}' of its constructor is not a property")
            }
            owner.properties.forEach {
                if (it.isVar) reject("its property '${it.name}' is mutable")
                if (it.backingField != null && it !in properties.values) {
                    reject("its property '${it.name}' is not declared in the constructor")
                }
            }
            if (properties.isEmpty()) reject("it has no properties")
            val struct = StructType(
                Name(name.asString()),
                properties.values.map { property ->
                    val type = typeOf(property.backingField!!.type, element)
                    if (type == ShaderType.Sampler2D) reject("GLSL cannot store a sampler")
                    StructType.Field(Name(property.name.asString()), type)
                }
            )
            structs += struct
            structByClass[owner] = struct
            return struct
        } finally {
            inProgress -= owner
        }
    }

    private fun construction(call: IrConstructorCall): Expr {
        val constructor: IrConstructor = call.symbol.owner
        val owner = constructor.parentAsClass
        intrinsics.construct(owner.kotlinFqName.asString(), call)?.let { return it }
        if (owner.kotlinFqName.asString().startsWith("$FILAMENT.")) unsupported(
            call, "'${owner.name}' has to be returned directly, instead of being stored or passed around"
        )
        val type = typeOf(call.type, call) as? StructType
            ?: unsupported(call, "'${owner.name}' cannot be created in a shader")
        if (!constructor.isPrimary) unsupported(call, "Only the primary constructor of '${owner.name}' can be used in a shader")
        return Construction(type, arguments(constructor, call))
    }

    // inlining

    /** Functions taking lambdas do not exist in GLSL, so their bodies replace the calls. */
    private fun isInlined(call: IrCall): Boolean {
        val callee = call.symbol.owner
        return callee.isInline && callee.parameters.any { it.type.isFunction() }
                || bindingOf(call.arguments.firstOrNull()) is Binding.Lambda
    }

    private fun inlinedValue(call: IrCall): Expr {
        val type = typeOf(call.type, call)
        if (type == ShaderType.Void) {
            inline(call, Sink.Ignore)
            return NoValue
        }
        // usually the value is known at the very end, and there is no need to store it
        val capture = Capture()
        val (statements, _) = buffered {
            capture.expectedIn = frame.statements
            inline(call, capture)
        }
        capture.value?.let { value ->
            statements.forEach(::emit)
            return value
        }
        val result = Variable(Name("value"), type)
        declare(result) { inline(call, it) }
        return result
    }

    /** Remembers the value, unless it is one of many, coming from different branches. */
    private inner class Capture : Sink() {

        var expectedIn: List<Statement>? = null

        private val values = mutableListOf<Expr>()

        private var isOutermost = true

        val value: Expr? get() = values.singleOrNull()?.takeIf { isOutermost && it !== NoValue }

        override fun consume(value: Expr, element: IrExpression) {
            values += value
            if (frame.statements !== expectedIn) isOutermost = false
        }

    }

    private inline fun inlining(
        definition: Map<IrValueDeclaration, Binding>,
        file: IrFile,
        action: () -> Unit
    ) {
        val callerEnvironment = environment
        val callerFile = frame.file
        environment = definition.toMutableMap()
        frame.file = file
        try {
            action()
        } catch (e: UnsupportedKotlinException) {
            // the caller may be in another file
            report(e, e.element)
            throw AlreadyReportedException()
        } finally {
            environment = callerEnvironment
            frame.file = callerFile
        }
    }

    private fun lambda(argument: IrExpression?, call: IrElement): Binding.Lambda =
        when (val expression = argument?.unwrapped()) {
            is IrFunctionExpression -> Binding.Lambda(expression.function, environment.toMap())
            is IrGetValue -> binding(expression.symbol.owner, expression) as? Binding.Lambda
            else -> null
        } ?: unsupported(argument ?: call, "Only a lambda can be passed here in a shader")

    /** Makes a value which can be used many times, while variables may be changing. */
    private fun bindable(value: Expr, name: String): Binding.Value =
        Binding.Value(if (value.isAtom && !value.isVolatile) value else spill(value, name))

    private fun inline(call: IrCall, sink: Sink) {
        val callee = call.symbol.owner
        val arguments = call.arguments
        (bindingOf(arguments.firstOrNull()) as? Binding.Lambda)?.let { lambda ->
            val values = operands(arguments.drop(1).map { it!! })
            return invoke(lambda, values, sink)
        }
        when (callee.kotlinFqName.asString()) {
            "kotlin.let", "kotlin.with", "kotlin.run" -> {
                val lambda = lambda(arguments.last(), call)
                invokeBound(lambda, arguments.dropLast(1).map { scope(it!!, lambda) }, sink)
            }
            "kotlin.also", "kotlin.apply" -> {
                val lambda = lambda(arguments[1], call)
                val receiver = scope(arguments[0]!!, lambda)
                invokeBound(lambda, listOf(receiver), Sink.Ignore)
                sink.consume((receiver as? Binding.Value)?.expression ?: value(arguments[0]!!.unwrapped() as IrGetValue), call)
            }
            "kotlin.repeat" -> {
                val lambda = lambda(arguments[1], call)
                val end = operands(listOf(arguments[0]!!)).single()
                val limit = if (end.isVolatile || !end.isCheap) spill(end, "end") else end
                iterate(lambda, IntLiteral(0), "<", limit)
            }
            "kotlin.collections.forEach" -> {
                val lambda = lambda(arguments[1], call)
                val loop = Any()
                val current = lambda.function.parameters.single()
                counting(arguments[0]!!, current, loop) {
                    iteration(lambda, loop, mapOf(current to environment.getValue(current)))
                }
            }
            else -> inlineUserFunction(callee.realOrSelf(), call, sink)
        }
    }

    /** What a scope function is called on, which might be the shader itself, even implicitly. */
    private fun scope(receiver: IrExpression, lambda: Binding.Lambda): Binding =
        bindingOf(receiver)?.takeIf { it !is Binding.Value && it !is Binding.Lambda } ?: bindable(
            operands(listOf(receiver)).single(),
            lambda.function.parameters.first().name.readable
        )

    private fun iterate(lambda: Binding.Lambda, start: Expr, relation: String, end: Expr) {
        val loop = Any()
        val current = lambda.function.parameters.single()
        val variable = Variable(Name(current.name.readable), ShaderType.Int)
        val body = loopBody(loop) {
            iteration(lambda, loop, mapOf(current to Binding.Value(variable)))
        }
        emit(Counting(variable, start, relation, end, 1, body))
    }

    private fun iteration(
        lambda: Binding.Lambda,
        loop: Any,
        bindings: Map<IrValueDeclaration, Binding>
    ) = inlining(lambda.environment, frame.file) {
        environment += bindings
        frame.returns[lambda.function.symbol] = ReturnHandler.Iteration(loop)
        body(lambda.function, Sink.Ignore, tail = true)
    }

    private fun invoke(lambda: Binding.Lambda, arguments: List<Expr>, sink: Sink) = invokeBound(
        lambda,
        lambda.function.parameters.zip(arguments).map { (parameter, value) ->
            bindable(value, parameter.name.readable)
        },
        sink
    )

    private fun invokeBound(lambda: Binding.Lambda, arguments: List<Binding>, sink: Sink) {
        inlining(lambda.environment, frame.file) {
            environment += lambda.function.parameters.zip(arguments)
            frame.returns[lambda.function.symbol] = ReturnHandler.Inlined(sink)
            body(lambda.function, sink, tail = true)
        }
    }

    private fun inlineUserFunction(callee: IrSimpleFunction, call: IrCall, sink: Sink) {
        val name = callee.kotlinFqName.asString()
        val file = callee.fileOrNull ?: unsupported(
            call, "'$name' has no counterpart in a shader, and its body is not available, because it belongs to another module"
        )
        val parameters = callee.parameters
        val bindings = mutableMapOf<IrValueDeclaration, Binding>()
        val regular = parameters.filter { parameter ->
            val argument = call.arguments[parameter.indexInParameters]
            val instance = instanceBinding(parameter)
            when {
                instance != null -> {
                    requireInstance(argument, instance, call)
                    bindings[parameter] = instance
                    false
                }
                parameter.type.isFunction() -> {
                    bindings[parameter] = lambda(argument, call)
                    false
                }
                else -> true
            }
        }
        val values = operands(regular.map {
            call.arguments[it.indexInParameters]
                ?: unsupported(call, "Default values of an inlined function are not supported in a shader, specify '${it.name}'")
        })
        regular.zip(values).forEach { (parameter, value) ->
            bindings[parameter] = bindable(value, parameter.name.readable)
        }
        inlining(emptyMap(), file) {
            environment += bindings
            frame.returns[callee.symbol] = ReturnHandler.Inlined(sink)
            body(callee, sink, tail = true)
        }
    }

}

internal fun not(condition: Expr): Expr = when {
    condition is Unary && condition.operator == "!" -> condition.operand
    // the only comparison which can be negated regardless of NaN
    condition is Binary && condition.operator == "==" ->
        Binary("!=", condition.left, condition.right, ShaderType.Bool)
    else -> Unary("!", condition, ShaderType.Bool)
}

/** Names given by the compiler, like `<this>`, are not meant to be read. */
internal val KotlinName.readable: String
    get() {
        val name = asString()
        return when {
            name == "<this>" || name.startsWith("\$this") -> "self"
            isSpecial -> name.removeSurrounding("<", ">")
            else -> name.replace(temporaryPrefix, "")
        }
    }

/** `tmp0_color` stands for an argument passed out of order, and `tmp0_subject` for the one of `when`. */
private val temporaryPrefix = Regex("^tmp\\d+_")
