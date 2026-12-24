package com.jobmatch.app.ui.screens.insights

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jobmatch.app.data.repository.JobRepository
import com.jobmatch.app.domain.model.ScoreBand
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject

data class InsightsUiState(
    val totalJobs: Int = 0,
    val strongCount: Int = 0,
    val goodCount: Int = 0,
    val weakCount: Int = 0,
    val jobsPerDay: List<Pair<String, Int>> = emptyList(),
    val topMissingSkills: List<Pair<String, Int>> = emptyList()
)

@HiltViewModel
class InsightsViewModel @Inject constructor(
    jobRepository: JobRepository
) : ViewModel() {

    private val fmt = DateTimeFormatter.ofPattern("dd MMM")

    val uiState: StateFlow<InsightsUiState> = jobRepository.observeAllJobs().map { jobs ->
        val strong = jobs.count { it.scoreBand == ScoreBand.STRONG }
        val good = jobs.count { it.scoreBand == ScoreBand.GOOD }
        val weak = jobs.count { it.scoreBand == ScoreBand.WEAK }

        val perDay = jobs.groupBy { job ->
            Instant.ofEpochMilli(job.postedAtEpochMs)
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
        }.entries
            .sortedByDescending { it.key }
            .take(7)
            .map { it.key.format(fmt) to it.value.size }

        val missing = jobs.flatMap { it.missingSkills }
            .groupingBy { it.trim() }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(10)
            .map { it.key to it.value }

        InsightsUiState(
            totalJobs = jobs.size,
            strongCount = strong,
            goodCount = good,
            weakCount = weak,
            jobsPerDay = perDay,
            topMissingSkills = missing
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = InsightsUiState()
    )
}
