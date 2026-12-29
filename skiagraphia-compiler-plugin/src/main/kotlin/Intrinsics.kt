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
import org.jetbrains.kotlin.ir.expressions.IrCall
import org.jetbrains.kotlin.ir.expressions.IrConst
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI
import org.jetbrains.kotlin.ir.util.kotlinFqName

/**
 * Translates what comes from the Kotlin stdlib and from the libraries of this project, according
 * to the name and the types, because their bodies are either not available or not what a GPU needs.
 */
@OptIn(UnsafeDuringIrConstructionAPI::class)
internal class Intrinsics(private val lowering: ShaderLowering) {

    private val support get() = lowering.support

    /** Returns `null` if there is no intrinsic with such a [name]. */
    fun translate(name: String, call: IrCall): Expr? {
        val simpleName = name.substringAfterLast('.')
        return when (name.substringBeforeLast('.', "")) {
            "kotlin.internal.ir" -> irBuiltIn(simpleName, call)
            "kotlin.Float", "kotlin.Int" -> numeric(simpleName, call)
            "kotlin.Double" -> double(simpleName, call)
            "kotlin.Boolean" -> boolean(simpleName, call)
            in vectorAndMatrixNames -> vectorMember(simpleName, call)
            MATH -> library(simpleName, call)
            FILAMENT -> filament(simpleName, call)
            "kotlin.math" -> kotlinMath(simpleName, call)
            "kotlin.ranges" -> range(simpleName, call)
            "kotlin.ranges.IntRange", "kotlin.ranges.ClosedRange", "kotlin.ranges.ClosedFloatingPointRange",
            "kotlin.ranges.OpenEndRange" -> if (simpleName == "contains") contains(call) else null
            "kotlin.comparisons" -> comparison(simpleName, call)
            "kotlin" -> kotlin(simpleName, call)
            SHADER, "$SHADER.Sampler2D" -> shader(simpleName, call)
            else -> null
        }
    }

    /** Creates a vector or a matrix, returns `null` for any other class. */
    fun construct(className: String, call: IrConstructorCall): Expr? {
        val type = call.type.builtInTypeOrNull()
        if (type !is Vector && type !is Matrix) return null
        check(className.startsWith(MATH))
        return BuiltInCall(type.glsl, operands(call.arguments), type)
    }

    private fun operands(arguments: List<IrExpression?>): List<Expr> = lowering.operands(arguments.map { it!! })

    private fun IrCall.operands(): List<Expr> = operands(arguments)

    private fun IrCall.shaderType(): ShaderType = lowering.typeOf(type, this)

    private fun IrCall.builtIn(function: String): Expr = BuiltInCall(function, operands(), shaderType())

    /** Kotlin converts the operand of a mixed operation itself, GLSL ES does not. */
    private fun Expr.asFloat(): Expr = when {
        this is IntLiteral -> FloatLiteral(value.toFloat())
        type == Int -> BuiltInCall("float", listOf(this), Float)
        else -> this
    }

    private fun arithmetic(operator: String, left: Expr, right: Expr, type: ShaderType): Expr =
        if (type == Int) Binary(operator, left, right, type)
        else Binary(operator, left.asFloat(), right.asFloat(), type)

    private fun irBuiltIn(name: String, call: IrCall): Expr? = when (name) {
        "less" -> compare("<", call)
        "lessOrEqual" -> compare("<=", call)
        "greater" -> compare(">", call)
        "greaterOrEqual" -> compare(">=", call)
        "EQEQ", "ieee754equals" -> equality(call)
        "EQEQEQ" -> unsupported(call, "There is no identity in a shader, use == instead of ===")
        "CHECK_NOT_NULL" -> unsupported(call, "There is no null in a shader")
        else -> null
    }

    private fun compare(operator: String, call: IrCall): Expr {
        val (left, right) = call.operands()
        return arithmetic(operator, left, right, Bool)
            .takeIf { left.type == Float || right.type == Float }
            ?: Binary(operator, left, right, Bool)
    }

