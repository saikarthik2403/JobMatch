package com.jobmatch.app.data.remote.arbeitnow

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
data class ArbeitnowResponse(
    val data: List<ArbeitnowJobDto> = emptyList()
)

@Serializable
data class ArbeitnowJobDto(
    val slug: String = "",
    @SerialName("company_name") val companyName: String = "",
    val title: String = "",
    val description: String = "",
    val remote: Boolean = false,
    val url: String = "",
    val tags: List<String> = emptyList(),
    @SerialName("job_types") val jobTypes: List<String> = emptyList(),
    val location: String = "",
    @SerialName("created_at") val createdAt: Long = 0L
)

interface ArbeitnowApi {
    @GET("api/job-board-api")
    suspend fun fetchJobs(@Query("page") page: Int = 1): ArbeitnowResponse
}

object ArbeitnowMapper {
    fun toDomain(dto: ArbeitnowJobDto, nowEpochMs: Long = System.currentTimeMillis()): JobPosting {
        val cleanDesc = HtmlUtils.htmlToPlainText(dto.description)
        val postedMs = if (dto.createdAt > 0L) dto.createdAt * 1000L else nowEpochMs
        val loc = dto.location.trim().ifBlank { if (dto.remote) "Remote" else "Location not specified" }
        return JobPosting(
            id = "arbeitnow_${dto.slug.ifBlank { dto.title.hashCode().toString() }}",
            externalId = dto.slug,
            source = JobSourceType.ARBEITNOW,
            sourceAttribution = "Arbeitnow (arbeitnow.com)",
            sourceUrl = dto.url,
            applyUrl = dto.url,
            title = dto.title.trim().ifBlank { "Role" },
            company = dto.companyName.trim().ifBlank { "Company" },
            location = loc,
            workMode = if (dto.remote) WorkMode.REMOTE else WorkMode.UNSPECIFIED,
            description = cleanDesc,
            isSnippetOnly = false,
            postedAtEpochMs = postedMs,
            fetchedAtEpochMs = nowEpochMs,
            requiredSkills = dto.tags.map { it.trim() }.filter { it.isNotBlank() }.take(10)
        )
    }
}

@Singleton
class ArbeitnowSource @Inject constructor(
    private val api: ArbeitnowApi,
    private val preferencesRepository: PreferencesRepository
) : JobSource {

    override val sourceType: JobSourceType = JobSourceType.ARBEITNOW

    override suspend fun fetchJobs(query: JobQuery): JobSourceFetchResult {
        val settings = preferencesRepository.settingsFlow.first()
        if (!settings.arbeitnowEnabled) {
            return JobSourceFetchResult(sourceType, "Arbeitnow", emptyList(), skippedReason = "Disabled in Settings")
        }
        return runCatching {
            val resp = api.fetchJobs(page = 1)
            val now = System.currentTimeMillis()
            val mapped = resp.data.take(100).map { ArbeitnowMapper.toDomain(it, now) }
            JobSourceFetchResult(sourceType, "Arbeitnow", mapped)
        }.getOrElse { err ->
            JobSourceFetchResult(
                source = sourceType,
                sourceLabel = "Arbeitnow",
                jobs = emptyList(),
                errorMessage = err.message ?: "Arbeitnow request failed"
            )
        }
    }

    companion object {
        const val BASE_URL = "https://www.arbeitnow.com/"
    }
}
