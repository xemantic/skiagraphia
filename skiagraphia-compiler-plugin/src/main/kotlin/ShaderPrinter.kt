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
 * Prints the part of a shader which is common to all the targets: structures and functions.
 *
 * @param uniformReference how a uniform is accessed.
 * @param precision the precision qualifier of everything what is declared, empty if the default
 *   one is already right.
 */
internal class ShaderPrinter(
    private val uniformReference: (Uniform) -> String,
    private val precision: String = "",
    private val baseIndent: String = ""
) {

    private val output = StringBuilder()

    private var depth = 0

    fun print(program: ShaderProgram): String {
        program.structs.forEach(::struct)
        program.functions.forEachIndexed { index, function ->
            if (index > 0) line("")
            function(function)
        }
        return output.toString()
    }

    private fun line(text: String) {
        if (text.isNotEmpty()) {
            output.append(baseIndent)
            repeat(depth) { output.append(INDENT) }
            output.append(text)
        }
        output.append('\n')
    }

    private inline fun nested(block: () -> Unit) {
        depth++
        block()
        depth--
    }

    private fun struct(struct: StructType) {
        line("struct ${struct.name.text} {")
        nested {
            struct.fields.forEach { line("${declared(it.type)} ${it.name.text};") }
        }
        line("};")
        line("")
    }

    private fun function(function: Function) {
        val signature = function.signature ?: buildString {
            append(declared(function.returnType)).append(' ').append(function.name.text)
            function.parameters.joinTo(this, ", ", "(", ")") {
                "${declared(it.type)} ${it.name.text}"
            }
        }
        line("$signature {")
        nested { statements(function.body) }
        line("}")
    }

    private fun declared(type: ShaderType) = when {
        type == ShaderType.Sampler2D -> "highp ${type.glsl}"
        precision.isEmpty() -> type.glsl
        type.isFloating || type == ShaderType.Int -> "$precision ${type.glsl}"
        else -> type.glsl
    }

    private fun statements(statements: List<Statement>) = statements.forEach(::statement)

    private fun statement(statement: Statement) {
        when (statement) {
            is Declaration -> {
                val declaration = "${declared(statement.variable.type)} ${statement.variable.name.text}"
                line(if (statement.value == null) "$declaration;" else "$declaration = ${print(statement.value)};")
            }
            is Assignment -> assignment(statement)
            is Evaluation -> line("${print(statement.expression)};")
            is Conditional -> conditional(statement)
            is Counting -> {
                val name = statement.variable.name.text
                val relation = Binary(statement.relation, statement.variable, statement.end, ShaderType.Bool)
                val update = when (statement.step) {
                    1 -> "$name++"
                    -1 -> "$name--"
                    else -> if (statement.step > 0) "$name += ${statement.step}" else "$name -= ${-statement.step}"
                }
                line(
                    "for (${declared(ShaderType.Int)} $name = ${print(statement.start)};" +
                            " ${print(relation)}; $update) {"
                )
                nested { statements(statement.body) }
                line("}")
            }
            is While -> {
                line("while (${print(statement.condition)}) {")
                nested { statements(statement.body) }
                line("}")
            }
            is DoWhile -> {
                line("do {")
                nested { statements(statement.body) }
                line("} while (${print(statement.condition)});")
            }
            Break -> line("break;")
            Continue -> line("continue;")
            Discard -> line("discard;")
            is Return -> line(if (statement.value == null) "return;" else "return ${print(statement.value)};")
        }
    }

    /** `x = x + y` is what `x += y` is in Kotlin, unless `plusAssign()` exists. */
    private fun assignment(assignment: Assignment) {
        val target = print(assignment.target)
        val value = assignment.value
        line(
            if (value is Binary && value.left === assignment.target && value.operator in compoundOperators) {
                "$target ${value.operator}= ${print(value.right)};"
            } else "$target = ${print(value)};"
        )
    }

    private fun conditional(conditional: Conditional) {
        var current = conditional
        line("if (${print(current.condition)}) {")
        while (true) {
            nested { statements(current.then) }
            val otherwise = current.otherwise
            val next = otherwise.singleOrNull() as? Conditional
            when {
                otherwise.isEmpty() -> break
                next != null -> {
                    line("} else if (${print(next.condition)}) {")
                    current = next
                }
                else -> {
                    line("} else {")
                    nested { statements(otherwise) }
                    break
                }
            }
        }
        line("}")
    }

    private fun print(expression: Expr): String = when (expression) {
        is FloatLiteral -> expression.value.glsl
        is IntLiteral ->
            // the literal is parsed before it is negated, and 2147483648 does not fit
            if (expression.value == Int.MIN_VALUE) "(-2147483647 - 1)" else expression.value.toString()
        is BoolLiteral -> expression.value.toString()
        is Variable -> expression.name.text
        is UniformReference -> uniformReference(expression.uniform)
        is BuiltInCall -> call(expression.function, expression.arguments)
        is FunctionCall -> call(expression.function.name.text, expression.arguments)
        is Construction -> call(expression.type.name.text, expression.arguments)
        is Unary -> {
            // `--x` is a decrement, while `-(-x)` is what it should be
            val operand = print(expression.operand)
            if (expression.operand.precedence <= UNARY) "${expression.operator}($operand)"
            else "${expression.operator}$operand"
        }
        is Binary -> {
            val precedence = expression.precedence
            val left = print(expression.left).parenthesizedIf(expression.left.precedence < precedence)
            // the right operand is never regrouped, because floating point is not associative
            val right = print(expression.right).parenthesizedIf(expression.right.precedence <= precedence)
            "$left ${expression.operator} $right"
        }
        is Ternary -> {
            val condition = print(expression.condition)
                .parenthesizedIf(expression.condition.precedence <= TERNARY)
            val then = print(expression.then).parenthesizedIf(expression.then.precedence <= TERNARY)
            val otherwise = print(expression.otherwise)
                .parenthesizedIf(expression.otherwise.precedence <= TERNARY)
            "$condition ? $then : $otherwise"
        }
        is Member -> print(expression.target)
            .parenthesizedIf(expression.target.precedence < POSTFIX) + ".${expression.name.text}"
        is Index -> print(expression.target)
            .parenthesizedIf(expression.target.precedence < POSTFIX) + "[${print(expression.index)}]"
        NoValue -> error("An expression without a value cannot be printed")
    }

    private fun call(function: String, arguments: List<Expr>): String =
        arguments.joinToString(", ", "$function(", ")") { print(it) }

    private fun String.parenthesizedIf(condition: Boolean) = if (condition) "($this)" else this

}

