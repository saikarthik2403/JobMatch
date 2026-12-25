package com.jobmatch.app.ui.screens.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jobmatch.app.core.datastore.AppSettings
import com.jobmatch.app.core.datastore.PreferencesRepository
import com.jobmatch.app.data.repository.JobRepository
import com.jobmatch.app.data.repository.ProfileRepository
import com.jobmatch.app.domain.model.ActionTask
import com.jobmatch.app.domain.model.JobPosting
import com.jobmatch.app.domain.model.RefreshProgressState
import com.jobmatch.app.domain.model.RunLogEntry
import com.jobmatch.app.domain.model.ScoreBand
import com.jobmatch.app.domain.model.TailoredApplication
import com.jobmatch.app.domain.model.TrackerStatus
import com.jobmatch.app.domain.model.UserProfile
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject

data class HomeInsightsSummary(
    val totalJobs: Int = 0,
    val strongCount: Int = 0,
    val goodCount: Int = 0,
    val weakCount: Int = 0,
    val jobsPerDay: List<Pair<String, Int>> = emptyList(),
    val topMissingSkills: List<Pair<String, Int>> = emptyList()
)

data class TodayUiState(
    val userName: String = "",
    val hasResumeOrRoles: Boolean = true,
    val jobs: List<JobPosting> = emptyList(),
    val totalAllJobsCount: Int = 0,
    val belowMinCount: Int = 0,
    val strongMatchesCount: Int = 0,
    val aboveMinCount: Int = 0,
    val topScore: Int = 0,
    val draftsReadyCount: Int = 0,
    val pendingTasksCount: Int = 0,
    val minMatchScore: Int = 60,
    val demoModeEnabled: Boolean = false,
    val runLogs: List<RunLogEntry> = emptyList(),
    val refreshProgress: RefreshProgressState = RefreshProgressState(),
    val insights: HomeInsightsSummary = HomeInsightsSummary(),
    val isRefreshing: Boolean = false,
    val refreshMessage: String? = null
)

@HiltViewModel
class TodayViewModel @Inject constructor(
    private val jobRepository: JobRepository,
    private val profileRepository: ProfileRepository,
    private val preferencesRepository: PreferencesRepository
) : ViewModel() {

    private val localMessage = MutableStateFlow<String?>(null)
    private val fmt = DateTimeFormatter.ofPattern("dd MMM")

    private val baseDataFlow = combine(
        jobRepository.observeTodayJobs(),
        jobRepository.observeAllJobs(),
        jobRepository.observeActionTasks(),
        jobRepository.observeAllTailoredApplications(),
        jobRepository.observeRunLogs()
    ) { todayJobs, allJobs, tasks, tailored, logs ->
        BaseHomeData(todayJobs, allJobs, tasks, tailored, logs)
    }

    private data class BaseHomeData(
        val todayJobs: List<JobPosting>,
        val allJobs: List<JobPosting>,
        val tasks: List<ActionTask>,
        val tailored: List<TailoredApplication>,
        val logs: List<RunLogEntry>
    )

    val uiState: StateFlow<TodayUiState> = combine(
        baseDataFlow,
        profileRepository.observeProfile(),
        preferencesRepository.settingsFlow,
        jobRepository.refreshProgress,
        localMessage
    ) { base, profile, settings, progress, manualMsg ->
        val minScore = profile?.minMatchScore ?: 60
        val sortedToday = base.todayJobs.sortedByDescending { it.matchScore }
        val sortedAll = base.allJobs.sortedByDescending { it.matchScore }
        val visibleHomeJobs = if (sortedToday.any { it.matchScore >= minScore }) {
            sortedToday.filter { it.matchScore >= minScore }
        } else {
            sortedToday
        }

        val hasResume = profile != null && (
            profile.rawResumeText.isNotBlank() ||
                profile.skills.isNotEmpty() ||
                profile.targetRoles.isNotEmpty()
            )

        val insights = computeInsights(sortedAll)
        val belowMin = sortedAll.count { it.matchScore < minScore }

        TodayUiState(
            userName = profile?.fullName.orEmpty(),
            hasResumeOrRoles = hasResume,
            jobs = visibleHomeJobs,
            totalAllJobsCount = sortedAll.size,
            belowMinCount = belowMin,
            strongMatchesCount = sortedAll.count { it.matchScore >= 80 },
            aboveMinCount = sortedAll.count { it.matchScore >= minScore },
            topScore = sortedAll.maxOfOrNull { it.matchScore } ?: 0,
            draftsReadyCount = base.tailored.count { !it.isApproved },
            pendingTasksCount = base.tasks.count { !it.isCompleted },
            minMatchScore = minScore,
            demoModeEnabled = settings.demoModeEnabled,
            runLogs = base.logs,
            refreshProgress = progress,
            insights = insights,
            isRefreshing = progress.isRefreshing,
            refreshMessage = manualMsg ?: progress.summaryMessage
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = TodayUiState()
        )

    private fun computeInsights(jobs: List<JobPosting>): HomeInsightsSummary {
        if (jobs.isEmpty()) return HomeInsightsSummary()
        val strong = jobs.count { it.scoreBand == ScoreBand.STRONG }
        val good = jobs.count { it.scoreBand == ScoreBand.GOOD }
        val weak = jobs.count { it.scoreBand == ScoreBand.WEAK }

        val perDay = jobs.groupBy { job ->
            Instant.ofEpochMilli(job.postedAtEpochMs)
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
        }.entries
            .sortedByDescending { it.key }
            .take(5)
            .map { it.key.format(fmt) to it.value.size }

        val missing = jobs.flatMap { it.missingSkills }
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(6)
            .map { it.key to it.value }

        return HomeInsightsSummary(
            totalJobs = jobs.size,
            strongCount = strong,
            goodCount = good,
            weakCount = weak,
            jobsPerDay = perDay,
            topMissingSkills = missing
        )
    }

    fun refreshNow() {
        localMessage.value = null
        jobRepository.triggerInteractiveRefresh()
    }

    fun cancelRefresh() {
        jobRepository.cancelInteractiveRefresh()
        localMessage.value = "Refresh cancelled"
    }

    fun loadDemoData() {
        viewModelScope.launch {
            localMessage.value = null
            jobRepository.enableDemoModeAndSeed()
            localMessage.value = "Demo Mode enabled"
        }
    }

    fun toggleSave(job: JobPosting) {
        viewModelScope.launch {
            val next = if (job.trackerStatus == TrackerStatus.SAVED) null else TrackerStatus.SAVED
            jobRepository.updateTrackerStatus(job.id, next)
        }
    }

    fun clearMessage() {
        localMessage.value = null
    }
}
