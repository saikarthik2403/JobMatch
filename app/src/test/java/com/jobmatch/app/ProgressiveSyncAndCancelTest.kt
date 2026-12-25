package com.jobmatch.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.jobmatch.app.core.datastore.PreferencesRepository
import com.jobmatch.app.core.security.KeystoreCrypto
import com.jobmatch.app.data.demo.DemoDataProvider
import com.jobmatch.app.data.local.JobMatchDatabase
import com.jobmatch.app.data.remote.JobQuery
import com.jobmatch.app.data.remote.JobSource
import com.jobmatch.app.data.remote.JobSourceFetchResult
import com.jobmatch.app.data.remote.gemini.GeminiApi
import com.jobmatch.app.data.remote.gemini.GeminiService
import com.jobmatch.app.data.repository.JobRepository
import com.jobmatch.app.data.repository.ProfileRepository
import com.jobmatch.app.domain.application.ApplicationHelper
import com.jobmatch.app.domain.model.JobSourceType
import com.jobmatch.app.domain.model.SyncPhase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

@RunWith(RobolectricTestRunner::class)
class ProgressiveSyncAndCancelTest {

    private lateinit var db: JobMatchDatabase
    private lateinit var prefs: PreferencesRepository
    private lateinit var profileRepo: ProfileRepository
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = false }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, JobMatchDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = PreferencesRepository(context, KeystoreCrypto(), json)
        runBlocking { prefs.clearAll() }
        profileRepo = ProfileRepository(db.profileDao(), json)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun buildRepo(sources: Set<JobSource>): JobRepository {
        val dummyApi = Retrofit.Builder()
            .baseUrl("https://localhost/")
            .client(OkHttpClient())
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(GeminiApi::class.java)
        val gemini = GeminiService(dummyApi, db.aiScoreCacheDao(), json)
        return JobRepository(
            jobDao = db.jobDao(),
            trackerDao = db.trackerDao(),
            runLogDao = db.runLogDao(),
            aiScoreCacheDao = db.aiScoreCacheDao(),
            tailoredApplicationDao = db.tailoredApplicationDao(),
            actionTaskDao = db.actionTaskDao(),
            answerBankDao = db.answerBankDao(),
            profileRepository = profileRepo,
            preferencesRepository = prefs,
            jobSources = sources,
            geminiService = gemini,
            applicationHelper = ApplicationHelper(gemini, json),
            json = json
        )
    }

    @Test
    fun `fast source saves immediately before slow source completes and logs filtered counts`() = runBlocking {
        profileRepo.saveProfile(DemoDataProvider.sampleProfile())
        val fastJob = DemoDataProvider.sampleJobs().first().copy(id = "fast_1")
        val slowGate = CompletableDeferred<Unit>()

        val fastSource = object : JobSource {
            override val sourceType = JobSourceType.REMOTIVE
            override suspend fun fetchJobs(query: JobQuery): JobSourceFetchResult = JobSourceFetchResult(
                source = JobSourceType.REMOTIVE,
                sourceLabel = "Remotive",
                jobs = listOf(fastJob),
                rawFetchedCount = 5,
                filteredOutCount = 4
            )
        }
        val slowSource = object : JobSource {
            override val sourceType = JobSourceType.ARBEITNOW
            override suspend fun fetchJobs(query: JobQuery): JobSourceFetchResult {
                slowGate.await()
                return JobSourceFetchResult(
                    source = JobSourceType.ARBEITNOW,
                    sourceLabel = "Arbeitnow",
                    jobs = emptyList(),
                    errorMessage = "Simulated upstream failure"
                )
            }
        }

        val repo = buildRepo(setOf(fastSource, slowSource))
        repo.triggerInteractiveRefresh()

        // Wait until Remotive saves while Arbeitnow is still blocked on slowGate
        val deadline = System.currentTimeMillis() + 5_000L
        while (System.currentTimeMillis() < deadline) {
            if (db.jobDao().getAllJobsOnce().any { it.id == "fast_1" }) break
            delay(25)
        }

        assertTrue("Fast source job should already be saved before slow source ends", db.jobDao().getAllJobsOnce().any { it.id == "fast_1" })
        assertTrue("Refresh should still be in progress while slow source awaits", repo.refreshProgress.value.isRefreshing)

        // Release slow source -> refresh finishes cleanly and records run logs with filteredOutCount + error
        slowGate.complete(Unit)
        val endDeadline = System.currentTimeMillis() + 5_000L
        while (System.currentTimeMillis() < endDeadline && repo.refreshProgress.value.isRefreshing) {
            delay(25)
        }

        assertFalse(repo.refreshProgress.value.isRefreshing)
        val logs = repo.observeRunLogs().first()
        val remotiveLog = logs.firstOrNull { it.sourceName == "Remotive" }
        val arbeitnowLog = logs.firstOrNull { it.sourceName == "Arbeitnow" }
        assertEquals(5, remotiveLog?.fetchedCount)
        assertEquals(1, remotiveLog?.newSavedCount)
        assertEquals(4, remotiveLog?.filteredOutCount)
        assertEquals("Simulated upstream failure", arbeitnowLog?.errorMessage)
    }

    @Test
    fun `cancelInteractiveRefresh stops hung source cleanly and resets refreshing state`() = runBlocking {
        profileRepo.saveProfile(DemoDataProvider.sampleProfile())
        val hungSource = object : JobSource {
            override val sourceType = JobSourceType.GREENHOUSE
            override suspend fun fetchJobs(query: JobQuery): JobSourceFetchResult {
                delay(60_000L)
                return JobSourceFetchResult(JobSourceType.GREENHOUSE, "Greenhouse", emptyList())
            }
        }
        val repo = buildRepo(setOf(hungSource))
        repo.triggerInteractiveRefresh()

        val startWait = System.currentTimeMillis() + 3_000L
        while (System.currentTimeMillis() < startWait && !repo.refreshProgress.value.isRefreshing) {
            delay(15)
        }
        assertTrue(repo.refreshProgress.value.isRefreshing)

        repo.cancelInteractiveRefresh()
        delay(100)

        assertFalse(repo.refreshProgress.value.isRefreshing)
        assertEquals(
            SyncPhase.CANCELLED,
            repo.refreshProgress.value.sourceProgress.firstOrNull()?.phase
        )
    }
}
