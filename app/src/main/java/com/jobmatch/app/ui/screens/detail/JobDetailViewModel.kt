package com.jobmatch.app.ui.screens.detail

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jobmatch.app.data.repository.JobRepository
import com.jobmatch.app.data.repository.ProfileRepository
import com.jobmatch.app.domain.model.JobPosting
import com.jobmatch.app.domain.model.TailoredApplication
import com.jobmatch.app.domain.model.TrackerStatus
import com.jobmatch.app.domain.resume.ResumePdfExporter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class JobDetailUiState(
    val job: JobPosting? = null,
    val tailored: TailoredApplication? = null,
    val isPreparing: Boolean = false,
    val statusMessage: String? = null
)

@HiltViewModel
class JobDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val jobRepository: JobRepository,
    private val profileRepository: ProfileRepository,
    private val resumePdfExporter: ResumePdfExporter
) : ViewModel() {

    private val jobId: String = savedStateHandle.get<String>("jobId") ?: ""
    private val isPreparing = MutableStateFlow(false)
    private val statusMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<JobDetailUiState> = combine(
        jobRepository.observeJobById(jobId),
        jobRepository.observeTailoredApplication(jobId),
        isPreparing,
        statusMessage
    ) { job, tailored, preparing, msg ->
        JobDetailUiState(
            job = job,
            tailored = tailored,
            isPreparing = preparing,
            statusMessage = msg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = JobDetailUiState()
    )

    fun markSaved() {
        viewModelScope.launch {
            val current = uiState.value.job ?: return@launch
            val next = if (current.trackerStatus == TrackerStatus.SAVED) null else TrackerStatus.SAVED
            jobRepository.updateTrackerStatus(current.id, next)
        }
    }

    fun markApplied() {
        viewModelScope.launch {
            val current = uiState.value.job ?: return@launch
            jobRepository.updateTrackerStatus(current.id, TrackerStatus.APPLIED)
            statusMessage.value = "Marked as Applied in Tracker"
        }
    }

    fun prepareTailoredAndMessages() {
        viewModelScope.launch {
            isPreparing.value = true
            runCatching {
                jobRepository.prepareTailoredApplication(jobId)
            }.onFailure { err ->
                statusMessage.value = "Could not prepare draft: ${err.message}"
            }
            isPreparing.value = false
        }
    }

    fun approveTailored() {
        viewModelScope.launch {
            jobRepository.approveTailoredApplication(jobId)
            statusMessage.value = "Tailored resume approved! Ready to export PDF."
        }
    }

    fun exportTailoredPdf(context: Context) {
        viewModelScope.launch {
            val job = uiState.value.job ?: return@launch
            val tailored = uiState.value.tailored ?: return@launch
            val profile = profileRepository.getProfile() ?: return@launch
            runCatching {
                val file = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    resumePdfExporter.exportTailoredPdf(
                        context = context,
                        profile = profile,
                        tailored = tailored,
                        jobTitle = job.title,
                        company = job.company
                    )
                }
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(share, "Export Tailored Resume PDF"))
                statusMessage.value = "Exported ${file.name} (contact info added on-device)"
            }.onFailure { err ->
                statusMessage.value = "PDF export failed: ${err.message}"
            }
        }
    }
}
