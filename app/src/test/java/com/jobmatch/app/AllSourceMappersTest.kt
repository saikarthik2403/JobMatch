package com.jobmatch.app

import com.jobmatch.app.data.remote.arbeitnow.ArbeitnowMapper
import com.jobmatch.app.data.remote.arbeitnow.ArbeitnowResponse
import com.jobmatch.app.data.remote.ashby.AshbyBoardResponse
import com.jobmatch.app.data.remote.ashby.AshbyMapper
import com.jobmatch.app.data.remote.greenhouse.GreenhouseJobsResponse
import com.jobmatch.app.data.remote.greenhouse.GreenhouseMapper
import com.jobmatch.app.data.remote.jsearch.JSearchMapper
import com.jobmatch.app.data.remote.jsearch.JSearchResponse
import com.jobmatch.app.data.remote.lever.LeverMapper
import com.jobmatch.app.data.remote.lever.LeverPostingDto
import com.jobmatch.app.domain.model.JobSourceType
import com.jobmatch.app.domain.model.WorkMode
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AllSourceMappersTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Test
    fun `greenhouse mapper parses jobs response`() {
        val sample = """
            {
              "jobs": [
                {
                  "id": 44444,
                  "title": "Mobile Engineer - Android",
                  "company_name": "Groww",
                  "updated_at": "2026-12-20T12:00:00Z",
                  "location": {"name": "Bengaluru, India"},
                  "absolute_url": "https://boards.greenhouse.io/groww/jobs/44444",
                  "content": "&lt;p&gt;Build Kotlin apps.&lt;/p&gt;"
                }
              ]
            }
        """.trimIndent()
        val resp = json.decodeFromString<GreenhouseJobsResponse>(sample)
        val job = GreenhouseMapper.toDomain(resp.jobs.first(), "groww", "Groww", 1000L)
        assertEquals("gh_groww_44444", job.id)
        assertEquals(JobSourceType.GREENHOUSE, job.source)
        assertEquals("Bengaluru, India", job.location)
        assertEquals("Build Kotlin apps.", job.description)
    }

    @Test
    fun `lever mapper parses bare list response`() {
        val sample = """
            [
              {
                "id": "abc-123",
                "text": "Senior Android Engineer",
                "categories": {"location": "Bengaluru", "team": "Mobile"},
                "createdAt": 1766000000000,
                "descriptionPlain": "Kotlin & Compose role",
                "lists": [{"text": "Requirements", "content": "<li>Coroutines</li><li>Room</li>"}],
                "hostedUrl": "https://jobs.lever.co/cred/abc-123",
                "applyUrl": "https://jobs.lever.co/cred/abc-123/apply",
                "workplaceType": "hybrid"
              }
            ]
        """.trimIndent()
        val list = json.decodeFromString<List<LeverPostingDto>>(sample)
        val job = LeverMapper.toDomain(list.first(), "cred", "CRED", 1000L)
        assertEquals("lever_cred_abc-123", job.id)
        assertEquals(WorkMode.HYBRID, job.workMode)
        assertTrue(job.description.contains("Coroutines"))
    }

    @Test
    fun `ashby mapper parses job board response with compensation`() {
        val sample = """
            {
              "apiVersion": "1",
              "jobs": [
                {
                  "id": "ash-1",
                  "title": "Product Engineer",
                  "location": "Remote",
                  "isListed": true,
                  "isRemote": true,
                  "workplaceType": "Remote",
                  "descriptionPlain": "Full stack TypeScript and Kotlin.",
                  "publishedAt": "2026-12-21T09:00:00Z",
                  "jobUrl": "https://jobs.ashbyhq.com/linear/ash-1",
                  "applyUrl": "https://jobs.ashbyhq.com/linear/ash-1/application",
                  "compensation": {"scrapeableCompensationSalarySummary": "${'$'}150K - ${'$'}190K"}
                }
              ]
            }
        """.trimIndent()
        val resp = json.decodeFromString<AshbyBoardResponse>(sample)
        val job = AshbyMapper.toDomain(resp.jobs.first(), "linear", "Linear", 1000L)
        assertEquals("ashby_linear_ash-1", job.id)
        assertEquals(WorkMode.REMOTE, job.workMode)
        assertEquals("${'$'}150K - ${'$'}190K", job.salaryText)
    }

    @Test
    fun `arbeitnow mapper parses data array and unix timestamp`() {
        val sample = """
            {
              "data": [
                {
                  "slug": "android-dev-berlin",
                  "company_name": "EuroTech",
                  "title": "Android Engineer",
                  "description": "<p>Kotlin &amp; Jetpack Compose</p>",
                  "remote": true,
                  "url": "https://www.arbeitnow.com/jobs/companies/eurotech/android-dev-berlin",
                  "tags": ["Android", "Kotlin"],
                  "location": "Berlin",
                  "created_at": 1766000000
                }
              ]
            }
        """.trimIndent()
        val resp = json.decodeFromString<ArbeitnowResponse>(sample)
        val job = ArbeitnowMapper.toDomain(resp.data.first(), 1000L)
        assertEquals("arbeitnow_android-dev-berlin", job.id)
        assertEquals(WorkMode.REMOTE, job.workMode)
        assertEquals(1766000000000L, job.postedAtEpochMs)
        assertFalse(job.description.contains("<p>"))
    }

    @Test
    fun `jsearch mapper parses search response`() {
        val sample = """
            {
              "status": "OK",
              "data": [
                {
                  "job_id": "js-99",
                  "job_title": "Kotlin Developer",
                  "employer_name": "TechCorp",
                  "job_publisher": "Indeed",
                  "job_apply_link": "https://example.com/apply",
                  "job_description": "Build Android apps with Kotlin.",
                  "job_is_remote": false,
                  "job_posted_at_timestamp": 1766100000,
                  "job_city": "Hyderabad",
                  "job_state": "TS",
                  "job_country": "IN"
                }
              ]
            }
        """.trimIndent()
        val resp = json.decodeFromString<JSearchResponse>(sample)
        val job = JSearchMapper.toDomain(resp.data.first(), 1000L)
        assertEquals("jsearch_js-99", job.id)
        assertEquals("Hyderabad, TS, IN", job.location)
        assertEquals("JSearch (Indeed)", job.sourceAttribution)
    }
}
