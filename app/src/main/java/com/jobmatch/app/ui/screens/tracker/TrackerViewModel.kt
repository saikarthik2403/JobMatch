package com.jobmatch.app.ui.screens.tracker

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jobmatch.app.data.repository.JobRepository
import com.jobmatch.app.domain.model.JobPosting
import com.jobmatch.app.domain.model.TrackerStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TrackerUiState(
    val selectedStatus: TrackerStatus = TrackerStatus.SAVED,
    val jobsByStatus: Map<TrackerStatus, List<JobPosting>> = emptyMap()
)

@HiltViewModel
class TrackerViewModel @Inject constructor(
    private val jobRepository: JobRepository
) : ViewModel() {

    private val selectedStatus = MutableStateFlow(TrackerStatus.SAVED)

    val uiState: StateFlow<TrackerUiState> = combine(
        jobRepository.observeAllJobs(),
        selectedStatus
    ) { jobs, status ->
        val grouped = jobs.filter { it.trackerStatus != null }
            .groupBy { it.trackerStatus!! }
        TrackerUiState(
            selectedStatus = status,
            jobsByStatus = grouped
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TrackerUiState()
    )

    fun selectStatus(status: TrackerStatus) {
        selectedStatus.value = status
    }

    fun updateStatusAndNotes(jobId: String, status: TrackerStatus?, notes: String) {
        viewModelScope.launch {
            jobRepository.updateTrackerStatus(jobId, status, notes)
        }
    }
}
