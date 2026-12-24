package com.jobmatch.app.core.util

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset

object HtmlUtils {

    private val blockTagRegex = Regex("(?i)</?(?:p|div|br|li|ul|ol|h[1-6]|tr)[^>]*>")
    private val anyTagRegex = Regex("<[^>]+>")
    private val multiSpaceRegex = Regex("[ \\t\\x0B\\f\\r]+")
    private val multiNewlineRegex = Regex("\\n{3,}")

    fun htmlToPlainText(raw: String): String {
        if (raw.isBlank()) return ""
        // Handle double-escaped HTML entities (common in Greenhouse)
        var text = unescapeEntities(raw)
        if (text.contains("&lt;") || text.contains("&gt;") || text.contains("&amp;")) {
            text = unescapeEntities(text)
        }
        text = text
            .replace(Regex("(?i)<li[^>]*>"), "\n• ")
            .replace(blockTagRegex, "\n")
            .replace(anyTagRegex, " ")
        text = unescapeEntities(text)
        return text
            .lines()
            .joinToString("\n") { it.replace(multiSpaceRegex, " ").trim() }
            .replace(multiNewlineRegex, "\n\n")
            .trim()
    }

    private fun unescapeEntities(input: String): String = input
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&nbsp;", " ")
        .replace("&ndash;", "–")
        .replace("&mdash;", "—")
        .replace("&bull;", "•")

    fun parseIsoToEpochMs(iso: String?, fallbackEpochMs: Long = System.currentTimeMillis()): Long {
        if (iso.isNullOrBlank()) return fallbackEpochMs
        val trimmed = iso.trim()
        runCatching { return Instant.parse(trimmed).toEpochMilli() }
        runCatching { return java.time.OffsetDateTime.parse(trimmed).toInstant().toEpochMilli() }
        runCatching { return LocalDateTime.parse(trimmed).toInstant(ZoneOffset.UTC).toEpochMilli() }
        return fallbackEpochMs
    }
}
