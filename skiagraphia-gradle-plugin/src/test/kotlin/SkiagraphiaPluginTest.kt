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

package com.xemantic.skiagraphia.gradle

import com.xemantic.kotlin.test.assert
import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.testfixtures.ProjectBuilder
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.plugin.KotlinCompilation
import org.jetbrains.kotlin.gradle.tasks.AbstractKotlinCompile
import java.io.File
import kotlin.test.Test

class SkiagraphiaPluginTest {

    private val project: Project = ProjectBuilder.builder().build().also {
        it.pluginManager.apply("org.jetbrains.kotlin.multiplatform")
        it.pluginManager.apply("com.xemantic.skiagraphia")
    }

    private val plugin = project.plugins.getPlugin(SkiagraphiaPlugin::class.java)

    private val extension = project.extensions.getByType(SkiagraphiaExtension::class.java)

    private val kotlin = project.extensions.getByType(KotlinMultiplatformExtension::class.java)

    private val compilation: KotlinCompilation<*> = kotlin.jvm().compilations.getByName("main")

    @Test
    fun `should refer to the compiler plugin of this project`() {
        // when
        val artifact = plugin.getPluginArtifact()

        // then
        assert(artifact.groupId == "com.xemantic.skiagraphia")
        assert(artifact.artifactId == "skiagraphia-compiler-plugin")
        assert(!artifact.version.isNullOrEmpty())
    }

    @Test
    fun `should configure the compilation`() {
        // when
        plugin.applyToCompilation(compilation)

        // then
        val task = compilation.compileTaskProvider.get()
        assert("-Xfull-value-classes" in task.compilerOptions.freeCompilerArgs.get())
        assert(!task.isIncremental)
    }

    /** Compiling a klib has a switch of its own. */
    @Test
    fun `should disable incremental compilation of JS and Wasm`() {
        // given
        @OptIn(ExperimentalWasmDsl::class)
        val compilations = listOf(kotlin.js(), kotlin.wasmJs()).map { it.compilations.getByName("main") }

        // when
        compilations.forEach { plugin.applyToCompilation(it) }

        // then
        val incremental = compilations.map { it.compileTaskProvider.get() }.filter { it.isIncremental }
        assert(incremental.isEmpty())
    }

    /** What the task itself asks, while the public property is only a part of the answer. */
    private val Task.isIncremental: Boolean
        get() = AbstractKotlinCompile::class.java.methods
            .single { it.name.startsWith("isIncrementalCompilationEnabled") }
            .invoke(this) as Boolean

    @Test
    fun `should write shaders of each compilation to a separate directory`() {
        // when
        val options = plugin.applyToCompilation(compilation).get()

        // then
        val expected = File(project.layout.buildDirectory.get().asFile, "generated/skiagraphia/jvm/main")
        assert(options.single { it.key == "outputDirectory" }.value == expected.path)
        assert(expected in compilation.compileTaskProvider.get().outputs.files)
    }

    @Test
    fun `should write shaders to the configured directory`() {
        // given
        extension.outputDirectory.set(project.file("shaders"))

        // when
        val options = plugin.applyToCompilation(compilation).get()

        // then
        assert(options.single { it.key == "outputDirectory" }.value == project.file("shaders/jvm/main").path)
    }

    @Test
    fun `should replace vectors with scalars only when enabled`() {
        // given
        fun option() = plugin.applyToCompilation(compilation).get().single { it.key == "scalarReplacement" }.value

        // when
        val default = option()
        extension.scalarReplacement.set(true)
        val enabled = option()

        // then
        assert(default == "false")
        assert(enabled == "true")
    }

}