private val compoundOperators = setOf("+", "-", "*", "/")

private const val INDENT = "    "

private const val POSTFIX = 15
private const val UNARY = 14
private const val TERNARY = 2

private val binaryPrecedence = mapOf(
    "*" to 13, "/" to 13,
    "+" to 12, "-" to 12,
    "<<" to 11, ">>" to 11,
    "<" to 10, ">" to 10, "<=" to 10, ">=" to 10,
    "==" to 9, "!=" to 9,
    "&" to 8, "^" to 7, "|" to 6,
    "&&" to 5, "^^" to 4, "||" to 3
)

private val Expr.precedence: Int
    get() = when (this) {
        is FloatLiteral -> if (value.toRawBits() < 0) UNARY else POSTFIX
        is IntLiteral -> if (value < 0) UNARY else POSTFIX
        is Unary -> UNARY
        is Binary -> binaryPrecedence.getValue(operator)
        is Ternary -> TERNARY
        else -> POSTFIX
    }

internal val ShaderType.glsl: String
    get() = when (this) {
        ShaderType.Void -> "void"
        ShaderType.Bool -> "bool"
        ShaderType.Int -> "int"
        ShaderType.Float -> "float"
        ShaderType.Sampler2D -> "sampler2D"
        is ShaderType.Vector -> "vec$size"
        is ShaderType.Matrix -> "mat$size"
        is StructType -> name.text
    }

/** `Float.toString()` always has a decimal point, with an optional exponent, which is legal GLSL. */
internal val Float.glsl: String
    get() {
        check(!isNaN()) { "NaN has no literal" }
        return when {
            // there is no literal for it either, but the bits are guaranteed to be interpreted
            this == Float.POSITIVE_INFINITY -> "uintBitsToFloat(0x7F800000u)"
            this == Float.NEGATIVE_INFINITY -> "uintBitsToFloat(0xFF800000u)"
            else -> toString()
        }
    }
