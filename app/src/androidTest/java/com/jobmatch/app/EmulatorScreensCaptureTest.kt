package com.jobmatch.app

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.printToLog
import androidx.compose.ui.test.swipeUp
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
        val outDir = File(ctx.filesDir, "screenshots").apply {
            deleteRecursively()
            mkdirs()
        }
        Log.i(TAG, "Screenshot output dir: ${outDir.absolutePath}")
        var currentStep = "00_init"

        try {
            currentStep = "01_onboarding"
            Log.i(TAG, "Step 1: Waiting for Onboarding")
            composeRule.waitUntil(WAIT_MS) {
                composeRule.onAllNodesWithText("Welcome to JobMatch").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.waitForIdle()
            saveScreenshot(outDir, "01_onboarding.png")

            currentStep = "02_demo_mode"
            Log.i(TAG, "Step 2: Launching Demo Mode")
            composeRule.onNodeWithText("Launch Demo Mode").performClick()
            composeRule.waitUntil(WAIT_MS) {
                composeRule.onAllNodesWithText("Your daily curated job brief").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.waitUntil(WAIT_MS) {
                composeRule.onAllNodesWithText("Senior Android Engineer (Jetpack Compose)").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.waitForIdle()
            saveScreenshot(outDir, "02_home_top.png")

            currentStep = "03_refresh_now"
            Log.i(TAG, "Step 3: Triggering Refresh now in Demo/Mock mode")
            composeRule.onNodeWithText("Refresh now").performClick()
            composeRule.waitUntil(WAIT_MS) {
                composeRule.onAllNodesWithText("Refresh now").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.waitForIdle()
            saveScreenshot(outDir, "03_home_after_refresh.png")

            currentStep = "04_home_insights"
            Log.i(TAG, "Step 4: Scrolling Home to Insights")
            composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Most Frequently Missing Skills"))
            composeRule.onNode(hasScrollAction()).performTouchInput { swipeUp() }
            composeRule.waitForIdle()
            saveScreenshot(outDir, "04_home_insights.png")

            currentStep = "05_jobs"
            Log.i(TAG, "Step 5: Navigating to Jobs tab & Sort menu")
            composeRule.onNodeWithText("Jobs").performClick()
            composeRule.waitUntil(WAIT_MS) {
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

            currentStep = "06_job_detail"
            Log.i(TAG, "Step 6: Opening Job Detail")
            composeRule.onAllNodes(hasScrollAction())[1].performScrollToNode(
                hasText("Senior Android Engineer (Jetpack Compose)")
            )
            composeRule.onNodeWithText("Senior Android Engineer (Jetpack Compose)").performClick()
            composeRule.waitUntil(WAIT_MS) {
                composeRule.onAllNodesWithText("Score Breakdown").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.waitForIdle()
            saveScreenshot(outDir, "08_job_detail.png")
            composeRule.onNodeWithContentDescription("Back").performClick()
            composeRule.waitForIdle()

            currentStep = "07_tracker"
            Log.i(TAG, "Step 7: Navigating to Tracker tab")
            composeRule.onNodeWithText("Tracker").performClick()
            composeRule.waitForIdle()
            saveScreenshot(outDir, "09_tracker.png")

            currentStep = "08_actions"
            Log.i(TAG, "Step 8: Navigating to Actions tab")
            composeRule.onNodeWithText("Actions").performClick()
            composeRule.waitUntil(WAIT_MS) {
                composeRule.onAllNodesWithText("Review Queue", substring = true).fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.waitForIdle()
            saveScreenshot(outDir, "10_actions.png")

            composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Recruiter Reply Helper"))
            composeRule.waitForIdle()
            saveScreenshot(outDir, "10b_actions_reply.png")

            currentStep = "09_profile"
            Log.i(TAG, "Step 9: Opening Profile")
            composeRule.onNodeWithContentDescription("Profile").performClick()
            composeRule.waitUntil(WAIT_MS) {
                composeRule.onAllNodesWithText("Profile & Resume").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.waitForIdle()
            saveScreenshot(outDir, "11_profile.png")
            composeRule.onNodeWithContentDescription("Back").performClick()
            composeRule.waitForIdle()

            currentStep = "10_settings"
            Log.i(TAG, "Step 10: Opening Settings & Testing Key Feedback")
            composeRule.onNodeWithContentDescription("Settings").performClick()
            composeRule.waitUntil(WAIT_MS) {
                composeRule.onAllNodesWithText("API Keys (Encrypted on Device)").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.waitForIdle()
            saveScreenshot(outDir, "12_settings_top.png")

            composeRule.onAllNodesWithText("Test")[0].performScrollTo().performClick()
            composeRule.waitUntil(WAIT_MS) {
                composeRule.onAllNodesWithText("Enter or save your Gemini API key first").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.waitForIdle()
            saveScreenshot(outDir, "13_settings_keys.png")

            composeRule.onNodeWithText("Dark").performScrollTo().performClick()
            composeRule.waitForIdle()
            saveScreenshot(outDir, "14_settings_dark.png")
        } catch (t: Throwable) {
            Log.e(TAG, "Failed at step $currentStep", t)
            runCatching { composeRule.onRoot(useUnmergedTree = true).printToLog("JobMatchTree") }
            runCatching { saveScreenshot(outDir, "99_failure_${currentStep}.png") }
            throw t
        }
    }

    private fun saveScreenshot(outDir: File, fileName: String) {
        val bitmap: Bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
            ?: error("UiAutomation returned null screenshot for $fileName")
        FileOutputStream(File(outDir, fileName)).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
        bitmap.recycle()
        Log.i(TAG, "Saved screenshot: $fileName")
    }

    companion object {
        private const val TAG = "JobMatchScreenshot"
        private const val WAIT_MS = 45_000L
    }
}
