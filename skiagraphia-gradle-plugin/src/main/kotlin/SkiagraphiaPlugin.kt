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

import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Provider
import org.jetbrains.kotlin.gradle.plugin.FilesOptionKind
import org.jetbrains.kotlin.gradle.plugin.FilesSubpluginOption
import org.jetbrains.kotlin.gradle.plugin.KotlinCompilation
import org.jetbrains.kotlin.gradle.plugin.KotlinCompilerPluginSupportPlugin
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType
import org.jetbrains.kotlin.gradle.plugin.SubpluginArtifact
import org.jetbrains.kotlin.gradle.plugin.SubpluginOption
import org.jetbrains.kotlin.gradle.tasks.AbstractKotlinCompile
import org.jetbrains.kotlin.gradle.tasks.Kotlin2JsCompile

/** Configures the plugin, available as `skiagraphia { }`. */
interface SkiagraphiaExtension {

    /**
     * Where the compiler writes every shader as a file, in a subdirectory for each target and
     * compilation, e.g. `jvm/main`. By default, it is `generated/skiagraphia` in the build directory.
     */
    val outputDirectory: DirectoryProperty

}

/** Applies the compiler plugin to all the compilations of a Kotlin project. */
class SkiagraphiaPlugin : KotlinCompilerPluginSupportPlugin {

    override fun apply(target: Project) {
        target.extensions.create("skiagraphia", SkiagraphiaExtension::class.java)
            .outputDirectory.convention(target.layout.buildDirectory.dir("generated/skiagraphia"))
    }

    override fun isApplicable(kotlinCompilation: KotlinCompilation<*>): Boolean = true

    override fun getCompilerPluginId(): String = "com.xemantic.skiagraphia"

    override fun getPluginArtifact(): SubpluginArtifact = SubpluginArtifact(
        groupId = GROUP,
        artifactId = "skiagraphia-compiler-plugin",
        version = VERSION
    )

    override fun applyToCompilation(
        kotlinCompilation: KotlinCompilation<*>
    ): Provider<List<SubpluginOption>> {
        val project = kotlinCompilation.target.project
        val task = kotlinCompilation.compileTaskProvider
        task.configure {
            // vectors are value classes with many fields
            it.compilerOptions.freeCompilerArgs.add("-Xfull-value-classes")
            // a shader includes the functions it calls, also from the files which did not change,
            // but the body of a function is only available when its file is being compiled
            if (it is AbstractKotlinCompile<*>) it.incremental = false
            if (it is Kotlin2JsCompile) it.disableIncrementalKlib()
        }
        // the metadata of the common code is not compiled any further, so there are no shaders
        if (kotlinCompilation.platformType == KotlinPlatformType.common) {
            return project.provider { emptyList() }
        }
        val path = listOf(kotlinCompilation.target.targetName, kotlinCompilation.compilationName)
            .filter { it.isNotEmpty() }
            .joinToString("/")
        val directory = project.extensions.getByType(SkiagraphiaExtension::class.java)
            .outputDirectory.dir(path)
        task.configure {
            it.outputs.dir(directory).withPropertyName("skiagraphiaShaders")
        }
        return directory.map {
            // an output, so its location must not be an input of the task
            listOf(FilesSubpluginOption("outputDirectory", listOf(it.asFile), FilesOptionKind.INTERNAL))
        }
    }

    /**
     * JS and Wasm ignore [AbstractKotlinCompile.incremental] when they compile to a klib, there is
     * another property for it, which is internal, and the Gradle property which is behind it
     * belongs to the user and concerns all the projects.
     */
    private fun Kotlin2JsCompile.disableIncrementalKlib() {
        val setter = Kotlin2JsCompile::class.java.methods
            .firstOrNull { it.name.startsWith("setIncrementalJsKlib") }
            ?: error("This version of the Kotlin Gradle plugin is not supported by skiagraphia $VERSION")
        setter.invoke(this, false)
    }

}
