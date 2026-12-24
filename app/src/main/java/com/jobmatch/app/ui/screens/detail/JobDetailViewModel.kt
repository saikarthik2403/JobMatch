package com.jobmatch.app.ui.screens.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jobmatch.app.data.repository.JobRepository
import com.jobmatch.app.domain.model.JobPosting
import com.jobmatch.app.domain.model.TrackerStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class JobDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val jobRepository: JobRepository
) : ViewModel() {

    private val jobId: String = savedStateHandle.get<String>("jobId") ?: ""

    val job: StateFlow<JobPosting?> = jobRepository.observeJobById(jobId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    fun markSaved() {
        viewModelScope.launch {
            val current = job.value ?: return@launch
            val next = if (current.trackerStatus == TrackerStatus.SAVED) null else TrackerStatus.SAVED
            jobRepository.updateTrackerStatus(current.id, next)
        }
    }

    fun markApplied() {
        viewModelScope.launch {
            val current = job.value ?: return@launch
            jobRepository.updateTrackerStatus(current.id, TrackerStatus.APPLIED)
        }
    }
}