    private fun equality(call: IrCall): Expr {
        val (left, right) = call.operands()
        if (left.type != right.type) unsupported(call, "Values of different types cannot be compared in a shader")
        return when (left.type) {
            Bool, Int, Float -> Binary("==", left, right, Bool)
            is Vector, is Matrix -> FunctionCall(support.equality(left.type), listOf(left, right))
            else -> unsupported(call, "Only numbers, vectors and matrices can be compared in a shader, compare the properties instead")
        }
    }

    private fun numeric(name: String, call: IrCall): Expr? = when (name) {
        "plus" -> binary("+", call)
        "minus" -> binary("-", call)
        "times" -> binary("*", call)
        "div" -> binary("/", call)
        "rem" -> {
            val (left, right) = call.operands()
            if (call.shaderType() == Int) FunctionCall(support.intRemainder(), listOf(left, right))
            else FunctionCall(support.floatRemainder(), listOf(left.asFloat(), right.asFloat()))
        }
        "unaryPlus" -> call.operands().single()
        "unaryMinus" -> negate(call.operands().single())
        "inc", "dec" -> call.operands().single().let { value ->
            val one = if (value.type == Int) IntLiteral(1) else FloatLiteral(1f)
            Binary(if (name == "inc") "+" else "-", value, one, value.type)
        }
        "toFloat", "toDouble" -> call.operands().single().asFloat()
        "toInt" -> call.operands().single().let { if (it.type == Int) it else BuiltInCall("int", listOf(it), Int) }
        "and" -> binary("&", call)
        "or" -> binary("|", call)
        "xor" -> binary("^", call)
        "inv" -> Unary("~", call.operands().single(), Int)
        "shl" -> shift(call) { value, count -> Binary("<<", value, count, Int) }
        "shr" -> shift(call) { value, count -> Binary(">>", value, count, Int) }
        "ushr" -> shift(call) { value, count ->
            // only the shift of an unsigned value fills with zeros
            BuiltInCall("int", listOf(Binary(">>", BuiltInCall("uint", listOf(value), Int), count, Int)), Int)
        }
        "equals", "compareTo" -> unsupported(call, "Use an operator like == or < instead of '$name()' in a shader")
        "toLong", "toShort", "toByte" -> {
            call.shaderType()
            null
        }
        else -> null
    }

    private fun negate(value: Expr): Expr = when (value) {
        is FloatLiteral -> FloatLiteral(-value.value)
        is IntLiteral -> IntLiteral(-value.value)
        else -> Unary("-", value, value.type)
    }

    private fun binary(operator: String, call: IrCall): Expr {
        val type = call.shaderType()
        val (left, right) = call.operands()
        return arithmetic(operator, left, right, type)
    }

    /** Kotlin takes only 5 bits of the distance into account, GLSL leaves more than that undefined. */
    private fun shift(call: IrCall, shifted: (Expr, Expr) -> Expr): Expr {
        val (value, distance) = call.operands()
        return shifted(
            value,
            if (distance is IntLiteral) IntLiteral(distance.value and 31)
            else Binary("&", distance, IntLiteral(31), Int)
        )
    }

    /** Calculates constants the way Kotlin does, and rounds only the result. */
    private fun double(name: String, call: IrCall): Expr? {
        val constant = if (name == "toFloat") call.arguments[0] else call
        return constantDouble(constant)?.let { lowering.floatLiteral(it, call) } ?: numeric(name, call)
    }

    private fun constantDouble(expression: IrExpression?): Double? = when (expression) {
        is IrConst -> (expression.value as? Number)?.toDouble()
        is IrCall -> {
            val name = expression.symbol.owner.kotlinFqName.asString()
            val operands = expression.arguments.map { constantDouble(it) }
            if (!name.startsWith("kotlin.Double.") || operands.any { it == null }) null
            else when (name.removePrefix("kotlin.Double.")) {
                "plus" -> operands[0]!! + operands[1]!!
                "minus" -> operands[0]!! - operands[1]!!
                "times" -> operands[0]!! * operands[1]!!
                "div" -> operands[0]!! / operands[1]!!
                "unaryMinus" -> -operands[0]!!
                else -> null
            }
        }
        else -> null
    }

    private fun boolean(name: String, call: IrCall): Expr? = when (name) {
        "not" -> not(call.operands().single())
        "and" -> logical("&&", call)
        "or" -> logical("||", call)
        "xor" -> logical("^^", call)
        else -> null
    }

