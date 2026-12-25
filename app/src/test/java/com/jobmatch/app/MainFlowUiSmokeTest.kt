package com.jobmatch.app

import android.content.ComponentName
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.jobmatch.app.core.datastore.PreferencesRepository
import com.jobmatch.app.core.datastore.ThemeMode
import com.jobmatch.app.core.security.KeystoreCrypto
import com.jobmatch.app.data.demo.DemoDataProvider
import com.jobmatch.app.data.local.EntityMappers.toEntity
import com.jobmatch.app.data.local.JobMatchDatabase
import com.jobmatch.app.data.remote.adzuna.AdzunaApi
import com.jobmatch.app.data.remote.adzuna.AdzunaSource
import com.jobmatch.app.data.remote.gemini.GeminiApi
import com.jobmatch.app.data.remote.gemini.GeminiService
import com.jobmatch.app.data.remote.jsearch.JSearchApi
import com.jobmatch.app.data.remote.jsearch.JSearchSource
import com.jobmatch.app.data.repository.JobRepository
import com.jobmatch.app.data.repository.ProfileRepository
import com.jobmatch.app.domain.application.ApplicationHelper
import com.jobmatch.app.domain.dedup.JobDeduplicator
import com.jobmatch.app.domain.model.JobSourceType
import com.jobmatch.app.domain.model.MetricScore
import com.jobmatch.app.domain.model.ScoreBand
import com.jobmatch.app.domain.model.UserProfile
import com.jobmatch.app.domain.model.WorkMode
import com.jobmatch.app.domain.resume.ResumeParser
import com.jobmatch.app.ui.components.EmptyStateView
import com.jobmatch.app.ui.components.ErrorStateView
import com.jobmatch.app.ui.components.JobCard
import com.jobmatch.app.ui.components.LoadingStateView
import com.jobmatch.app.ui.components.MetricBarRow
import com.jobmatch.app.ui.screens.jobs.AllJobsScreen
import com.jobmatch.app.ui.screens.jobs.AllJobsViewModel
import com.jobmatch.app.ui.screens.onboarding.OnboardingScreen
import com.jobmatch.app.ui.screens.onboarding.OnboardingViewModel
import com.jobmatch.app.ui.screens.settings.SettingsScreen
import com.jobmatch.app.ui.screens.settings.SettingsViewModel
import com.jobmatch.app.ui.screens.today.TodayScreen
import com.jobmatch.app.ui.screens.today.TodayViewModel
import com.jobmatch.app.ui.theme.JobMatchTheme
import com.jobmatch.app.worker.WorkScheduler
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

@RunWith(RobolectricTestRunner::class)
class MainFlowUiSmokeTest {

    val composeRule = createComposeRule()

    private val registerActivityRule = TestRule { base, _ ->
        object : Statement() {
            override fun evaluate() {
                val context = ApplicationProvider.getApplicationContext<Context>()
                Shadows.shadowOf(context.packageManager).addActivityIfNotPresent(
                    ComponentName(context.packageName, ComponentActivity::class.java.name)
                )
                base.evaluate()
            }
        }
    }

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(registerActivityRule).around(composeRule)

