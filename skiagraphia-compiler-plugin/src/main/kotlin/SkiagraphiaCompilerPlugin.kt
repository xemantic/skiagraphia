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

import org.jetbrains.kotlin.backend.common.extensions.IrGenerationExtension
import org.jetbrains.kotlin.compiler.plugin.AbstractCliOption
import org.jetbrains.kotlin.compiler.plugin.CliOption
import org.jetbrains.kotlin.compiler.plugin.CommandLineProcessor
import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar
import org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.config.CompilerConfigurationKey
import org.jetbrains.kotlin.config.MessageCollectorAccess
import org.jetbrains.kotlin.config.messageCollector
import java.io.File

private const val PLUGIN_ID = "com.xemantic.skiagraphia"

private val outputDirectoryKey = CompilerConfigurationKey.create<File>("directory for generated shaders")

private val scalarReplacementKey = CompilerConfigurationKey.create<Boolean>("replace local vectors with floats")

@OptIn(ExperimentalCompilerApi::class)
class SkiagraphiaCommandLineProcessor : CommandLineProcessor {

    override val pluginId: String = PLUGIN_ID

    override val pluginOptions: Collection<AbstractCliOption> = listOf(
        CliOption(
            optionName = OUTPUT_DIRECTORY,
            valueDescription = "<path>",
            description = "Directory where every shader is written as a file, e.g. to run matc on it",
            required = false
        ),
        CliOption(
            optionName = SCALAR_REPLACEMENT,
            valueDescription = "<true|false>",
            description = "Whether to replace local vectors and matrices with floats, to not allocate them on the CPU",
            required = false
        )
    )

    override fun processOption(
        option: AbstractCliOption,
        value: String,
        configuration: CompilerConfiguration
    ) {
        when (option.optionName) {
            OUTPUT_DIRECTORY -> configuration.put(outputDirectoryKey, File(value))
            SCALAR_REPLACEMENT -> configuration.put(scalarReplacementKey, value.toBooleanStrict())
            else -> error("Unexpected option: ${option.optionName}")
        }
    }

    private companion object {
        const val OUTPUT_DIRECTORY = "outputDirectory"
        const val SCALAR_REPLACEMENT = "scalarReplacement"
    }

}

@OptIn(ExperimentalCompilerApi::class)
class SkiagraphiaCompilerPluginRegistrar : CompilerPluginRegistrar() {

    override val pluginId: String = PLUGIN_ID

    override val supportsK2: Boolean = true

    override fun ExtensionStorage.registerExtensions(configuration: CompilerConfiguration) {
        // the replacement is meant for the compiler itself, it does not accept the location of an IR element
        @OptIn(MessageCollectorAccess::class)
        val messageCollector = configuration.messageCollector
        IrGenerationExtension.registerExtension(
            SkiagraphiaIrGenerationExtension(
                messageCollector,
                configuration[outputDirectoryKey],
                configuration[scalarReplacementKey] ?: false
            )
        )
    }

}
