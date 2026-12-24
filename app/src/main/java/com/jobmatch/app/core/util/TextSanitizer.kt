package com.jobmatch.app.core.util

object TextSanitizer {

    private val emailRegex = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
    private val urlRegex = Regex("(?i)(?:https?://|www\\.)\\S+|\\b(?:linkedin\\.com|github\\.com|gitlab\\.com|twitter\\.com|x\\.com|medium\\.com)/\\S+")
    private val phoneRegex = Regex("(?:\\+?\\d{1,3}[\\s.-]?)?(?:\\(?\\d{2,5}\\)?[\\s.-]?)?\\d{3,5}[\\s.-]?\\d{4,5}")
    private val pinZipRegex = Regex("\\b\\d{5,6}\\b")
    private val addressLineRegex = Regex(
        "(?im)^.*\\b(?:address|street|st\\.|road|rd\\.|lane|ln\\.|ave\\.|avenue|apartment|apt\\.|flat\\s*no|house\\s*no|sector\\s*\\d+|pin\\s*code|zip\\s*code)\\b.*$"
    )

    fun stripPiiForAi(
        resumeText: String,
        fullName: String = "",
        extraLinks: List<String> = emptyList()
    ): String {
        var sanitized = resumeText

        if (fullName.isNotBlank()) {
            sanitized = sanitized.replace(Regex(Regex.escape(fullName.trim()), RegexOption.IGNORE_CASE), "[NAME]")
            fullName.trim().split(Regex("\\s+")).filter { it.length >= 3 }.forEach { part ->
                sanitized = sanitized.replace(
                    Regex("\\b${Regex.escape(part)}\\b", RegexOption.IGNORE_CASE),
                    "[NAME]"
                )
            }
        }

        extraLinks.filter { it.isNotBlank() }.forEach { link ->
            sanitized = sanitized.replace(link.trim(), "[LINK]")
        }

        sanitized = sanitized
            .replace(emailRegex, "[EMAIL]")
            .replace(urlRegex, "[LINK]")
            .replace(addressLineRegex, "[ADDRESS]")
            .replace(phoneRegex) { match ->
                val digits = match.value.count { it.isDigit() }
                if (digits >= 8) "[PHONE]" else match.value
            }
            .replace(pinZipRegex, "[POSTAL]")

        return sanitized.replace(Regex("\n{3,}"), "\n\n").trim()
    }
}
