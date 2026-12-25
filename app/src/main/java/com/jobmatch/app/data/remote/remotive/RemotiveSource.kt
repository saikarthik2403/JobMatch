package com.jobmatch.app.data.remote.remotive

import com.jobmatch.app.core.datastore.PreferencesRepository
import com.jobmatch.app.core.util.HtmlUtils
import com.jobmatch.app.data.remote.JobQuery
import com.jobmatch.app.data.remote.JobSource
import com.jobmatch.app.data.remote.JobSourceFetchResult
import com.jobmatch.app.domain.model.JobPosting
import com.jobmatch.app.domain.model.JobSourceType
import com.jobmatch.app.domain.model.WorkMode
import kotlinx.coroutines.flow.first
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Query
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class RemotiveResponse(
    @SerialName("job-count") val jobCount: Int = 0,
    val jobs: List<RemotiveJobDto> = emptyList()
)

@Serializable
data class RemotiveJobDto(
    val id: Long = 0,
    val url: String = "",
    val title: String = "",
    @SerialName("company_name") val companyName: String = "",
    val category: String = "",
    val tags: List<String> = emptyList(),
    @SerialName("job_type") val jobType: String = "",
    @SerialName("publication_date") val publicationDate: String? = null,
    @SerialName("candidate_required_location") val candidateRequiredLocation: String = "",
    val salary: String = "",
    val description: String = ""
)

interface RemotiveApi {
    @GET("api/remote-jobs")
    suspend fun fetchRemoteJobs(
        @Query("category") category: String? = null,
        @Query("search") search: String? = null,
        @Query("limit") limit: Int = 50
    ): RemotiveResponse
}

object RemotiveMapper {
    fun toDomain(dto: RemotiveJobDto, nowEpochMs: Long = System.currentTimeMillis()): JobPosting {
        val plainDesc = HtmlUtils.htmlToPlainText(dto.description)
        val location = dto.candidateRequiredLocation.trim().ifBlank { "Worldwide (Remote)" }
        return JobPosting(
            id = "remotive_${dto.id}",
            externalId = dto.id.toString(),
            source = JobSourceType.REMOTIVE,
            sourceAttribution = "Remotive (remotive.com)",
            sourceUrl = dto.url,
            applyUrl = dto.url,
            title = dto.title.trim().ifBlank { "Remote Role" },
            company = dto.companyName.trim().ifBlank { "Company" },
            location = location,
            workMode = WorkMode.REMOTE,
            description = plainDesc,
            isSnippetOnly = false,
            postedAtEpochMs = HtmlUtils.parseIsoToEpochMs(dto.publicationDate, nowEpochMs),
            fetchedAtEpochMs = nowEpochMs,
            salaryText = dto.salary.trim(),
            requiredSkills = dto.tags.map { it.trim() }.filter { it.isNotBlank() }.take(12)
        )
    }
}

@Singleton
class RemotiveSource @Inject constructor(
    private val api: RemotiveApi,
    private val preferencesRepository: PreferencesRepository
) : JobSource {

    override val sourceType: JobSourceType = JobSourceType.REMOTIVE

    override suspend fun fetchJobs(query: JobQuery): JobSourceFetchResult = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val settings = preferencesRepository.settingsFlow.first()
        if (!settings.remotiveEnabled) {
            return@withContext JobSourceFetchResult(sourceType, "Remotive", emptyList(), skippedReason = "Disabled in Settings")
        }
        if (!preferencesRepository.canConsumeDailyQuota(JobSourceType.REMOTIVE, MAX_DAILY_CALLS)) {
            return@withContext JobSourceFetchResult(sourceType, "Remotive", emptyList(), skippedReason = "Daily 4-fetch limit reached")
        }

        try {
            val resp = api.fetchRemoteJobs(category = "software-dev", limit = 60)
            preferencesRepository.incrementDailyQuota(JobSourceType.REMOTIVE, 1)
            val now = System.currentTimeMillis()
            val jobs = resp.jobs.take(60).map { RemotiveMapper.toDomain(it, now) }
            val filtered = (resp.jobs.size - jobs.size).coerceAtLeast(0)
            JobSourceFetchResult(
                source = sourceType,
                sourceLabel = "Remotive",
                jobs = jobs,
                rawFetchedCount = resp.jobs.size,
                filteredOutCount = filtered
            )
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (err: Exception) {
            JobSourceFetchResult(
                source = sourceType,
                sourceLabel = "Remotive",
                jobs = emptyList(),
                errorMessage = err.message ?: "Remotive request failed"
            )
        }
    }

    companion object {
        const val BASE_URL = "https://remotive.com/"
        const val MAX_DAILY_CALLS = 4
    }
}
