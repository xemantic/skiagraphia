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

@file:OptIn(ExperimentalWasmDsl::class)

import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.tasks.AbstractKotlinCompile
import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    id("xemantic.skiagraphia.convention")
}

// one target per compiler backend, which is what the compiler plugin depends on; this module is
// not published, it does what skiagraphia-gradle-plugin does in the project of a user
kotlin {

    compilerOptions {
        freeCompilerArgs.add("-Xfull-value-classes")
    }

    jvm()

    js {
        nodejs()
    }

    wasmJs {
        nodejs()
    }

    linuxX64()
    macosArm64()
    mingwX64()

    sourceSets {

        commonTest {
            dependencies {
                implementation(project(":skiagraphia-filament"))
                implementation(libs.kotlin.test)
                implementation(libs.xemantic.kotlin.test)
            }
        }

    }

}

// each compilation has its own classpath of compiler plugins
configurations.matching {
    it.name.startsWith("kotlinCompilerPluginClasspath") && it.name != "kotlinCompilerPluginClasspath"
}.configureEach {
    dependencies.add(project.dependencies.project(":skiagraphia-compiler-plugin"))
}

tasks.withType<AbstractKotlinCompile<*>>().configureEach {
    incremental = false
}

// also the tasks of Kotlin/Native, which are not AbstractKotlinCompile
tasks.withType<KotlinCompilationTask<*>>().matching { !it.name.endsWith("KotlinMetadata") }.configureEach {
    compilerOptions.freeCompilerArgs.addAll("-P", "plugin:com.xemantic.skiagraphia:scalarReplacement=true")
}