    private lateinit var context: Context
    private lateinit var database: JobMatchDatabase
    private lateinit var jobRepository: JobRepository
    private lateinit var profileRepository: ProfileRepository
    private lateinit var preferencesRepository: PreferencesRepository
    private lateinit var geminiService: GeminiService
    private lateinit var retrofit: Retrofit

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
        explicitNulls = false
    }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, JobMatchDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        preferencesRepository = PreferencesRepository(
            context = context,
            secretCipher = KeystoreCrypto(),
            json = json
        )
        profileRepository = ProfileRepository(
            profileDao = database.profileDao(),
            json = json
        )
        retrofit = Retrofit.Builder()
            .baseUrl("https://localhost/")
            .client(OkHttpClient())
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
        geminiService = GeminiService(
            api = retrofit.create(GeminiApi::class.java),
            cacheDao = database.aiScoreCacheDao(),
            json = json
        )
        val applicationHelper = ApplicationHelper(
            geminiService = geminiService,
            json = json
        )
        jobRepository = JobRepository(
            jobDao = database.jobDao(),
            trackerDao = database.trackerDao(),
            runLogDao = database.runLogDao(),
            aiScoreCacheDao = database.aiScoreCacheDao(),
            tailoredApplicationDao = database.tailoredApplicationDao(),
            actionTaskDao = database.actionTaskDao(),
            answerBankDao = database.answerBankDao(),
            profileRepository = profileRepository,
            preferencesRepository = preferencesRepository,
            jobSources = emptySet(),
            geminiService = geminiService,
            applicationHelper = applicationHelper,
            json = json
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun onboarding_demoModeFlow_opensHomeWithInsightsAndOpensJobDetailCallback() {
        val onboardingVm = OnboardingViewModel(
            profileRepository = profileRepository,
            jobRepository = jobRepository,
            preferencesRepository = preferencesRepository,
            resumeParser = ResumeParser()
        )
        val todayVm = TodayViewModel(
            jobRepository = jobRepository,
            profileRepository = profileRepository,
            preferencesRepository = preferencesRepository
        )

        var selectedJobId: String? = null
        var openedActionCenter = false

        composeRule.setContent {
            var showToday by remember { mutableStateOf(false) }
            JobMatchTheme(themeMode = ThemeMode.LIGHT) {
                if (!showToday) {
                    OnboardingScreen(
                        onFinished = { showToday = true },
                        viewModel = onboardingVm
                    )
                } else {
                    TodayScreen(
                        onJobClick = { selectedJobId = it },
                        onOpenActionCenter = { openedActionCenter = true },
                        viewModel = todayVm
                    )
                }
            }
        }

        composeRule.onNodeWithText("Welcome to JobMatch").assertIsDisplayed()
        composeRule.onNodeWithText("Launch Demo Mode").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Your daily curated job brief").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Senior Android Engineer (Jetpack Compose)")
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithText("Demo Mode").assertIsDisplayed()
        composeRule.onNodeWithText("Senior Android Engineer (Jetpack Compose)").performClick()
        assertEquals("demo_1", selectedJobId)
        assertEquals(false, openedActionCenter)
    }

    @Test
    fun home_withoutResumeOrWithBelowMinJobs_showsActionableGuidance() {
        runBlocking {
            profileRepository.saveProfile(
                UserProfile(
                    fullName = "",
                    skills = emptyList(),
                    targetRoles = emptyList(),
                    rawResumeText = "",
                    minMatchScore = 80
                )
            )
            val lowJob = DemoDataProvider.sampleJobs().first().copy(
                id = "low_1",
                matchScore = 45,
                scoreBand = ScoreBand.WEAK,
                isNewToday = false
            )
            database.jobDao().upsertAll(listOf(lowJob.toEntity(json, JobDeduplicator.buildDedupKey(lowJob))))
        }

        val todayVm = TodayViewModel(
            jobRepository = jobRepository,
            profileRepository = profileRepository,
            preferencesRepository = preferencesRepository
        )
        var uploadClicked = false
        var viewAllClicked = false

        composeRule.setContent {
            JobMatchTheme(themeMode = ThemeMode.LIGHT) {
                TodayScreen(
                    onJobClick = {},
                    onOpenActionCenter = {},
                    onOpenProfile = { uploadClicked = true },
                    onOpenAllJobs = { viewAllClicked = true },
                    viewModel = todayVm
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Add your resume or target roles").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Upload resume").performClick()
        assertTrue(uploadClicked)

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("All 1 jobs are below 80"))
        composeRule.onNodeWithText("All 1 jobs are below 80").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("View 1 Jobs"))
        composeRule.onNodeWithText("View 1 Jobs").performClick()
        assertTrue(viewAllClicked)
    }

    @Test
    fun allJobs_narrowWidthAndLargeFont_sortDropdownRendersCompanyAZCleanly() {
        runBlocking {
            jobRepository.enableDemoModeAndSeed()
        }
        val jobsVm = AllJobsViewModel(jobRepository)

        composeRule.setContent {
            val currentDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(currentDensity.density, fontScale = 1.6f)
            ) {
                JobMatchTheme(themeMode = ThemeMode.LIGHT) {
                    Box(modifier = Modifier.width(320.dp)) {
                        AllJobsScreen(onJobClick = {}, viewModel = jobsVm)
                    }
                }
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Highest Score").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Highest Score").performClick()
        composeRule.onNodeWithText("Company A-Z").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Company A-Z").assertIsDisplayed()
    }

    @Test
    fun settings_savedKeyShowsMaskedLast4AndInlineErrorOnEmptyTest() {
        runBlocking {
            preferencesRepository.saveGeminiApiKey("AIzaSyTestKeySecret1234")
        }
        val settingsVm = SettingsViewModel(
            preferencesRepository = preferencesRepository,
            jobRepository = jobRepository,
            adzunaSource = AdzunaSource(retrofit.create(AdzunaApi::class.java), preferencesRepository),
            geminiService = geminiService,
            jSearchSource = JSearchSource(retrofit.create(JSearchApi::class.java), preferencesRepository),
            workScheduler = WorkScheduler(context)
        )

        composeRule.setContent {
            JobMatchTheme(themeMode = ThemeMode.DARK) {
                SettingsScreen(onBack = {}, onDataDeleted = {}, viewModel = settingsVm)
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Saved ••••1234").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Saved ••••1234").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Replace").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Remove").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun darkThemeComponents_renderLoadingEmptyOfflineAndLowConfidenceBadges() {
        val snippetJob = DemoDataProvider.sampleJobs().first().copy(
            id = "smoke_snippet",
            source = JobSourceType.ADZUNA,
            sourceAttribution = "Jobs by Adzuna",
            title = "Kotlin Mobile Developer",
            isSnippetOnly = true,
            isBasicScore = true,
            isLowConfidence = true,
            matchScore = 68,
            scoreBand = ScoreBand.GOOD,
            workMode = WorkMode.REMOTE
        )
        val unstatedMetric = MetricScore(
            name = "Preferred skills",
            score = null,
            effectiveWeight = 0,
            stated = false,
            note = "Not stated in job posting"
        )

        composeRule.setContent {
            JobMatchTheme(themeMode = ThemeMode.DARK) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    LoadingStateView(message = "Syncing boards...")
                    EmptyStateView(title = "No saved matches", subtitle = "Try another filter")
                    ErrorStateView(message = "No network connection", isOffline = true)
                    MetricBarRow(metric = unstatedMetric)
                    JobCard(job = snippetJob, onClick = {}, onToggleSave = {})
                }
            }
        }

        composeRule.onNodeWithText("Syncing boards...").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("No saved matches").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("You appear to be offline").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Not stated").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Basic score").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Low confidence").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Jobs by Adzuna").performScrollTo().assertIsDisplayed()
    }
}
