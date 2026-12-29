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

import com.xemantic.skiagraphia.compiler.ShaderType.Bool
import com.xemantic.skiagraphia.compiler.ShaderType.Float
import com.xemantic.skiagraphia.compiler.ShaderType.Int
import com.xemantic.skiagraphia.compiler.ShaderType.Matrix
import com.xemantic.skiagraphia.compiler.ShaderType.Vector

/**
 * Functions added to a shader where an operation of Kotlin differs from the one of GLSL. They are
 * created on demand, and handed over to [onCreated] before any function calling them is complete.
 */
internal class SupportFunctions(private val onCreated: (Function) -> Unit) {

    private val functions = mutableMapOf<String, Function>()

    private fun function(
        name: String,
        returnType: ShaderType,
        vararg parameters: Variable,
        key: String = name,
        body: () -> List<Statement>
    ): Function = functions.getOrPut(key) {
        Function(Name(name), parameters.toList(), returnType).also {
            it.body = body()
            onCreated(it)
        }
    }

    /** `%` of GLSL is undefined when any of the operands is negative. */
    fun intRemainder(): Function {
        val a = Variable(Name("a"), Int)
        val b = Variable(Name("b"), Int)
        return function("remainder", Int, a, b) {
            listOf(Return(a - a / b * b))
        }
    }

    /** `Int.mod()`, which takes the sign of the divisor. */
    fun intModulus(): Function {
        val a = Variable(Name("a"), Int)
        val b = Variable(Name("b"), Int)
        return function("modulus", Int, a, b) {
            val r = Variable(Name("r"), Int)
            val zero = IntLiteral(0)
            val differentSigns = Binary(
                "!=", Binary("<", r, zero, Bool), Binary("<", b, zero, Bool), Bool
            )
            listOf(
                Declaration(r, a - a / b * b),
                Return(Ternary(Binary("!=", r, zero, Bool) and differentSigns, r + b, r))
            )
        }
    }

    /** There is no `%` for floats, and `mod()` takes the sign of the divisor. */
    fun floatRemainder(): Function {
        val x = Variable(Name("x"), Float)
        val y = Variable(Name("y"), Float)
        return function("floatRemainder", Float, x, y) {
            listOf(Return(x - y * BuiltInCall("trunc", listOf(x / y), Float)))
        }
    }

    /** `pow()` is undefined for a negative base, while Kotlin allows it with an `Int` exponent. */
    fun intPower(): Function {
        val x = Variable(Name("x"), Float)
        val n = Variable(Name("n"), Int)
        return function("intPower", Float, x, n) {
            val power = Variable(Name("power"), Float)
            val isOdd = Binary("!=", Binary("&", n, IntLiteral(1), Int), IntLiteral(0), Bool)
            listOf(
                Conditional(
                    Binary("==", n, IntLiteral(0), Bool),
                    listOf(Return(FloatLiteral(1f))),
                    emptyList()
                ),
                Declaration(
                    power,
                    BuiltInCall(
                        "pow",
                        listOf(
                            BuiltInCall("abs", listOf(x), Float),
                            BuiltInCall("float", listOf(n), Float)
                        ),
                        Float
                    )
                ),
                Return(
                    Ternary(
                        Binary("<", x, FloatLiteral(0f), Bool) and isOdd,
                        Unary("-", power, Float),
                        power
                    )
                )
            )
        }
    }

    /**
     * Compares the way `equals()` of vectors and matrices does it: a `NaN` equals a `NaN`, unlike
     * in case of the `==` operator of GLSL.
     */
    fun equality(type: ShaderType): Function {
        val a = Variable(Name("a"), type)
        val b = Variable(Name("b"), type)
        return function("isSame", Bool, a, b, key = "isSame$type") {
            fun compare(count: kotlin.Int, component: ShaderType, item: (Expr, kotlin.Int) -> Expr) =
                (0 until count)
                    .map<kotlin.Int, Expr> { index ->
                        FunctionCall(equality(component), listOf(item(a, index), item(b, index)))
                    }
                    .reduce { left, right -> left and right }
            listOf(
                Return(
                    when (type) {
                        is Vector -> compare(type.size, Float) { target, index ->
                            Member(target, Name("xyzw"[index].toString(), "xyzw"[index].toString()), Float)
                        }
                        is Matrix -> compare(type.size, Vector(type.size)) { target, index ->
                            Index(target, IntLiteral(index), Vector(type.size))
                        }
                        else -> Binary(
                            "||",
                            Binary("==", a, b, Bool),
                            BuiltInCall("isnan", listOf(a), Bool) and BuiltInCall("isnan", listOf(b), Bool),
                            Bool
                        )
                    }
                )
            )
        }
    }

}

private operator fun Expr.plus(other: Expr) = Binary("+", this, other, type)

private operator fun Expr.minus(other: Expr) = Binary("-", this, other, type)

private operator fun Expr.times(other: Expr) = Binary("*", this, other, type)

private operator fun Expr.div(other: Expr) = Binary("/", this, other, type)

private infix fun Expr.and(other: Expr): Expr = Binary("&&", this, other, Bool)
