package com.jobmatch.app.ui.screens.action

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jobmatch.app.data.repository.JobRepository
import com.jobmatch.app.domain.application.RecruiterReplyAnalysis
import com.jobmatch.app.domain.model.ActionTask
import com.jobmatch.app.domain.model.AnswerBankEntry
import com.jobmatch.app.domain.model.JobPosting
import com.jobmatch.app.domain.model.TailoredApplication
import com.jobmatch.app.domain.model.TrackerStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ReviewQueueItem(
    val job: JobPosting,
    val tailored: TailoredApplication
)

data class ActionCenterUiState(
    val reviewQueue: List<ReviewQueueItem> = emptyList(),
    val tasks: List<ActionTask> = emptyList(),
    val answerBank: List<AnswerBankEntry> = emptyList(),
    val trackedJobs: List<JobPosting> = emptyList(),
    val replyAnalysis: RecruiterReplyAnalysis? = null,
    val isAnalyzingReply: Boolean = false,
    val statusMessage: String? = null
)

@HiltViewModel
class ActionCenterViewModel @Inject constructor(
    private val jobRepository: JobRepository
) : ViewModel() {

    private val replyAnalysis = MutableStateFlow<RecruiterReplyAnalysis?>(null)
    private val isAnalyzingReply = MutableStateFlow(false)
    private val statusMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<ActionCenterUiState> = combine(
        jobRepository.observeAllJobs(),
        jobRepository.observeAllTailoredApplications(),
        jobRepository.observeActionTasks(),
        jobRepository.observeAnswerBank(),
        replyAnalysis,
        isAnalyzingReply,
        statusMessage
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val jobs = values[0] as List<JobPosting>
        @Suppress("UNCHECKED_CAST")
        val tailoredList = values[1] as List<TailoredApplication>
        @Suppress("UNCHECKED_CAST")
        val tasks = values[2] as List<ActionTask>
        @Suppress("UNCHECKED_CAST")
        val answers = values[3] as List<AnswerBankEntry>
        val analysis = values[4] as RecruiterReplyAnalysis?
        val analyzing = values[5] as Boolean
        val msg = values[6] as String?

        val jobMap = jobs.associateBy { it.id }
        val queue = tailoredList.mapNotNull { t ->
            val job = jobMap[t.jobId] ?: return@mapNotNull null
            ReviewQueueItem(job, t)
        }.take(3)

        ActionCenterUiState(
            reviewQueue = queue,
            tasks = tasks.take(6),
            answerBank = answers,
            trackedJobs = jobs.filter { it.trackerStatus != null },
            replyAnalysis = analysis,
            isAnalyzingReply = analyzing,
            statusMessage = msg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ActionCenterUiState()
    )

    fun toggleTask(task: ActionTask) {
        viewModelScope.launch {
            jobRepository.toggleTaskCompleted(task.id, !task.isCompleted)
        }
    }

    fun updateAnswer(entry: AnswerBankEntry, newAnswer: String) {
        viewModelScope.launch {
            jobRepository.saveAnswerBankEntry(entry.copy(answer = newAnswer))
            statusMessage.value = "Updated ${entry.label} on-device"
        }
    }

    fun addCustomAnswer(label: String, answer: String) {
        if (label.isBlank() || answer.isBlank()) return
        viewModelScope.launch {
            jobRepository.saveAnswerBankEntry(
                AnswerBankEntry(
                    questionKey = label.trim().lowercase().replace(Regex("\\s+"), "_"),
                    label = label.trim(),
                    answer = answer.trim()
                )
            )
            statusMessage.value = "Added to Answer Bank"
        }
    }

    fun analyzeRecruiterMessage(message: String, roleTitle: String, company: String) {
        if (message.isBlank()) return
        viewModelScope.launch {
            isAnalyzingReply.value = true
            runCatching {
                replyAnalysis.value = jobRepository.analyzeRecruiterReply(
                    recruiterMessage = message.trim(),
                    jobTitle = roleTitle.ifBlank { "Engineering Role" },
                    company = company.ifBlank { "Company" }
                )
            }.onFailure { err ->
                statusMessage.value = "Could not analyze reply: ${err.message}"
            }
            isAnalyzingReply.value = false
        }
    }

    fun confirmTrackerUpdateFromReply(jobId: String, status: TrackerStatus, notes: String) {
        viewModelScope.launch {
            jobRepository.updateTrackerStatus(jobId, status, notes)
            statusMessage.value = "Tracker updated to ${status.label}"
        }
    }
}
