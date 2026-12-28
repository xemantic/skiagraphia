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

import org.jetbrains.kotlin.cli.common.ExitCode
import org.jetbrains.kotlin.cli.common.arguments.parseCommandLineArguments
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSeverity
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSourceLocation
import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
import org.jetbrains.kotlin.config.Services
import org.jetbrains.org.objectweb.asm.ClassReader
import org.jetbrains.org.objectweb.asm.ClassVisitor
import org.jetbrains.org.objectweb.asm.MethodVisitor
import org.jetbrains.org.objectweb.asm.Opcodes
import java.io.File
import kotlin.io.path.createTempDirectory

/** All in one line, so that the lines in messages are easy to correct. */
private val IMPORTS = "import com.xemantic.skiagraphia.math.*;" +
        " import com.xemantic.skiagraphia.shader.*;" +
        " import com.xemantic.skiagraphia.filament.*;" +
        // the vector overloads share these names
        listOf(
            "PI", "abs", "asin", "atan2", "cbrt", "ceil", "cos", "exp", "expm1", "floor", "hypot", "ln", "log",
            "log10", "log2", "max", "min", "pow", "round", "roundToInt", "sin", "sqrt", "tan", "truncate"
        ).joinToString("") { " import kotlin.math.$it;" }

/**
 * The outcome of compiling Kotlin with the plugin.
 *
 * @param errors in the form of `line:column message`, the line refers to the source as passed.
 * @param shaders the written files by name.
 */
internal class Compilation(
    val errors: List<String>,
    val shaders: Map<String, String>,
    private val classes: Map<String, ByteArray>
) {

    /** Calls the top level function `result()` of the compiled code. */
    fun run(): Any? {
        val loader = object : ClassLoader(Compilation::class.java.classLoader) {
            override fun findClass(name: String): Class<*> {
                val code = classes[name] ?: throw ClassNotFoundException(name)
                return defineClass(name, code, 0, code.size)
            }
        }
        return loader.loadClass("SourceKt").getMethod("result").invoke(null)
    }

    /** How many vectors and matrices the code of the functions in the file creates. */
    fun countCreatedVectors(): Int {
        var count = 0
        ClassReader(classes.getValue("SourceKt")).accept(object : ClassVisitor(Opcodes.API_VERSION) {
            override fun visitMethod(
                access: Int, name: String, descriptor: String, signature: String?, exceptions: Array<String>?
            ) = object : MethodVisitor(Opcodes.API_VERSION) {
                override fun visitTypeInsn(opcode: Int, type: String) {
                    if (opcode == Opcodes.NEW && type.startsWith("com/xemantic/skiagraphia/math/")) count++
                }
            }
        }, 0)
        return count
    }

}

internal fun compile(source: String, scalarReplacement: Boolean = false): Compilation {
    val directory = createTempDirectory("skiagraphia").toFile()
    try {
        val file = File(directory, "source.kt").apply { writeText("$IMPORTS\n$source") }
        val classes = File(directory, "classes")
        val output = File(directory, "shaders")
        val errors = mutableListOf<String>()
        val collector = object : MessageCollector {
            override fun clear() = errors.clear()
            override fun hasErrors() = errors.isNotEmpty()
            override fun report(
                severity: CompilerMessageSeverity,
                message: String,
                location: CompilerMessageSourceLocation?
            ) {
                if (severity.isError) {
                    errors += if (location == null) message
                    else "${location.line - 1}:${location.column} $message"
                }
            }
        }
        val compiler = K2JVMCompiler()
        val arguments = compiler.createArguments().apply {
            freeArgs = listOf(file.path)
            destination = classes.path
            classpath = System.getProperty("java.class.path")
            noStdlib = true
            noReflect = true
            pluginClasspaths = pluginClasspath
            pluginOptions = arrayOf(
                "plugin:com.xemantic.skiagraphia:outputDirectory=${output.path}",
                "plugin:com.xemantic.skiagraphia:scalarReplacement=$scalarReplacement"
            )
        }
        parseCommandLineArguments(
            // the inline functions of the math library do not fit into older bytecode
            listOf("-Xfull-value-classes", "-jvm-target", "17"), arguments
        )
        val exitCode = compiler.exec(collector, Services.EMPTY, arguments)
        if (exitCode != ExitCode.OK && errors.isEmpty()) error("The compiler failed: $exitCode")
        val shaders = output.listFiles().orEmpty().sorted().associate { it.name to it.readText() }
        output.listFiles().orEmpty().forEach(::validate)
        val code = classes.walk().filter { it.extension == "class" }.associate {
            it.relativeTo(classes).path.removeSuffix(".class").replace(File.separatorChar, '.') to it.readBytes()
        }
        return Compilation(errors, shaders, code)
    } finally {
        directory.deleteRecursively()
    }
}

/** The classes and the service files of the plugin, the way Gradle passes them to the tests. */
private val pluginClasspath: Array<String> by lazy {
    val services = "META-INF/services/org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar"
    val loader = Compilation::class.java.classLoader
    val resources = loader.getResources(services).toList()
        .first { "SkiagraphiaCompilerPluginRegistrar" in it.readText() }
    val classes = SkiagraphiaCompilerPluginRegistrar::class.java.protectionDomain.codeSource.location
    arrayOf(
        File(classes.toURI()).path,
        File(resources.toURI()).path.removeSuffix("/$services")
    )
}

/** Compiles a source with a single shader. */
internal fun translate(source: String): String {
    val compilation = compile(source)
    check(compilation.errors.isEmpty()) { compilation.errors.joinToString("\n") }
    return compilation.shaders.values.single()
}

/**
 * Translates the [body] of a fragment shader having the uniforms `i`, `x`, `b`, `v`, `m`, and
 * returns the functions, `main()` included.
 */
internal fun translateBody(body: String, declarations: String = ""): String =
    translate(fragmentShader(body, declarations))
        .substringAfter("out vec4 fragColor;\n\n")

internal fun errorsInBody(body: String, declarations: String = ""): List<String> =
    compile(fragmentShader(body, declarations)).errors.map { error ->
        val line = error.substringBefore(':').toInt()
        "${line - 1}:${error.substringAfter(':')}"
    }

private fun fragmentShader(body: String, declarations: String) =
    // the body starts at the second line
    "class Subject(@Uniform val i: Int, @Uniform val x: Float, @Uniform val b: Boolean," +
            " @Uniform val v: Vec3f, @Uniform val m: Mat4f) : FragmentShader<Unit> {" +
            " override fun main(input: Unit): Vec4 {\n${body.trimIndent()}\n}\n}\n${declarations.trimIndent()}"

/** Translates an [expression] using the same uniforms as [translateBody]. */
internal fun translateExpression(expression: String): String =
    translateBody("val result = $expression\nreturn Vec4f(1f).toVec4()")
        .substringAfter(" result = ")
        .substringBefore(";\n")
