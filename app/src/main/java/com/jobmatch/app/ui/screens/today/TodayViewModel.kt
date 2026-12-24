package com.jobmatch.app.ui.screens.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jobmatch.app.core.datastore.AppSettings
import com.jobmatch.app.core.datastore.PreferencesRepository
import com.jobmatch.app.data.repository.JobRepository
import com.jobmatch.app.data.repository.ProfileRepository
import com.jobmatch.app.domain.model.ActionTask
import com.jobmatch.app.domain.model.JobPosting
import com.jobmatch.app.domain.model.RunLogEntry
import com.jobmatch.app.domain.model.TailoredApplication
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TodayUiState(
    val jobs: List<JobPosting> = emptyList(),
    val strongMatchesCount: Int = 0,
    val aboveMinCount: Int = 0,
    val topScore: Int = 0,
    val draftsReadyCount: Int = 0,
    val pendingTasksCount: Int = 0,
    val minMatchScore: Int = 60,
    val demoModeEnabled: Boolean = false,
    val runLogs: List<RunLogEntry> = emptyList(),
    val isRefreshing: Boolean = false,
    val refreshMessage: String? = null
)

@HiltViewModel
class TodayViewModel @Inject constructor(
    private val jobRepository: JobRepository,
    private val profileRepository: ProfileRepository,
    private val preferencesRepository: PreferencesRepository
) : ViewModel() {

    private val isRefreshing = MutableStateFlow(false)
    private val refreshMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<TodayUiState> = combine(
        jobRepository.observeTodayJobs(),
        jobRepository.observeActionTasks(),
        jobRepository.observeAllTailoredApplications(),
        jobRepository.observeRunLogs(),
        profileRepository.observeProfile(),
        preferencesRepository.settingsFlow,
        isRefreshing,
        refreshMessage
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val jobs = values[0] as List<JobPosting>
        @Suppress("UNCHECKED_CAST")
        val tasks = values[1] as List<ActionTask>
        @Suppress("UNCHECKED_CAST")
        val tailored = values[2] as List<TailoredApplication>
        @Suppress("UNCHECKED_CAST")
        val logs = values[3] as List<RunLogEntry>
        val profile = values[4] as com.jobmatch.app.domain.model.UserProfile?
        val settings = values[5] as AppSettings
        val refreshing = values[6] as Boolean
        val msg = values[7] as String?

        val minScore = profile?.minMatchScore ?: 60
        val sorted = jobs.sortedByDescending { it.matchScore }
        TodayUiState(
            jobs = sorted,
            strongMatchesCount = sorted.count { it.matchScore >= 80 },
            aboveMinCount = sorted.count { it.matchScore >= minScore },
            topScore = sorted.maxOfOrNull { it.matchScore } ?: 0,
            draftsReadyCount = tailored.count { !it.isApproved },
            pendingTasksCount = tasks.count { !it.isCompleted },
            minMatchScore = minScore,
            demoModeEnabled = settings.demoModeEnabled,
            runLogs = logs,
            isRefreshing = refreshing,
            refreshMessage = msg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TodayUiState()
    )

    fun refreshNow() {
        viewModelScope.launch {
            isRefreshing.value = true
            refreshMessage.value = null
            runCatching {
                val summary = jobRepository.refreshLiveOrDemo()
                val errNote = if (summary.sourceErrors.isNotEmpty()) {
                    " (${summary.sourceErrors.size} source warning)"
                } else ""
                refreshMessage.value = "Fetched ${summary.fetchedCount} jobs • ${summary.newSavedCount} new$errNote"
            }.onFailure { err ->
                refreshMessage.value = err.message ?: "Refresh failed"
            }
            isRefreshing.value = false
        }
    }

    fun loadDemoData() {
        viewModelScope.launch {
            isRefreshing.value = true
            jobRepository.enableDemoModeAndSeed()
            isRefreshing.value = false
            refreshMessage.value = "Demo Mode enabled"
        }
    }

    fun clearMessage() {
        refreshMessage.value = null
    }
}
