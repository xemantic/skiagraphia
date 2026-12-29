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
 * A minimal model of a shading language, the lowering produces it out of the Kotlin IR and the
 * printers turn it into text. It is common to all the targets, which differ only in what surrounds
 * the functions.
 */
internal class ShaderProgram(
    val structs: List<StructType>,
    val functions: List<Function>
)

/**
 * An identifier. The [hint] comes from Kotlin, while the [text] is assigned by [NameAllocator]
 * once the whole program is known, so that names never clash, whatever they are in Kotlin.
 */
internal class Name(val hint: String, text: String? = null) {

    private var allocated: String? = text

    val isAllocated get() = allocated != null

    var text: String
        get() = checkNotNull(allocated) { "No name was allocated for '$hint'" }
        set(value) {
            allocated = value
        }

}

internal sealed interface ShaderType {
    data object Void : ShaderType
    data object Bool : ShaderType
    data object Int : ShaderType
    data object Float : ShaderType
    data object Sampler2D : ShaderType
    data class Vector(val size: kotlin.Int) : ShaderType
    data class Matrix(val size: kotlin.Int) : ShaderType
}

internal class StructType(
    val name: Name,
    val fields: List<Field>
) : ShaderType {

    class Field(val name: Name, val type: ShaderType)

}

internal val ShaderType.isFloating: Boolean
    get() = this == ShaderType.Float || this is ShaderType.Vector || this is ShaderType.Matrix

internal sealed interface Expr {
    val type: ShaderType
}

internal class FloatLiteral(val value: Float) : Expr {
    override val type get() = ShaderType.Float
}

internal class IntLiteral(val value: Int) : Expr {
    override val type get() = ShaderType.Int
}

internal class BoolLiteral(val value: Boolean) : Expr {
    override val type get() = ShaderType.Bool
}

/** @param mutable whether the value can change between two reads. */
internal class Variable(
    val name: Name,
    override val type: ShaderType,
    val mutable: Boolean = false
) : Expr

internal class UniformReference(val uniform: Uniform) : Expr {
    override val type get() = uniform.type
}

/** Calls a function built into the target language, or constructs a value of a built-in type. */
internal class BuiltInCall(
    val function: String,
    val arguments: List<Expr>,
    override val type: ShaderType
) : Expr

internal class FunctionCall(
    val function: Function,
    val arguments: List<Expr>
) : Expr {
    override val type get() = function.returnType
}

internal class Construction(
    override val type: StructType,
    val arguments: List<Expr>
) : Expr

internal class Unary(
    val operator: String,
    val operand: Expr,
    override val type: ShaderType
) : Expr

internal class Binary(
    val operator: String,
    val left: Expr,
    val right: Expr,
    override val type: ShaderType
) : Expr

internal class Ternary(
    val condition: Expr,
    val then: Expr,
    val otherwise: Expr
) : Expr {
    override val type get() = then.type
}

internal class Member(
    val target: Expr,
    val name: Name,
    override val type: ShaderType
) : Expr

internal class Index(
    val target: Expr,
    val index: Expr,
    override val type: ShaderType
) : Expr

/** What an expression of type `Unit` or `Nothing` evaluates to, all it does is in the statements. */
internal object NoValue : Expr {
    override val type get() = ShaderType.Void
}

internal sealed interface Statement

internal class Declaration(val variable: Variable, val value: Expr?) : Statement

internal class Assignment(val target: Expr, val value: Expr) : Statement

internal class Evaluation(val expression: Expr) : Statement

internal class Conditional(
    val condition: Expr,
    val then: List<Statement>,
    val otherwise: List<Statement>
) : Statement

/** Counts from the [start] by the [step], as long as the variable is in the [relation] to the [end]. */
internal class Counting(
    val variable: Variable,
    val start: Expr,
    val relation: String,
    val end: Expr,
    val step: Int,
    val body: List<Statement>
) : Statement

internal class While(val condition: Expr, val body: List<Statement>) : Statement

internal class DoWhile(val body: List<Statement>, val condition: Expr) : Statement

internal data object Break : Statement

internal data object Continue : Statement

internal data object Discard : Statement

internal class Return(val value: Expr?) : Statement

internal class Function(
    val name: Name,
    val parameters: List<Variable>,
    val returnType: ShaderType
) {

    var body: List<Statement> = emptyList()

    /** Whether calling it may abandon the fragment, so that the call cannot be moved around. */
    var discards: Boolean = false

    /** The signature of an entry point required by the target, printed instead of the regular one. */
    var signature: String? = null

}

internal class Uniform(
    val name: Name,
    val type: ShaderType
)

internal fun Expr.children(): List<Expr> = when (this) {
    is FloatLiteral, is IntLiteral, is BoolLiteral, is Variable, is UniformReference, NoValue -> emptyList()
    is BuiltInCall -> arguments
    is FunctionCall -> arguments
    is Construction -> arguments
    is Unary -> listOf(operand)
    is Binary -> listOf(left, right)
    is Ternary -> listOf(condition, then, otherwise)
    is Member -> listOf(target)
    is Index -> listOf(target, index)
}

internal fun Expr.any(predicate: (Expr) -> Boolean): Boolean =
    predicate(this) || children().any { it.any(predicate) }

/** Whether the value depends on when it is read. */
internal val Expr.isVolatile: Boolean get() = any { it is Variable && it.mutable }

/** Whether it costs nothing to repeat it. */
internal val Expr.isAtom: Boolean
    get() = when (this) {
        is FloatLiteral, is IntLiteral, is BoolLiteral, is Variable, is UniformReference -> true
        is Member -> target.isAtom
        is Unary -> operand.isAtom
        else -> false
    }

internal fun List<StructType>.usedBy(functions: List<Function>): List<StructType> {
    val used = mutableSetOf<ShaderType>()
    fun use(type: ShaderType) {
        if (type is StructType && used.add(type)) type.fields.forEach { use(it.type) }
    }
    fun use(expression: Expr) {
        use(expression.type)
        expression.children().forEach(::use)
    }
    fun use(statement: Statement) {
        when (statement) {
            is Declaration -> {
                use(statement.variable.type)
                statement.value?.let(::use)
            }
            is Assignment -> {
                use(statement.target)
                use(statement.value)
            }
            is Evaluation -> use(statement.expression)
            is Conditional -> {
                use(statement.condition)
                (statement.then + statement.otherwise).forEach(::use)
            }
            is Counting -> {
                use(statement.start)
                use(statement.end)
                statement.body.forEach(::use)
            }
            is While -> {
                use(statement.condition)
                statement.body.forEach(::use)
            }
            is DoWhile -> {
                statement.body.forEach(::use)
                use(statement.condition)
            }
            is Return -> statement.value?.let(::use)
            Break, Continue, Discard -> {}
        }
    }
    functions.forEach { function ->
        use(function.returnType)
        function.parameters.forEach(::use)
        function.body.forEach(::use)
    }
    return filter { it in used }
}
