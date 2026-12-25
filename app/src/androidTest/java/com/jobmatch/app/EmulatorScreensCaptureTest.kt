package com.jobmatch.app

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import java.io.File
import java.io.FileOutputStream

@RunWith(AndroidJUnit4::class)
class EmulatorScreensCaptureTest {

    val composeRule = createAndroidComposeRule<MainActivity>()

    private val cleanAppStateRule = TestRule { base, _ ->
        object : Statement() {
            override fun evaluate() {
                val ctx = ApplicationProvider.getApplicationContext<Context>()
                ctx.deleteDatabase("jobmatch.db")
                File(ctx.filesDir, "datastore").deleteRecursively()
                base.evaluate()
            }
        }
    }

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(cleanAppStateRule).around(composeRule)

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun captureAllScreensAndRefreshDemoFlow() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val outDir = File(ctx.getExternalFilesDir(null), "screenshots").apply {
            deleteRecursively()
            mkdirs()
        }

        // 1. Onboarding
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText("Welcome to JobMatch").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        saveScreenshot(outDir, "01_onboarding.png")

        // Launch Demo Mode -> Home
        composeRule.onNodeWithText("Launch Demo Mode").performClick()
        composeRule.waitUntil(15_000) {
            composeRule.onAllNodesWithText("Your daily curated job brief").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText("Senior Android Engineer (Jetpack Compose)").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        saveScreenshot(outDir, "02_home_top.png")

        // Trigger Refresh now (runs Demo/mock refresh)
        composeRule.onNodeWithText("Refresh now").performClick()
        composeRule.waitForIdle()
        saveScreenshot(outDir, "03_home_after_refresh.png")

        // Scroll Home to capture embedded Insights section
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Most Frequently Missing Skills"))
        composeRule.waitForIdle()
        saveScreenshot(outDir, "04_home_insights.png")

        // 2. Jobs Tab & Sort Menu
        composeRule.onNodeWithText("Jobs").performClick()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText("Highest Score").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        saveScreenshot(outDir, "05_jobs.png")

        composeRule.onNodeWithText("Highest Score").performClick()
        composeRule.waitForIdle()
        saveScreenshot(outDir, "06_jobs_sort_menu.png")
        composeRule.onNodeWithText("Company A-Z").performClick()
        composeRule.waitForIdle()
        saveScreenshot(outDir, "07_jobs_sorted_company.png")

        // 3. Job Detail
        composeRule.onNodeWithText("Senior Android Engineer (Jetpack Compose)").performClick()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText("Score Breakdown").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        saveScreenshot(outDir, "08_job_detail.png")
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.waitForIdle()

        // 4. Tracker Tab
        composeRule.onNodeWithText("Tracker").performClick()
        composeRule.waitForIdle()
        saveScreenshot(outDir, "09_tracker.png")

        // 5. Actions Tab
        composeRule.onNodeWithText("Actions").performClick()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText("Recruiter Reply Helper").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        saveScreenshot(outDir, "10_actions.png")

        // 6. Profile Screen
        composeRule.onNodeWithContentDescription("Profile").performClick()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText("Profile & Resume").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        saveScreenshot(outDir, "11_profile.png")
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.waitForIdle()

        // 7. Settings Screen (top + keys section with inline Test error)
        composeRule.onNodeWithContentDescription("Settings").performClick()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText("API Keys (Encrypted on Device)").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        saveScreenshot(outDir, "12_settings_top.png")

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Gemini API Key (aistudio.google.com)"))
        composeRule.onAllNodesWithText("Test")[0].performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Enter or save your Gemini API key first").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        saveScreenshot(outDir, "13_settings_keys.png")
    }

    private fun saveScreenshot(outDir: File, fileName: String) {
        val bitmap: Bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
            ?: error("UiAutomation returned null screenshot for $fileName")
        FileOutputStream(File(outDir, fileName)).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
        bitmap.recycle()
    }
}
