package com.jobmatch.app

import com.jobmatch.app.data.demo.DemoDataProvider
import com.jobmatch.app.data.local.dao.AiScoreCacheDao
import com.jobmatch.app.data.local.entity.AiScoreCacheEntity
import com.jobmatch.app.data.remote.gemini.GeminiApi
import com.jobmatch.app.data.remote.gemini.GeminiService
import com.jobmatch.app.domain.application.ApplicationHelper
import com.jobmatch.app.domain.model.TrackerStatus
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class ApplicationHelperTest {

    private lateinit var server: MockWebServer
    private lateinit var helper: ApplicationHelper
    private val json = Json { ignoreUnknownKeys = true; isLenient = true; encodeDefaults = true }

    private class FakeCache : AiScoreCacheDao {
        override suspend fun getByKey(cacheKey: String): AiScoreCacheEntity? = null
        override suspend fun upsert(entry: AiScoreCacheEntity) = Unit
        override suspend fun deleteAll() = Unit
    }

    @Before
    fun setup() {
        server = MockWebServer()
        server.start()
        val api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .client(OkHttpClient())
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(GeminiApi::class.java)
        helper = ApplicationHelper(GeminiService(api, FakeCache(), json), json)
    }

    @After
    fun teardown() {
        server.shutdown()
    }

    @Test
    fun `tailor fallback reorders only existing skills and never invents missing ones`() = runTest {
        val profile = DemoDataProvider.sampleProfile(1_000_000L)
        val job = DemoDataProvider.sampleJobs(1_000_000L).first() // Groww: missing GraphQL, CI/CD
        val tailored = helper.buildTailoredApplication(job, profile, geminiKey = "", model = "gemini-3.1-flash-lite")

        assertFalse(tailored.isApproved)
        assertTrue(tailored.changeLog.isNotEmpty())
        assertTrue(tailored.reorderedSkills.containsAll(profile.skills))
        assertFalse(tailored.reorderedSkills.contains("GraphQL"))
        assertTrue(tailored.coverLetter.contains(job.company))
        assertTrue(tailored.referralMessage.contains(job.company))
        assertTrue(tailored.hiringManagerEmail.contains(job.title))
    }

    @Test
    fun `recruiter reply analyzer detects interview and recommends status`() = runTest {
        val profile = DemoDataProvider.sampleProfile(1_000_000L)
        val analysis = helper.analyzeRecruiterReply(
            recruiterMessage = "Hi Aarav, we loved your Android profile! Can we schedule a 45-minute technical interview call this Friday?",
            jobTitle = "Senior Android Engineer",
            company = "Groww",
            profile = profile,
            geminiKey = "",
            model = "gemini-3.1-flash-lite"
        )
        assertTrue(analysis.hasInterview)
        assertEquals(TrackerStatus.INTERVIEW, analysis.suggestedStatus)
        assertTrue(analysis.draftReply.contains("Groww"))
    }

    @Test
    fun `suggested action tasks are capped at 6`() {
        val jobs = DemoDataProvider.sampleJobs(1_000_000L)
        val tasks = helper.generateSuggestedTasks(jobs, 1_000_000L)
        assertTrue(tasks.size in 1..6)
    }
}
