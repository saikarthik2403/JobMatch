package com.jobmatch.app.core.util

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset

object HtmlUtils {

    private const val MAX_HTML_INPUT_CHARS = 32_000

    fun htmlToPlainText(raw: String): String {
        if (raw.isBlank()) return ""
        val bounded = if (raw.length > MAX_HTML_INPUT_CHARS) raw.take(MAX_HTML_INPUT_CHARS) else raw

        // Unescape double-encoded HTML tags when present (common in Greenhouse)
        val source = if (bounded.contains("&lt;") || bounded.contains("&gt;")) {
            unescapeTagEntitiesFast(bounded)
        } else {
            bounded
        }

        val out = StringBuilder(minOf(source.length, 8192))
        var i = 0
        val n = source.length
        var pendingSpace = false
        var consecutiveNewlines = 0

        fun appendNewline() {
            pendingSpace = false
            if (out.isNotEmpty() && consecutiveNewlines < 2) {
                out.append('\n')
                consecutiveNewlines++
            }
        }

        fun appendSpace() {
            if (out.isNotEmpty() && consecutiveNewlines == 0) {
                pendingSpace = true
            }
        }

        fun appendChar(ch: Char) {
            if (pendingSpace) {
                out.append(' ')
                pendingSpace = false
            }
            out.append(ch)
            consecutiveNewlines = 0
        }

        while (i < n) {
            val ch = source[i]
            if (ch == '<') {
                val closeIdx = source.indexOf('>', i + 1)
                if (closeIdx != -1) {
                    val tagBody = source.substring(i + 1, closeIdx).trim()
                    val isClosing = tagBody.startsWith("/")
                    val tagName = (if (isClosing) tagBody.drop(1) else tagBody)
                        .takeWhile { !it.isWhitespace() && it != '/' }
                        .lowercase()

                    when {
                        !isClosing && tagName == "li" -> {
                            appendNewline()
                            appendChar('•')
                            appendSpace()
                        }
                        tagName == "p" || tagName == "div" || tagName == "br" ||
                            tagName == "li" || tagName == "ul" || tagName == "ol" ||
                            tagName == "tr" || (tagName.length == 2 && tagName[0] == 'h' && tagName[1] in '1'..'6') -> {
                            appendNewline()
                        }
                        else -> appendSpace()
                    }
                    i = closeIdx + 1
                    continue
                }
            }

            if (ch == '&') {
                val semiIdx = source.indexOf(';', i + 1)
                if (semiIdx != -1 && semiIdx - i <= 8) {
                    val decoded = decodeNamedEntity(source.substring(i, semiIdx + 1))
                    if (decoded != null) {
                        for (dc in decoded) {
                            if (dc == ' ') appendSpace() else appendChar(dc)
                        }
                        i = semiIdx + 1
                        continue
                    }
                }
            }

            when (ch) {
                '\n' -> appendNewline()
                ' ', '\t', '\r', '\u000B', '\u000C' -> appendSpace()
                else -> appendChar(ch)
            }
            i++
        }

        return out.toString().trim()
    }

    private fun unescapeTagEntitiesFast(input: String): String {
        var text = input
        repeat(2) {
            if (!text.contains("&lt;") && !text.contains("&gt;") && !text.contains("&amp;")) return text
            text = text
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
        }
        return text
    }

    private fun decodeNamedEntity(entity: String): String? = when (entity.lowercase()) {
        "&amp;" -> "&"
        "&lt;" -> "<"
        "&gt;" -> ">"
        "&quot;" -> "\""
        "&#39;", "&apos;" -> "'"
        "&nbsp;" -> " "
        "&ndash;" -> "–"
        "&mdash;" -> "—"
        "&bull;" -> "•"
        else -> null
    }

    fun parseIsoToEpochMs(iso: String?, fallbackEpochMs: Long = System.currentTimeMillis()): Long {
        if (iso.isNullOrBlank()) return fallbackEpochMs
        val trimmed = iso.trim()
        runCatching { return Instant.parse(trimmed).toEpochMilli() }
        runCatching { return java.time.OffsetDateTime.parse(trimmed).toInstant().toEpochMilli() }
        runCatching { return LocalDateTime.parse(trimmed).toInstant(ZoneOffset.UTC).toEpochMilli() }
        return fallbackEpochMs
    }
}
