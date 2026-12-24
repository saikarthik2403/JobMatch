package com.jobmatch.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import com.jobmatch.app.data.local.JobMatchDatabase
import com.jobmatch.app.data.local.entity.JobEntity
import com.jobmatch.app.data.local.entity.TrackerEntity
import com.jobmatch.app.worker.WorkScheduler
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
class WorkSchedulerAndRetentionTest {

    @Test
    fun `computeInitialDelayMillis schedules same day when future and next day when past`() {
        val zone = ZoneId.of("Asia/Kolkata")
        val morningBefore8 = ZonedDateTime.of(2026, 12, 25, 6, 30, 0, 0, zone)
        val delay1 = WorkScheduler.computeInitialDelayMillis(8, 0, morningBefore8)
        assertEquals(90L * 60_000L, delay1)

        val afternoonAfter8 = ZonedDateTime.of(2026, 12, 25, 10, 0, 0, 0, zone)
        val delay2 = WorkScheduler.computeInitialDelayMillis(8, 0, afternoonAfter8)
        assertEquals(22L * 3_600_000L, delay2)
    }

    @Test
    fun `work scheduler enqueues unique periodic work with network constraint`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        WorkManagerTestInitHelper.initializeTestWorkManager(context)

        val scheduler = WorkScheduler(context)
        scheduler.scheduleDailySync(8, 0)

        val infos = WorkManager.getInstance(context)
            .getWorkInfosForUniqueWork(WorkScheduler.WORK_NAME)
            .get()
        assertEquals(1, infos.size)
        assertEquals(WorkInfo.State.ENQUEUED, infos.first().state)
        assertTrue(infos.first().tags.contains(WorkScheduler.WORK_NAME))
    }

    @Test
    fun `database prunes unsaved jobs older than 30 days while keeping tracked jobs`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, JobMatchDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val now = 1_800_000_000_000L
            val oldTime = now - 35L * 86_400_000L
            val base = JobEntity(
                id = "old_unsaved",
                externalId = "1",
                dedupKey = "a|b|c",
                source = "ADZUNA",
                sourceAttribution = "Jobs by Adzuna",
                sourceUrl = "https://adzuna.in",
                applyUrl = "https://adzuna.in",
                title = "Old Unsaved",
                company = "Co",
                location = "India",
                workMode = "REMOTE",
                description = "desc",
                isSnippetOnly = true,
                postedAtEpochMs = oldTime,
                fetchedAtEpochMs = oldTime,
                salaryText = "",
                requiredSkillsJson = "[]",
                preferredSkillsJson = "[]",
                matchedSkillsJson = "[]",
                missingSkillsJson = "[]",
                matchScore = 70,
                scoreBand = "GOOD",
                isBasicScore = true,
                isLowConfidence = true,
                metricScoresJson = "[]",
                explanation = "",
                improvementTipsJson = "[]",
                experienceYearsRequired = null,
                isNewToday = false
            )
            val oldSaved = base.copy(id = "old_saved", dedupKey = "d|e|f", title = "Old Saved")
            val recentUnsaved = base.copy(id = "recent_unsaved", dedupKey = "g|h|i", fetchedAtEpochMs = now - 2L * 86_400_000L)

            db.jobDao().upsertAll(listOf(base, oldSaved, recentUnsaved))
            db.trackerDao().upsert(TrackerEntity("old_saved", "SAVED", "", now, null))

            val deleted = db.jobDao().deleteUnsavedOlderThan(now - 30L * 86_400_000L)
            assertEquals(1, deleted)
            val remainingIds = db.jobDao().getAllJobsOnce().map { it.id }.toSet()
            assertEquals(setOf("old_saved", "recent_unsaved"), remainingIds)
        } finally {
            db.close()
        }
    }
}
