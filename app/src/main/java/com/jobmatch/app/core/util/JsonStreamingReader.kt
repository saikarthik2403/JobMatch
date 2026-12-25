package com.jobmatch.app.core.util

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets

/**
 * Streams elements of a JSON array under [arrayKey] inside a top-level JSON object
 * without buffering the entire response in memory. Stops reading as soon as [maxItems]
 * items are decoded.
 */
object JsonStreamingReader {

    fun <T> streamArrayField(
        inputStream: InputStream,
        arrayKey: String,
        maxItems: Int,
        json: Json,
        deserializer: DeserializationStrategy<T>,
        onItem: (T) -> Unit
    ): Int {
        if (maxItems <= 0) return 0
        var totalDecoded = 0
        BufferedReader(InputStreamReader(inputStream, StandardCharsets.UTF_8), 16 * 1024).use { reader ->
            if (!seekToArrayStart(reader, arrayKey)) return 0
            while (totalDecoded < maxItems) {
                val nextChar = readNextNonWhitespace(reader) ?: break
                when (nextChar) {
                    ',' -> continue
                    ']' -> break
                    '{' -> {
                        val objJson = readJsonObjectString(reader) ?: break
                        val decoded = json.decodeFromString(deserializer, objJson)
                        onItem(decoded)
                        totalDecoded++
                    }
                    else -> skipValue(reader, nextChar)
                }
            }
        }
        return totalDecoded
    }

    private fun seekToArrayStart(reader: BufferedReader, targetKey: String): Boolean {
        val first = readNextNonWhitespace(reader) ?: return false
        if (first != '{') return false

        while (true) {
            val ch = readNextNonWhitespace(reader) ?: return false
            when (ch) {
                ',' -> continue
                '}' -> return false
                '"' -> {
                    val key = readJsonString(reader) ?: return false
                    val colon = readNextNonWhitespace(reader) ?: return false
                    if (colon != ':') return false
                    val valStart = readNextNonWhitespace(reader) ?: return false
                    if (key == targetKey && valStart == '[') {
                        return true
                    }
                    skipValue(reader, valStart)
                }
                else -> return false
            }
        }
    }

    private fun readJsonObjectString(reader: BufferedReader): String? {
        val sb = StringBuilder(2048)
        sb.append('{')
        var depth = 1
        var inString = false
        var escaped = false

        while (depth > 0) {
            val code = reader.read()
            if (code == -1) return null
            val ch = code.toChar()
            sb.append(ch)
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inString = false
                }
            } else {
                when (ch) {
                    '"' -> inString = true
                    '{' -> depth++
                    '}' -> depth--
                }
            }
        }
        return sb.toString()
    }

    private fun readJsonString(reader: BufferedReader): String? {
        val sb = StringBuilder()
        var escaped = false
        while (true) {
            val code = reader.read()
            if (code == -1) return null
            val ch = code.toChar()
            if (escaped) {
                sb.append(ch)
                escaped = false
            } else if (ch == '\\') {
                escaped = true
            } else if (ch == '"') {
                return sb.toString()
            } else {
                sb.append(ch)
            }
        }
    }

    private fun skipValue(reader: BufferedReader, firstChar: Char) {
        when (firstChar) {
            '"' -> readJsonString(reader)
            '{', '[' -> {
                var depth = 1
                var inString = false
                var escaped = false
                while (depth > 0) {
                    val code = reader.read()
                    if (code == -1) break
                    val ch = code.toChar()
                    if (inString) {
                        if (escaped) escaped = false
                        else if (ch == '\\') escaped = true
                        else if (ch == '"') inString = false
                    } else {
                        when (ch) {
                            '"' -> inString = true
                            '{', '[' -> depth++
                            '}', ']' -> depth--
                        }
                    }
                }
            }
            else -> {
                while (true) {
                    reader.mark(1)
                    val code = reader.read()
                    if (code == -1) break
                    val ch = code.toChar()
                    if (ch == ',' || ch == '}' || ch == ']' || ch.isWhitespace()) {
                        reader.reset()
                        break
                    }
                }
            }
        }
    }

    private fun readNextNonWhitespace(reader: BufferedReader): Char? {
        while (true) {
            val code = reader.read()
            if (code == -1) return null
            val ch = code.toChar()
            if (!ch.isWhitespace()) return ch
        }
    }
}
