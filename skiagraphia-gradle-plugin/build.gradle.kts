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

plugins {
    alias(libs.plugins.kotlin.jvm)
    `java-gradle-plugin`
    alias(libs.plugins.maven.publish)
    id("xemantic.skiagraphia.convention")
}

dependencies {
    // provided at runtime by the Kotlin Gradle plugin the consumer already applies; declaring it
    // as `implementation` would publish a hard dependency on this exact version and drag it onto
    // every consumer's buildscript classpath; the API artifact is not enough, because it does not
    // give access to incremental compilation
    compileOnly(libs.kotlin.gradle.plugin)
    testImplementation(libs.kotlin.gradle.plugin)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.xemantic.kotlin.test)
}

gradlePlugin {
    plugins {
        register("skiagraphia") {
            id = "com.xemantic.skiagraphia"
            implementationClass = "com.xemantic.skiagraphia.gradle.SkiagraphiaPlugin"
        }
    }
}

// the plugin has to find the compiler plugin of the same version
val generateCoordinates = tasks.register("generateCoordinates") {
    val group = provider { project.group.toString() }
    val version = provider { project.version.toString() }
    val directory = layout.buildDirectory.dir("generated/coordinates")
    inputs.property("group", group)
    inputs.property("version", version)
    outputs.dir(directory)
    doLast {
        directory.get().file("Coordinates.kt").asFile.writeText(
            """
            package com.xemantic.skiagraphia.gradle

            internal const val GROUP = "${group.get()}"
            internal const val VERSION = "${version.get()}"

            """.trimIndent()
        )
    }
}

kotlin.sourceSets.main {
    kotlin.srcDir(generateCoordinates)
}
