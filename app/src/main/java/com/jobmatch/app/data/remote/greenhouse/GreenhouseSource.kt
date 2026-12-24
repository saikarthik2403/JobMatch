package com.jobmatch.app.data.remote.greenhouse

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
import retrofit2.http.Path
import retrofit2.http.Query
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class GreenhouseJobsResponse(
    val jobs: List<GreenhouseJobDto> = emptyList()
)

@Serializable
data class GreenhouseJobDto(
    val id: Long = 0,
    val title: String = "",
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("first_published") val firstPublished: String? = null,
    @SerialName("absolute_url") val absoluteUrl: String = "",
    @SerialName("company_name") val companyName: String? = null,
    val location: GreenhouseLocationDto? = null,
    val content: String? = null
)

@Serializable
data class GreenhouseLocationDto(
    val name: String? = null
)

interface GreenhouseApi {
    @GET("v1/boards/{company}/jobs")
    suspend fun fetchBoardJobs(
        @Path("company") company: String,
        @Query("content") content: Boolean = true
    ): GreenhouseJobsResponse
}

object GreenhouseMapper {
    fun toDomain(
        dto: GreenhouseJobDto,
        boardSlug: String,
        boardDisplayName: String,
        nowEpochMs: Long = System.currentTimeMillis()
    ): JobPosting {
        val plainDesc = HtmlUtils.htmlToPlainText(dto.content.orEmpty())
        val loc = dto.location?.name?.trim().orEmpty().ifBlank { "Location not specified" }
        val company = dto.companyName?.trim().orEmpty().ifBlank { boardDisplayName }
        val combined = "${dto.title} $loc $plainDesc".lowercase()
        val workMode = when {
            combined.contains("remote") -> WorkMode.REMOTE
            combined.contains("hybrid") -> WorkMode.HYBRID
            else -> WorkMode.UNSPECIFIED
        }
        return JobPosting(
            id = "gh_${boardSlug}_${dto.id}",
            externalId = dto.id.toString(),
            source = JobSourceType.GREENHOUSE,
            sourceAttribution = "Greenhouse ($company)",
            sourceUrl = dto.absoluteUrl,
            applyUrl = dto.absoluteUrl,
            title = dto.title.trim().ifBlank { "Role" },
            company = company,
            location = loc,
            workMode = workMode,
            description = plainDesc,
            isSnippetOnly = false,
            postedAtEpochMs = HtmlUtils.parseIsoToEpochMs(dto.updatedAt ?: dto.firstPublished, nowEpochMs),
            fetchedAtEpochMs = nowEpochMs
        )
    }
}

@Singleton
class GreenhouseSource @Inject constructor(
    private val api: GreenhouseApi,
    private val preferencesRepository: PreferencesRepository
) : JobSource {

    override val sourceType: JobSourceType = JobSourceType.GREENHOUSE

    override suspend fun fetchJobs(query: JobQuery): JobSourceFetchResult {
        val settings = preferencesRepository.settingsFlow.first()
        if (!settings.greenhouseEnabled) {
            return JobSourceFetchResult(sourceType, "Greenhouse", emptyList(), skippedReason = "Disabled in Settings")
        }
        val boards = settings.companyBoards.filter { it.ats == JobSourceType.GREENHOUSE && it.enabled }
        if (boards.isEmpty()) {
            return JobSourceFetchResult(sourceType, "Greenhouse", emptyList(), skippedReason = "No enabled boards")
        }

        val collected = mutableListOf<JobPosting>()
        val errors = mutableListOf<String>()
        val now = System.currentTimeMillis()
        for (board in boards) {
            runCatching {
                val resp = api.fetchBoardJobs(board.slug, content = true)
                collected.addAll(resp.jobs.map { GreenhouseMapper.toDomain(it, board.slug, board.displayName, now) })
            }.onFailure { err ->
                errors.add("${board.displayName}: ${err.message}")
            }
        }
        return JobSourceFetchResult(
            source = sourceType,
            sourceLabel = "Greenhouse",
            jobs = collected,
            errorMessage = if (collected.isEmpty() && errors.isNotEmpty()) errors.joinToString("; ") else null
        )
    }

    companion object {
        const val BASE_URL = "https://boards-api.greenhouse.io/"
    }
}
