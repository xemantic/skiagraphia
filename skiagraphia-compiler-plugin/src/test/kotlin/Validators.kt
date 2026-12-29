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

import java.io.File

/** Path of the reference compiler of GLSL, https://github.com/KhronosGroup/glslang */
internal const val GLSLANG = "SKIAGRAPHIA_GLSLANG"

/** Path of the material compiler of Filament, https://github.com/google/filament */
internal const val MATC = "SKIAGRAPHIA_MATC"

/**
 * Compiles a generated shader with the tool it is meant for, provided that an environment variable
 * tells where this tool is. It happens to everything what the tests generate.
 *
 * @throws IllegalStateException if the shader is rejected.
 */
internal fun validate(shader: File) {
    if (shader.extension == "mat") {
        val matc = System.getenv(MATC) ?: return
        val output = File.createTempFile("skiagraphia", ".filamat")
        try {
            validate(shader, matc, "-a", "all", "-p", "all", "-o", output.path, shader.path)
        } finally {
            output.delete()
        }
    } else {
        val glslang = System.getenv(GLSLANG) ?: return
        validate(shader, glslang, shader.path)
    }
}

private fun validate(shader: File, vararg command: String) {
    val process = ProcessBuilder(*command).redirectErrorStream(true).start()
    val output = process.inputStream.bufferedReader().readText()
    check(process.waitFor() == 0) { "$output\n${shader.readText()}" }
}
