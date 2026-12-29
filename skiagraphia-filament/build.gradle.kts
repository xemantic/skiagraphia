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

import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.dokka)
    alias(libs.plugins.maven.publish)
    id("xemantic.skiagraphia.convention")
}

kotlin {

    explicitApi()

    compilerOptions {
        // required by anything compiled against the multi-field value classes of the math module
        freeCompilerArgs.add("-Xfull-value-classes")
    }

    @OptIn(ExperimentalAbiValidation::class)
    abiValidation()

    // only the platforms Filament itself runs on, hence fewer targets than the math module has

    jvm()

    js {
        browser()
        binaries.library()
    }

    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        browser()
        binaries.library()
    }

    macosArm64()
    iosSimulatorArm64()
    iosArm64()
    linuxX64()
    mingwX64()

    sourceSets {

        commonMain {
            dependencies {
                api(project(":skiagraphia-shader"))
            }
        }

        commonTest {
            dependencies {
                implementation(libs.kotlin.test)
                implementation(libs.xemantic.kotlin.test)
            }
        }

    }

}
