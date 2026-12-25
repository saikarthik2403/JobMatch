package com.jobmatch.app.ui.screens.jobs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jobmatch.app.data.repository.JobRepository
import com.jobmatch.app.domain.model.JobPosting
import com.jobmatch.app.domain.model.JobSourceType
import com.jobmatch.app.domain.model.WorkMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class JobSortOption(val label: String) {
    SCORE_DESC("Highest Score"),
    DATE_DESC("Newest First"),
    COMPANY_ASC("Company A-Z")
}

data class JobFilterState(
    val query: String = "",
    val minScore: Int = 0,
    val locationFilter: String = "",
    val workMode: WorkMode? = null,
    val sourceFilter: JobSourceType? = null,
    val maxDaysOld: Int? = null,
    val maxExperienceYears: Int? = null,
    val sortOption: JobSortOption = JobSortOption.SCORE_DESC
)

data class AllJobsUiState(
    val jobs: List<JobPosting> = emptyList(),
    val totalCount: Int = 0,
    val filter: JobFilterState = JobFilterState()
)

@HiltViewModel
class AllJobsViewModel @Inject constructor(
    private val jobRepository: JobRepository
) : ViewModel() {

    private val filterFlow = MutableStateFlow(JobFilterState())

    val uiState: StateFlow<AllJobsUiState> = combine(
        jobRepository.observeAllJobs(),
        filterFlow
    ) { allJobs, filter ->
        val now = System.currentTimeMillis()
        val filtered = allJobs.filter { job ->
            val matchesQuery = filter.query.isBlank() ||
                job.title.contains(filter.query, ignoreCase = true) ||
                job.company.contains(filter.query, ignoreCase = true) ||
                job.description.contains(filter.query, ignoreCase = true) ||
                job.requiredSkills.any { it.contains(filter.query, ignoreCase = true) }

            val matchesScore = job.matchScore >= filter.minScore
            val matchesLocation = filter.locationFilter.isBlank() ||
                job.location.contains(filter.locationFilter, ignoreCase = true)
            val matchesWorkMode = filter.workMode == null || job.workMode == filter.workMode
            val matchesSource = filter.sourceFilter == null || job.source == filter.sourceFilter
            val matchesDate = filter.maxDaysOld == null ||
                (now - job.postedAtEpochMs) <= filter.maxDaysOld * 86_400_000L
            val matchesExp = filter.maxExperienceYears == null ||
                job.experienceYearsRequired == null ||
                job.experienceYearsRequired <= filter.maxExperienceYears

            matchesQuery && matchesScore && matchesLocation && matchesWorkMode && matchesSource && matchesDate && matchesExp
        }.let { list ->
            when (filter.sortOption) {
                JobSortOption.SCORE_DESC -> list.sortedByDescending { it.matchScore }
                JobSortOption.DATE_DESC -> list.sortedByDescending { it.postedAtEpochMs }
                JobSortOption.COMPANY_ASC -> list.sortedBy { it.company.lowercase() }
            }
        }
        AllJobsUiState(
            jobs = filtered,
            totalCount = allJobs.size,
            filter = filter
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AllJobsUiState()
        )

    fun setQuery(q: String) = filterFlow.update { it.copy(query = q) }
    fun setMinScore(score: Int) = filterFlow.update { it.copy(minScore = score) }
    fun setLocation(loc: String) = filterFlow.update { it.copy(locationFilter = loc) }
    fun setWorkMode(mode: WorkMode?) = filterFlow.update { it.copy(workMode = mode) }
    fun setSource(source: JobSourceType?) = filterFlow.update { it.copy(sourceFilter = source) }
    fun setMaxDaysOld(days: Int?) = filterFlow.update { it.copy(maxDaysOld = days) }
    fun setMaxExperience(years: Int?) = filterFlow.update { it.copy(maxExperienceYears = years) }
    fun setSort(sort: JobSortOption) = filterFlow.update { it.copy(sortOption = sort) }
    fun clearFilters() = filterFlow.update { JobFilterState(query = it.query) }

    fun toggleSave(job: JobPosting) {
        viewModelScope.launch {
            val next = if (job.trackerStatus == com.jobmatch.app.domain.model.TrackerStatus.SAVED) null
            else com.jobmatch.app.domain.model.TrackerStatus.SAVED
            jobRepository.updateTrackerStatus(job.id, next)
        }
    }
}
