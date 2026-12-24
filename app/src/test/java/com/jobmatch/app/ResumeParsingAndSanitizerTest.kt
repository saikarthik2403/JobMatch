package com.jobmatch.app

import com.jobmatch.app.core.util.SkillNormalizer
import com.jobmatch.app.core.util.TextSanitizer
import com.jobmatch.app.domain.resume.ResumeParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ResumeParsingAndSanitizerTest {

    private val parser = ResumeParser()

    @Test
    fun `text sanitizer removes name, email, phone, address, and links`() {
        val raw = """
            Aarav Sharma
            Email: aarav.sharma@gmail.com | Phone: +91 98765 43210
            Address: 42 MG Road, Sector 14, Bengaluru 560001
            https://linkedin.com/in/aaravsharma
            github.com/aaravsharma
            4+ years of experience in Kotlin and Jetpack Compose.
        """.trimIndent()

        val cleaned = TextSanitizer.stripPiiForAi(
            resumeText = raw,
            fullName = "Aarav Sharma",
            extraLinks = listOf("https://linkedin.com/in/aaravsharma")
        )

        assertFalse(cleaned.contains("Aarav", ignoreCase = true))
        assertFalse(cleaned.contains("Sharma", ignoreCase = true))
        assertFalse(cleaned.contains("aarav.sharma@gmail.com"))
        assertFalse(cleaned.contains("98765"))
        assertFalse(cleaned.contains("linkedin.com"))
        assertFalse(cleaned.contains("github.com"))
        assertFalse(cleaned.contains("560001"))
        assertTrue(cleaned.contains("Kotlin"))
        assertTrue(cleaned.contains("Jetpack Compose"))
    }

    @Test
    fun `docx parser reads word document xml from zip and extracts paragraphs`() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>
                <w:p><w:r><w:t>Priya Nair</w:t></w:r></w:p>
                <w:p><w:r><w:t>priya.nair@example.com | +91 91234 56789</w:t></w:r></w:p>
                <w:p><w:r><w:t>Skills: Kotlin, Android, Room, Hilt</w:t></w:r></w:p>
              </w:body>
            </w:document>
        """.trimIndent()

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            zip.putNextEntry(ZipEntry("word/document.xml"))
            zip.write(xml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }

        val extracted = parser.extractTextFromDocx(ByteArrayInputStream(baos.toByteArray()))
        assertTrue(extracted.contains("Priya Nair"))
        assertTrue(extracted.contains("Skills: Kotlin, Android, Room, Hilt"))

        val profile = parser.parseResumeText(extracted)
        assertEquals("Priya Nair", profile.fullName)
        assertEquals("priya.nair@example.com", profile.email)
        assertTrue(profile.skills.containsAll(listOf("Kotlin", "Android", "Room", "Hilt")))
    }

    @Test
    fun `resume parser never invents skills absent from resume`() {
        val raw = """
            Rohan Verma
            Bengaluru, India
            3 years of experience
            Skills: Python, FastAPI, PostgreSQL
            Experience
            Backend Engineer at DataCorp (2022-2025)
            • Built REST services with FastAPI and PostgreSQL.
            Education
            B.Tech Computer Science - IIT Madras, 2022
        """.trimIndent()

        val profile = parser.parseResumeText(raw)
        assertEquals("Rohan Verma", profile.fullName)
        assertEquals(3, profile.yearsOfExperience)
        assertEquals("Bengaluru", profile.location)
        assertTrue(profile.skills.contains("Python"))
        assertTrue(profile.skills.contains("FastAPI"))
        assertFalse(profile.skills.contains("Kubernetes"))
        assertFalse(profile.skills.contains("React"))
        assertEquals(1, profile.experiences.size)
        assertEquals("Backend Engineer", profile.experiences.first().title)
        assertEquals(1, profile.education.size)
    }

    @Test
    fun `skill normalizer maps common synonyms`() {
        assertTrue(SkillNormalizer.areEquivalent("JS", "JavaScript"))
        assertTrue(SkillNormalizer.areEquivalent("k8s", "Kubernetes"))
        assertTrue(SkillNormalizer.areEquivalent("ReactJS", "React"))
    }
}
