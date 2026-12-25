package com.jobmatch.app.data.remote

import com.jobmatch.app.domain.model.JobPosting
import com.jobmatch.app.domain.model.JobSourceType
import com.jobmatch.app.domain.model.UserProfile

data class JobQuery(
    val what: String,
    val where: String,
    val targetRoles: List<String>,
    val skills: List<String>,
    val maxDaysOld: Int = 14
) {
    companion object {
        fun fromProfile(profile: UserProfile?): JobQuery {
            val primaryRole = profile?.targetRoles?.firstOrNull().orEmpty()
                .ifBlank { profile?.titles?.firstOrNull().orEmpty() }
                .ifBlank { "Software Engineer" }
            val primaryLocation = profile?.preferredLocations?.firstOrNull().orEmpty()
                .ifBlank { "India" }
            return JobQuery(
                what = primaryRole,
                where = primaryLocation,
                targetRoles = profile?.targetRoles.orEmpty(),
                skills = profile?.skills.orEmpty(),
                maxDaysOld = 14
            )
        }
    }
}

data class JobSourceFetchResult(
    val source: JobSourceType,
    val sourceLabel: String,
    val jobs: List<JobPosting>,
    val skippedReason: String? = null,
    val errorMessage: String? = null,
    val rawFetchedCount: Int = jobs.size,
    val filteredOutCount: Int = 0
)

interface JobSource {
    val sourceType: JobSourceType
    suspend fun fetchJobs(query: JobQuery): JobSourceFetchResult
}