    /** Both sides are always evaluated in Kotlin, which makes no difference, as they are pure. */
    private fun logical(operator: String, call: IrCall): Expr {
        val (left, right) = call.operands()
        return Binary(operator, left, right, Bool)
    }

    private fun vectorMember(name: String, call: IrCall): Expr? = when (name) {
        "plus" -> vectorOperation("+", call)
        "minus" -> vectorOperation("-", call)
        "times" -> vectorOperation("*", call)
        "div" -> vectorOperation("/", call)
        "unaryMinus" -> negate(call.operands().single())
        "get" -> index(call)
        else -> component(name, call)
    }

    private fun vectorOperation(operator: String, call: IrCall): Expr {
        val (left, right) = call.operands()
        return Binary(operator, left, right, call.shaderType())
    }

    private fun index(call: IrCall): Expr {
        val (target, index) = call.operands()
        val size = when (val type = target.type) {
            is Vector -> type.size
            is Matrix -> type.size
            else -> error("Only vectors and matrices have an index")
        }
        if (index is IntLiteral && index.value !in 0..<size) {
            unsupported(call, "The index ${index.value} is out of bounds, it has to be less than $size")
        }
        return Index(target, index, call.shaderType())
    }

    private val componentName = Regex("^<get-([xyzwrgbastpq]{1,4})>$")

    /** Swizzles, single components included. */
    private fun component(name: String, call: IrCall): Expr? {
        val component = componentName.find(name)?.groupValues?.get(1) ?: return null
        return Member(call.operands().single(), Name(component, component), call.shaderType())
    }

    private fun library(name: String, call: IrCall): Expr? = when (name) {
        in sameInGlsl -> call.builtIn(name)
        in conversions -> call.operands().single()
        in factories -> call.builtIn(call.shaderType().glsl)
        "plus" -> vectorOperation("+", call)
        "minus" -> vectorOperation("-", call)
        "times" -> vectorOperation("*", call)
        "div" -> vectorOperation("/", call)
        // a half goes to the even number, while it is up to the GPU in case of round()
        "round" -> call.builtIn("roundEven")
        else -> component(name, call)
    }

    /** The functions which Filament adds to GLSL, a shader which is not a material needs them expanded. */
    private fun filament(name: String, call: IrCall): Expr? {
        if (name in onlyInFilamentFragment && lowering.isFilament && !lowering.isFragment) unsupported(
            call, "$name() is available only in the fragment stage of a Filament material"
        )
        return when {
            name !in filamentFunctions -> null
            lowering.isFilament -> call.builtIn(name)
            else -> expanded(name, call)
        }
    }

    private fun expanded(name: String, call: IrCall): Expr {
        val operands = call.operands()
        val operand = operands.first()
        return when (name) {
            "saturate" -> saturated(operand)
            "sq" -> lowering.atom(operand).let { it * it }
            "pow4" -> squareOf(operand).let { it * it }
            "pow5" -> lowering.atom(operand).let { x -> squareOf(x).let { it * it * x } }
            "max3" -> reducedComponents("max", operand)
            "min3" -> reducedComponents("min", operand)
            "mulMat4x4Float3" -> transformed(operands, 1f)
            "mulMat3x3Float3" -> Member(transformed(operands, 0f), Name("xyz", "xyz"), Vector(3))
            "luminance" -> BuiltInCall("dot", listOf(operand, vector(0.2126f, 0.7152f, 0.0722f)), Float)
            "ycbcrToRgb" -> Member(
                Binary(
                    "*", BuiltInCall("mat4", ycbcrToRgb.map(::FloatLiteral), Matrix(4)),
                    BuiltInCall("vec4", operands + FloatLiteral(1f), Vector(4)), Vector(4)
                ),
                Name("rgb", "rgb"), Vector(3)
            )
            "inverseTonemap" -> inverseFilmic(saturated(operand))
            "inverseTonemapSRGB" -> inverseFilmic(
                BuiltInCall("pow", listOf(saturated(operand), vector(2.2f)), Vector(3))
            )
            else -> error("Missing expansion of $name()")
        }
    }

