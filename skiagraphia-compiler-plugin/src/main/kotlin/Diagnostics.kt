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

import org.jetbrains.kotlin.cli.common.messages.CompilerMessageLocation
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSeverity
import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.declarations.IrFile

/** Kotlin which cannot be translated, found at the [element]. */
internal class UnsupportedKotlinException(
    val element: IrElement,
    message: String
) : Exception(message)

/** Thrown when what is missing results from an error which was reported already. */
internal class AlreadyReportedException : Exception()

internal fun unsupported(element: IrElement, message: String): Nothing =
    throw UnsupportedKotlinException(element, message)

internal class Diagnostics(private val messageCollector: MessageCollector) {

    /** The same function may be translated more than once, e.g. for both stages of a material. */
    private val reported = mutableSetOf<Triple<String, Int, String>>()

    var errorCount: Int = 0
        private set

    /**
     * Reports an error.
     *
     * @param fallback the element to point at when the [element] comes from the compiler instead
     *   of the source code.
     */
    fun error(message: String, file: IrFile, element: IrElement, fallback: IrElement? = null) {
        errorCount++
        val offset = sequenceOf(element, fallback).filterNotNull()
            .map { it.startOffset }
            .firstOrNull { it >= 0 } ?: 0
        val entry = file.fileEntry
        if (!reported.add(Triple(entry.name, offset, message))) return
        messageCollector.report(
            CompilerMessageSeverity.ERROR,
            message,
            CompilerMessageLocation.create(
                entry.name,
                // the entry counts from 0
                entry.getLineNumber(offset) + 1,
                entry.getColumnNumber(offset) + 1,
                null
            )
        )
    }

}
