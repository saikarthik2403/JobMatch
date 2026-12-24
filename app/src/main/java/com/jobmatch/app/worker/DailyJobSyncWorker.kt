package com.jobmatch.app.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.jobmatch.app.data.repository.JobRepository
import com.jobmatch.app.data.repository.ProfileRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class DailyJobSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val jobRepository: JobRepository,
    private val profileRepository: ProfileRepository,
    private val notificationHelper: NotificationHelper
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return runCatching {
            val summary = jobRepository.refreshLiveOrDemo()
            val minScore = profileRepository.getProfile()?.minMatchScore ?: 60
            if (summary.aboveMinCount > 0) {
                notificationHelper.showDailyMatchNotification(
                    newMatchesAboveMin = summary.aboveMinCount,
                    topScore = summary.topScore,
                    minScore = minScore
                )
            }
            Result.success()
        }.getOrElse {
            if (runAttemptCount < 2) Result.retry() else Result.failure()
        }
    }
}