    private fun saturated(x: Expr): Expr = BuiltInCall("clamp", listOf(x, FloatLiteral(0f), FloatLiteral(1f)), x.type)

    private fun squareOf(operand: Expr): Expr = lowering.atom(operand).let { lowering.spill(it * it, "x2") }

    private fun reducedComponents(function: String, operand: Expr): Expr = lowering.atom(operand).let { v ->
        BuiltInCall(
            function,
            listOf(v.component("x"), BuiltInCall(function, listOf(v.component("y"), v.component("z")), Float)),
            Float
        )
    }

    private fun vector(vararg components: kotlin.Float): Expr =
        BuiltInCall("vec3", components.map(::FloatLiteral), Vector(3))

    private fun inverseFilmic(color: Expr): Expr {
        val x = lowering.atom(color)
        fun operation(operator: String, left: Expr, right: Expr) = Binary(operator, left, right, Vector(3))
        fun scaled(factor: kotlin.Float) = operation("*", FloatLiteral(factor), x)
        val discriminant = operation(
            "-", operation("+", FloatLiteral(0.0009f), scaled(1.3702f)), operation("*", scaled(1.0127f), x)
        )
        return operation(
            "/",
            operation(
                "-", operation("-", FloatLiteral(0.03f), scaled(0.59f)),
                BuiltInCall("sqrt", listOf(discriminant), Vector(3))
            ),
            operation("+", FloatLiteral(-5.02f), scaled(4.86f))
        )
    }

    private fun Expr.component(name: String): Expr = Member(this, Name(name, name), Float)

    private operator fun Expr.times(other: Expr): Expr = Binary("*", this, other, type)

    private fun transformed(operands: List<Expr>, w: kotlin.Float): Expr {
        val (matrix, vector) = operands
        return Binary(
            "*", matrix, BuiltInCall("vec4", listOf(vector, FloatLiteral(w)), Vector(4)), Vector(4)
        )
    }

    private fun kotlinMath(name: String, call: IrCall): Expr? = when (name) {
        "sin", "cos", "tan", "asin", "acos", "atan", "sinh", "cosh", "tanh", "asinh", "acosh", "atanh",
        "sqrt", "exp", "log2", "abs", "sign", "floor", "ceil", "min", "max" -> call.builtIn(name)
        "<get-absoluteValue>" -> call.builtIn("abs")
        "<get-sign>" -> call.builtIn("sign")
        "atan2" -> call.builtIn("atan")
        "truncate" -> call.builtIn("trunc")
        "round" -> call.builtIn("roundEven")
        "ln" -> call.builtIn("log")
        "log10" -> logarithm(call.operands().single(), FloatLiteral(10f))
        "log" -> call.operands().let { (x, base) -> logarithm(x, base) }
        "pow" -> power(call)
        "hypot" -> BuiltInCall("length", listOf(BuiltInCall("vec2", call.operands(), Vector(2))), Float)
        "cbrt" -> lowering.atom(call.operands().single()).let { x ->
            BuiltInCall("sign", listOf(x), Float) *
                    BuiltInCall("pow", listOf(BuiltInCall("abs", listOf(x), Float), FloatLiteral(1f / 3f)), Float)
        }
        "roundToInt" -> {
            // a half goes up here, also when it is negative
            val shifted = Binary("+", call.operands().single(), FloatLiteral(0.5f), Float)
            BuiltInCall("int", listOf(BuiltInCall("floor", listOf(shifted), Float)), Int)
        }
        else -> null
    }

    private fun logarithm(x: Expr, base: Expr): Expr = Binary(
        "/", BuiltInCall("log", listOf(x), Float), BuiltInCall("log", listOf(base), Float), Float
    )

    private fun power(call: IrCall): Expr {
        val (x, exponent) = call.operands()
        if (exponent.type != Int) return BuiltInCall("pow", listOf(x, exponent), Float)
        return when ((exponent as? IntLiteral)?.value) {
            1 -> x
            2, 3, 4 -> {
                val factor = lowering.atom(x)
                List(exponent.value) { factor }.reduce { left, right -> left * right }
            }
            else -> FunctionCall(support.intPower(), listOf(x, exponent))
        }
    }

