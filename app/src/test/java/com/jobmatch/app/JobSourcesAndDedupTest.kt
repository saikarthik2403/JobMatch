package com.jobmatch.app

import com.jobmatch.app.data.remote.adzuna.AdzunaMapper
import com.jobmatch.app.data.remote.adzuna.AdzunaSearchResponse
import com.jobmatch.app.data.remote.remotive.RemotiveMapper
import com.jobmatch.app.data.remote.remotive.RemotiveResponse
import com.jobmatch.app.domain.dedup.JobDeduplicator
import com.jobmatch.app.domain.model.JobPosting
import com.jobmatch.app.domain.model.JobSourceType
import com.jobmatch.app.domain.model.WorkMode
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JobSourcesAndDedupTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Test
    fun `adzuna mapper parses sample json and marks snippet low confidence`() {
        val sampleJson = """
            {
              "results": [
                {
                  "id": "49182736",
                  "title": "Android Developer (Kotlin)",
                  "description": "Looking for an Android Developer with Kotlin and Jetpack Compose skills...",
                  "created": "2026-12-20T10:15:30Z",
                  "redirect_url": "https://www.adzuna.in/land/ad/49182736",
                  "salary_min": 1800000,
                  "salary_max": 2400000,
                  "location": { "display_name": "Bengaluru, Karnataka", "area": ["India", "Karnataka", "Bengaluru"] },
                  "company": { "display_name": "FinEdge India" }
                }
              ]
            }
        """.trimIndent()

        val resp = json.decodeFromString<AdzunaSearchResponse>(sampleJson)
        assertEquals(1, resp.results.size)
        val domain = AdzunaMapper.toDomain(resp.results.first(), 1_700_000_000_000L)
        assertEquals("adzuna_49182736", domain.id)
        assertEquals("Android Developer (Kotlin)", domain.title)
        assertEquals("FinEdge India", domain.company)
        assertEquals("Bengaluru, Karnataka", domain.location)
        assertEquals("Jobs by Adzuna", domain.sourceAttribution)
        assertTrue(domain.isSnippetOnly)
        assertTrue(domain.isLowConfidence)
    }

    @Test
    fun `remotive mapper parses sample json strips html and sets remote mode`() {
        val sampleJson = """
            {
              "job-count": 1,
              "jobs": [
                {
                  "id": 2091138,
                  "url": "https://remotive.com/remote-jobs/software-dev/android-eng-2091138",
                  "title": "Senior Android Engineer",
                  "company_name": "CloudSync",
                  "category": "Software Development",
                  "tags": ["kotlin", "android", "jetpack compose"],
                  "job_type": "full_time",
                  "publication_date": "2026-12-18T17:17:18",
                  "candidate_required_location": "APAC, India, Worldwide",
                  "salary": "${'$'}80k - ${'$'}100k",
                  "description": "<p>Build <strong>Compose</strong> apps.</p><ul><li>Kotlin</li><li>Room</li></ul>"
                }
              ]
            }
        """.trimIndent()

        val resp = json.decodeFromString<RemotiveResponse>(sampleJson)
        val domain = RemotiveMapper.toDomain(resp.jobs.first(), 1_700_000_000_000L)
        assertEquals("remotive_2091138", domain.id)
        assertEquals(WorkMode.REMOTE, domain.workMode)
        assertEquals("Remotive (remotive.com)", domain.sourceAttribution)
        assertEquals("https://remotive.com/remote-jobs/software-dev/android-eng-2091138", domain.sourceUrl)
        assertFalse(domain.description.contains("<p>"))
        assertTrue(domain.description.contains("Build Compose apps."))
        assertTrue(domain.requiredSkills.containsAll(listOf("kotlin", "android", "jetpack compose")))
    }

    @Test
    fun `deduplicator merges normalized title company location keeping longest description`() {
        val shortJob = JobPosting(
            id = "adzuna_1",
            externalId = "1",
            source = JobSourceType.ADZUNA,
            sourceAttribution = "Jobs by Adzuna",
            sourceUrl = "https://adzuna.in/1",
            applyUrl = "https://adzuna.in/1",
            title = "Senior Android Engineer!",
            company = "Groww",
            location = "Bengaluru, India",
            workMode = WorkMode.HYBRID,
            description = "Short snippet...",
            isSnippetOnly = true,
            postedAtEpochMs = 1000L,
            fetchedAtEpochMs = 1000L
        )
        val fullJob = shortJob.copy(
            id = "gh_groww_1",
            source = JobSourceType.GREENHOUSE,
            sourceAttribution = "Greenhouse (Groww)",
            title = "Senior Android Engineer",
            location = "Bengaluru India",
            description = "Full detailed job description with Kotlin, Jetpack Compose, Coroutines, Flow, Hilt, and Room requirements.",
            isSnippetOnly = false
        )

        val deduped = JobDeduplicator.deduplicate(listOf(shortJob, fullJob))
        assertEquals(1, deduped.size)
        assertEquals("gh_groww_1", deduped.first().id)
    }
}
