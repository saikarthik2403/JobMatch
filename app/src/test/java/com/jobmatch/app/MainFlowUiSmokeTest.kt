package com.jobmatch.app

import android.content.ComponentName
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.jobmatch.app.core.datastore.PreferencesRepository
import com.jobmatch.app.core.datastore.ThemeMode
import com.jobmatch.app.core.security.KeystoreCrypto
import com.jobmatch.app.data.demo.DemoDataProvider
import com.jobmatch.app.data.local.JobMatchDatabase
import com.jobmatch.app.data.remote.gemini.GeminiApi
import com.jobmatch.app.data.remote.gemini.GeminiService
import com.jobmatch.app.data.repository.JobRepository
import com.jobmatch.app.data.repository.ProfileRepository
import com.jobmatch.app.domain.application.ApplicationHelper
import com.jobmatch.app.domain.model.JobPosting
import com.jobmatch.app.domain.model.JobSourceType
import com.jobmatch.app.domain.model.MetricScore
import com.jobmatch.app.domain.model.ScoreBand
import com.jobmatch.app.domain.model.WorkMode
import com.jobmatch.app.domain.resume.ResumeParser
import com.jobmatch.app.ui.components.EmptyStateView
import com.jobmatch.app.ui.components.ErrorStateView
import com.jobmatch.app.ui.components.JobCard
import com.jobmatch.app.ui.components.LoadingStateView
import com.jobmatch.app.ui.components.MetricBarRow
import com.jobmatch.app.ui.screens.onboarding.OnboardingScreen
import com.jobmatch.app.ui.screens.onboarding.OnboardingViewModel
import com.jobmatch.app.ui.screens.today.TodayScreen
import com.jobmatch.app.ui.screens.today.TodayViewModel
import com.jobmatch.app.ui.theme.JobMatchTheme
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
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

    private lateinit var database: JobMatchDatabase
    private lateinit var jobRepository: JobRepository
    private lateinit var profileRepository: ProfileRepository
    private lateinit var preferencesRepository: PreferencesRepository

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
        explicitNulls = false
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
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
        val dummyApi = Retrofit.Builder()
            .baseUrl("https://localhost/")
            .client(OkHttpClient())
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(GeminiApi::class.java)
        val geminiService = GeminiService(
            api = dummyApi,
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
    fun onboarding_demoModeFlow_opensTodayScreenAndOpensJobDetailCallback() {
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
            composeRule.onAllNodesWithText("While You Were Away").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Senior Android Engineer (Jetpack Compose)")
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithText("Demo Mode").assertIsDisplayed()
        composeRule.onNodeWithText(
            "Match score measures skill, title, and location overlap only — it is not a probability of getting hired."
        ).assertIsDisplayed()

        composeRule.onNodeWithText("Senior Android Engineer (Jetpack Compose)").performClick()
        assertEquals("demo_1", selectedJobId)
        assertEquals(false, openedActionCenter)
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
                Column(modifier = androidx.compose.ui.Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                    LoadingStateView(message = "Syncing boards...")
                    EmptyStateView(title = "No saved matches", subtitle = "Try another filter")
                    ErrorStateView(message = "No network connection", isOffline = true)
                    MetricBarRow(metric = unstatedMetric)
                    JobCard(job = snippetJob, onClick = {})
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