    private fun range(name: String, call: IrCall): Expr? = when (name) {
        "coerceIn" -> if (call.arguments.size == 3) call.builtIn("clamp") else unsupported(
            call, "Pass the bounds to coerceIn() separately in a shader, or use clamp()"
        )
        "coerceAtLeast" -> call.builtIn("max")
        "coerceAtMost" -> call.builtIn("min")
        "contains" -> contains(call)
        else -> null
    }

    /** `x in a..b` */
    private fun contains(call: IrCall): Expr {
        val range = call.arguments[0] as? IrCall
        val isInclusive = when (range?.symbol?.owner?.name?.asString()) {
            "rangeTo" -> true
            "rangeUntil", "until" -> false
            else -> unsupported(call, "Only a range created in place, like 'x in 0f..1f', can be used in a shader")
        }
        val (start, end, element) = operands(range.arguments + call.arguments[1])
        if (element.type != start.type || element.type != end.type) {
            unsupported(call, "The range has to be of the same type as the value")
        }
        val value = lowering.atom(element)
        return Binary(
            "&&",
            Binary(">=", value, start, Bool),
            Binary(if (isInclusive) "<=" else "<", value, end, Bool),
            Bool
        )
    }

    private fun comparison(name: String, call: IrCall): Expr? {
        val function = when (name) {
            "maxOf" -> "max"
            "minOf" -> "min"
            else -> return null
        }
        val type = call.shaderType()
        if (call.arguments.any { it?.type?.builtInTypeOrNull() != type }) return null
        return call.operands().reduce { left, right -> BuiltInCall(function, listOf(left, right), type) }
    }

    private fun kotlin(name: String, call: IrCall): Expr? = when (name) {
        "isNaN" -> call.builtIn("isnan")
        "isInfinite" -> call.builtIn("isinf")
        "isFinite" -> lowering.atom(call.operands().single()).let { x ->
            Binary(
                "&&",
                not(BuiltInCall("isnan", listOf(x), Bool)),
                not(BuiltInCall("isinf", listOf(x), Bool)),
                Bool
            )
        }
        "mod" -> if (call.shaderType() == Int) FunctionCall(support.intModulus(), call.operands()) else call.builtIn("mod")
        else -> null
    }

    private fun shader(name: String, call: IrCall): Expr? = when (name) {
        "texture", "sample" -> call.builtIn("texture")
        "textureLod", "sampleLod" -> call.builtIn("textureLod")
        "discard" -> {
            if (!lowering.isFragment) unsupported(call, "Only a fragment can be discarded, not a vertex")
            lowering.emit(Discard)
            NoValue
        }
        else -> null
    }

}

/** They do what the constructors do, see [Intrinsics.construct]. */
private val factories = vectorAndMatrixNames.map { it.substringAfterLast('.').lowercase() }.toSet()

/** They only change the precision, which is always the same on the GPU. */
private val conversions = vectorAndMatrixNames.map { "to" + it.substringAfterLast('.') }.toSet()

/** Functions of the math library which are named after the ones of GLSL and accept the same types. */
private val sameInGlsl = setOf(
    "abs", "sign", "floor", "ceil", "trunc", "fract", "mod", "min", "max", "clamp", "mix", "step", "smoothstep",
    "pow", "exp", "log", "exp2", "log2", "sqrt", "inversesqrt",
    "dot", "cross", "length", "distance", "normalize", "faceforward", "reflect", "refract",
    "matrixCompMult", "transpose", "determinant", "inverse",
    "radians", "degrees", "sin", "cos", "tan", "asin", "acos", "atan",
    "sinh", "cosh", "tanh", "asinh", "acosh", "atanh"
)

private val onlyInFilamentFragment = setOf("luminance", "ycbcrToRgb", "inverseTonemap", "inverseTonemapSRGB")

private val filamentFunctions = onlyInFilamentFragment +
        setOf("saturate", "sq", "pow4", "pow5", "max3", "min3", "mulMat4x4Float3", "mulMat3x3Float3")

private val ycbcrToRgb = listOf(
    1f, 1f, 1f, 0f,
    0f, -0.3441f, 1.772f, 0f,
    1.402f, -0.7141f, 0f, 0f,
    -0.701f, 0.5291f, -0.886f, 1f
)
