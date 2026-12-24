package com.jobmatch.app.ui.screens.action

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jobmatch.app.data.repository.JobRepository
import com.jobmatch.app.domain.model.ActionTask
import com.jobmatch.app.domain.model.AnswerBankEntry
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ActionCenterUiState(
    val tasks: List<ActionTask> = emptyList(),
    val answerBank: List<AnswerBankEntry> = emptyList()
)

@HiltViewModel
class ActionCenterViewModel @Inject constructor(
    private val jobRepository: JobRepository
) : ViewModel() {

    val uiState: StateFlow<ActionCenterUiState> = combine(
        jobRepository.observeActionTasks(),
        jobRepository.observeAnswerBank()
    ) { tasks, answers ->
        ActionCenterUiState(
            tasks = tasks.take(6),
            answerBank = answers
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
        }
    }
}
