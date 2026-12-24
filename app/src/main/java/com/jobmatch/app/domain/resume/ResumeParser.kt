package com.jobmatch.app.domain.resume

import android.content.Context
import android.net.Uri
import com.jobmatch.app.core.util.SkillNormalizer
import com.jobmatch.app.domain.model.EducationItem
import com.jobmatch.app.domain.model.ExperienceItem
import com.jobmatch.app.domain.model.UserProfile
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.InputStream
import java.util.UUID
import java.util.zip.ZipInputStream
import javax.inject.Inject
import javax.inject.Singleton
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

@Singleton
class ResumeParser @Inject constructor() {

    fun extractTextFromUri(context: Context, uri: Uri): Result<String> = runCatching {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri).orEmpty().lowercase()
        val path = uri.toString().lowercase()
        resolver.openInputStream(uri)?.use { stream ->
            when {
                mime.contains("pdf") || path.endsWith(".pdf") -> extractTextFromPdf(stream, context)
                mime.contains("wordprocessingml") || mime.contains("docx") || path.endsWith(".docx") ->
                    extractTextFromDocx(stream)
                else -> stream.bufferedReader().readText()
            }
        } ?: error("Unable to open selected file")
    }

    fun extractTextFromPdf(inputStream: InputStream, context: Context? = null): String {
        if (context != null) {
            PDFBoxResourceLoader.init(context.applicationContext)
        }
        return PDDocument.load(inputStream).use { doc ->
            PDFTextStripper().getText(doc).trim()
        }
    }

    fun extractTextFromDocx(inputStream: InputStream): String {
        ZipInputStream(inputStream).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (entry.name.equals("word/document.xml", ignoreCase = true)) {
                    val xmlBytes = zip.readBytes()
                    return parseDocxDocumentXml(xmlBytes)
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        error("DOCX does not contain word/document.xml")
    }

    fun parseDocxDocumentXml(xmlBytes: ByteArray): String {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            runCatching { setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        }
        val doc = factory.newDocumentBuilder().parse(xmlBytes.inputStream())
        val paragraphs = doc.getElementsByTagNameNS("*", "p")
        val lines = mutableListOf<String>()
        for (i in 0 until paragraphs.length) {
            val pNode = paragraphs.item(i) as? Element ?: continue
            val textBuilder = StringBuilder()
            collectDocxText(pNode, textBuilder)
            val line = textBuilder.toString().trim()
            if (line.isNotEmpty()) lines.add(line)
        }
        return lines.joinToString("\n")
    }

    private fun collectDocxText(node: Node, out: StringBuilder) {
        if (node.nodeType == Node.ELEMENT_NODE) {
            val local = node.localName ?: node.nodeName.substringAfter(':')
            if (local == "t" || local == "delText") {
                out.append(node.textContent ?: "")
                return
            } else if (local == "tab") {
                out.append(" ")
                return
            } else if (local == "br") {
                out.append("\n")
                return
            }
        }
        val children = node.childNodes
        for (i in 0 until children.length) {
            collectDocxText(children.item(i), out)
        }
    }

    /**
     * Parses resume plain text into a structured UserProfile without inventing any facts
     * not present in the source text.
     */
    fun parseResumeText(rawText: String, existing: UserProfile? = null): UserProfile {
        val text = rawText.replace("\r\n", "\n").trim()
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }

        val email = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
            .find(text)?.value.orEmpty()

        val phone = Regex("(?:\\+?\\d{1,3}[\\s.-]?)?(?:\\(?\\d{2,5}\\)?[\\s.-]?)?\\d{3,5}[\\s.-]?\\d{4,5}")
            .findAll(text)
            .map { it.value.trim() }
            .firstOrNull { candidate -> candidate.count { it.isDigit() } in 10..13 }
            .orEmpty()

        val links = Regex("(?i)(?:https?://|www\\.)\\S+|\\b(?:linkedin\\.com|github\\.com|gitlab\\.com)/\\S+")
            .findAll(text)
            .map { it.value.trimEnd(',', '.', ';', ')') }
            .distinct()
            .toList()

        val fullName = lines.firstOrNull { line ->
            !line.contains("@") &&
                !line.contains("http", ignoreCase = true) &&
                line.count { it.isDigit() } < 4 &&
                line.length in 3..50 &&
                !line.lowercase().startsWith("resume") &&
                !line.lowercase().startsWith("curriculum vitae")
        } ?: existing?.fullName.orEmpty()

        val detectedLocation = detectLocation(text) ?: existing?.location ?: "India"
        val years = detectYearsOfExperience(text) ?: existing?.yearsOfExperience ?: 0

        val skills = extractSkills(text)
        val experiences = extractExperiences(lines)
        val education = extractEducation(lines)
        val extractedTitles = experiences.map { it.title }.filter { it.isNotBlank() }.distinct()
        val summary = extractSummary(lines)

        return (existing ?: UserProfile()).copy(
            fullName = fullName,
            email = email.ifBlank { existing?.email.orEmpty() },
            phone = phone.ifBlank { existing?.phone.orEmpty() },
            location = detectedLocation,
            links = links.ifEmpty { existing?.links.orEmpty() },
            summary = summary.ifBlank { existing?.summary.orEmpty() },
            skills = skills.ifEmpty { existing?.skills.orEmpty() },
            titles = extractedTitles.ifEmpty { existing?.titles.orEmpty() },
            targetRoles = existing?.targetRoles?.ifEmpty { extractedTitles } ?: extractedTitles,
            yearsOfExperience = years,
            experiences = experiences.ifEmpty { existing?.experiences.orEmpty() },
            education = education.ifEmpty { existing?.education.orEmpty() },
            rawResumeText = text,
            updatedAtEpochMs = System.currentTimeMillis()
        )
    }

    private fun detectLocation(text: String): String? {
        val knownLocations = listOf(
            "Bengaluru", "Bangalore", "Mumbai", "Hyderabad", "Pune",
            "Chennai", "Gurugram", "Gurgaon", "Noida", "Delhi", "India"
        )
        return knownLocations.firstOrNull { loc ->
            Regex("\\b${Regex.escape(loc)}\\b", RegexOption.IGNORE_CASE).containsMatchIn(text)
        }
    }

    private fun detectYearsOfExperience(text: String): Int? {
        val expMatch = Regex("(?i)(\\d{1,2})\\s*\\+?\\s*(?:years|yrs)\\s*(?:of)?\\s*(?:experience|exp)?")
            .find(text)
        return expMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
    }

    private fun extractSkills(text: String): List<String> {
        val found = linkedSetOf<String>()

        // 1. Match known skills present verbatim or via normalized token in resume text
        for (known in SkillNormalizer.knownSkillDisplayNames()) {
            val escaped = Regex.escape(known)
            if (Regex("(?i)(?:^|[^A-Za-z0-9])$escaped(?:$|[^A-Za-z0-9])").containsMatchIn(text)) {
                found.add(known)
            }
        }

        // 2. Also read explicit "Skills:" lines verbatim (never inventing)
        text.lines().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.lowercase().startsWith("skills:") ||
                trimmed.lowercase().startsWith("technical skills:") ||
                trimmed.lowercase().startsWith("core skills:")
            ) {
                val afterColon = trimmed.substringAfter(":")
                afterColon.split(",", "|", "•", "/")
                    .map { it.trim() }
                    .filter { it.length in 2..35 }
                    .forEach { token ->
                        if (found.none { SkillNormalizer.areEquivalent(it, token) }) {
                            found.add(token)
                        }
                    }
            }
        }
        return found.toList()
    }

    private fun extractSummary(lines: List<String>): String {
        val idx = lines.indexOfFirst {
            it.equals("summary", ignoreCase = true) ||
                it.equals("professional summary", ignoreCase = true) ||
                it.equals("about", ignoreCase = true)
        }
        if (idx == -1) return ""
        return lines.drop(idx + 1)
            .takeWhile { !isSectionHeader(it) }
            .take(3)
            .joinToString(" ")
    }

    private fun extractExperiences(lines: List<String>): List<ExperienceItem> {
        val startIdx = lines.indexOfFirst {
            it.equals("experience", ignoreCase = true) ||
                it.equals("work experience", ignoreCase = true) ||
                it.equals("employment", ignoreCase = true)
        }
        if (startIdx == -1) return emptyList()

        val sectionLines = lines.drop(startIdx + 1).takeWhile { !isSectionHeader(it) }
        val items = mutableListOf<ExperienceItem>()
        var currentTitle = ""
        var currentCompany = ""
        var currentDuration = ""
        val currentBullets = mutableListOf<String>()

        fun flush() {
            if (currentTitle.isNotBlank() || currentCompany.isNotBlank()) {
                items.add(
                    ExperienceItem(
                        id = UUID.randomUUID().toString().take(8),
                        title = currentTitle.ifBlank { "Role" },
                        company = currentCompany,
                        duration = currentDuration,
                        bullets = currentBullets.toList()
                    )
                )
            }
            currentTitle = ""
            currentCompany = ""
            currentDuration = ""
            currentBullets.clear()
        }

        val roleSepRegex = Regex("^(.+?)\\s+(?:at|@|\\-|–|\\|)\\s+(.+?)(?:\\s*\\(([^)]+)\\))?$")
        val yearSpanRegex = Regex("(?:20\\d{2}|19\\d{2})\\s*[–\\-]\\s*(?:20\\d{2}|19\\d{2}|Present|Current)", RegexOption.IGNORE_CASE)

        for (line in sectionLines) {
            when {
                line.startsWith("•") || line.startsWith("-") || line.startsWith("*") -> {
                    currentBullets.add(line.trimStart('•', '-', '*', ' '))
                }
                roleSepRegex.matches(line) && line.length < 110 -> {
                    flush()
                    val m = roleSepRegex.find(line)!!
                    currentTitle = m.groupValues[1].trim()
                    currentCompany = m.groupValues[2].trim()
                    currentDuration = m.groupValues[3].trim()
                    if (currentDuration.isBlank()) {
                        currentDuration = yearSpanRegex.find(line)?.value.orEmpty()
                    }
                }
                yearSpanRegex.containsMatchIn(line) && currentTitle.isNotBlank() && currentDuration.isBlank() -> {
                    currentDuration = yearSpanRegex.find(line)?.value.orEmpty()
                }
                currentTitle.isBlank() && line.length < 80 -> {
                    currentTitle = line
                }
                else -> {
                    currentBullets.add(line)
                }
            }
        }
        flush()
        return items
    }

    private fun extractEducation(lines: List<String>): List<EducationItem> {
        val startIdx = lines.indexOfFirst {
            it.equals("education", ignoreCase = true) ||
                it.equals("academic background", ignoreCase = true)
        }
        if (startIdx == -1) return emptyList()

        val sectionLines = lines.drop(startIdx + 1).takeWhile { !isSectionHeader(it) }
        val degreeRegex = Regex("(?i)\\b(?:B\\.Tech|M\\.Tech|B\\.E\\.?|M\\.E\\.?|BCA|MCA|MBA|B\\.Sc|M\\.Sc|Bachelor|Master|Ph\\.?D)\\b")
        val yearRegex = Regex("\\b(19\\d{2}|20\\d{2})\\b")

        val items = mutableListOf<EducationItem>()
        for (line in sectionLines) {
            if (degreeRegex.containsMatchIn(line) || line.contains("University", ignoreCase = true) ||
                line.contains("Institute", ignoreCase = true) || line.contains("College", ignoreCase = true)
            ) {
                val parts = line.split("—", "-", "|", ",").map { it.trim() }.filter { it.isNotEmpty() }
                val year = yearRegex.find(line)?.value.orEmpty()
                items.add(
                    EducationItem(
                        id = UUID.randomUUID().toString().take(8),
                        degree = parts.getOrElse(0) { line },
                        institution = parts.getOrElse(1) { "" },
                        year = year
                    )
                )
            }
        }
        return items
    }

    private fun isSectionHeader(line: String): Boolean {
        val clean = line.trim().trimEnd(':').lowercase()
        return clean in setOf(
            "summary", "professional summary", "about",
            "skills", "technical skills", "core skills",
            "experience", "work experience", "employment",
            "education", "academic background",
            "projects", "certifications", "achievements", "awards"
        )
    }
}
