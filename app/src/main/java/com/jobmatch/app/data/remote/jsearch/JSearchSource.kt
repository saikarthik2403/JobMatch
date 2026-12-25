package com.jobmatch.app.data.remote.jsearch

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
import retrofit2.http.Header
import retrofit2.http.Query
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class JSearchResponse(
    val status: String = "",
    val data: List<JSearchJobDto> = emptyList()
)

@Serializable
data class JSearchJobDto(
    @SerialName("job_id") val jobId: String = "",
    @SerialName("job_title") val jobTitle: String = "",
    @SerialName("employer_name") val employerName: String? = null,
    @SerialName("job_publisher") val jobPublisher: String? = null,
    @SerialName("job_apply_link") val jobApplyLink: String? = null,
    @SerialName("job_google_link") val jobGoogleLink: String? = null,
    @SerialName("job_description") val jobDescription: String? = null,
    @SerialName("job_is_remote") val jobIsRemote: Boolean? = null,
    @SerialName("job_posted_at_timestamp") val jobPostedAtTimestamp: Long? = null,
    @SerialName("job_posted_at_datetime_utc") val jobPostedAtDatetimeUtc: String? = null,
    @SerialName("job_location") val jobLocation: String? = null,
    @SerialName("job_city") val jobCity: String? = null,
    @SerialName("job_state") val jobState: String? = null,
    @SerialName("job_country") val jobCountry: String? = null,
    @SerialName("job_salary_string") val jobSalaryString: String? = null
)

interface JSearchApi {
    @GET("search")
    suspend fun searchJobs(
        @Header("X-RapidAPI-Key") apiKey: String,
        @Header("X-RapidAPI-Host") host: String = RAPID_API_HOST,
        @Query("query") query: String,
        @Query("page") page: Int = 1,
        @Query("num_pages") numPages: Int = 1,
        @Query("date_posted") datePosted: String = "week"
    ): JSearchResponse

    companion object {
        const val RAPID_API_HOST = "jsearch.p.rapidapi.com"
    }
}

object JSearchMapper {
    fun toDomain(dto: JSearchJobDto, nowEpochMs: Long = System.currentTimeMillis()): JobPosting {
        val loc = dto.jobLocation?.takeIf { it.isNotBlank() }
            ?: listOfNotNull(dto.jobCity, dto.jobState, dto.jobCountry)
                .filter { it.isNotBlank() }
                .joinToString(", ")
                .ifBlank { if (dto.jobIsRemote == true) "Remote" else "Location not specified" }

        val postedMs = dto.jobPostedAtTimestamp?.let { it * 1000L }
            ?: HtmlUtils.parseIsoToEpochMs(dto.jobPostedAtDatetimeUtc, nowEpochMs)

        val applyUrl = dto.jobApplyLink?.takeIf { it.isNotBlank() } ?: dto.jobGoogleLink.orEmpty()
        val publisher = dto.jobPublisher?.takeIf { it.isNotBlank() } ?: "JSearch"

        return JobPosting(
            id = "jsearch_${dto.jobId.ifBlank { dto.jobTitle.hashCode().toString() }}",
            externalId = dto.jobId,
            source = JobSourceType.JSEARCH,
            sourceAttribution = "JSearch ($publisher)",
            sourceUrl = applyUrl,
            applyUrl = applyUrl,
            title = dto.jobTitle.trim().ifBlank { "Role" },
            company = dto.employerName?.trim().orEmpty().ifBlank { "Company" },
            location = loc,
            workMode = if (dto.jobIsRemote == true) WorkMode.REMOTE else WorkMode.UNSPECIFIED,
            description = dto.jobDescription.orEmpty().trim(),
            isSnippetOnly = false,
            postedAtEpochMs = postedMs,
            fetchedAtEpochMs = nowEpochMs,
            salaryText = dto.jobSalaryString?.trim().orEmpty()
        )
    }
}

@Singleton
class JSearchSource @Inject constructor(
    private val api: JSearchApi,
    private val preferencesRepository: PreferencesRepository
) : JobSource {

    override val sourceType: JobSourceType = JobSourceType.JSEARCH

    override suspend fun fetchJobs(query: JobQuery): JobSourceFetchResult = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val settings = preferencesRepository.settingsFlow.first()
        if (!settings.jsearchEnabled) {
            return@withContext JobSourceFetchResult(sourceType, "JSearch", emptyList(), skippedReason = "Off by default")
        }
        val key = preferencesRepository.getJSearchApiKey()
        if (key.isBlank()) {
            return@withContext JobSourceFetchResult(sourceType, "JSearch", emptyList(), skippedReason = "Missing JSearch API key")
        }
        if (!preferencesRepository.canConsumeDailyQuota(JobSourceType.JSEARCH, MAX_DAILY_CALLS)) {
            return@withContext JobSourceFetchResult(sourceType, "JSearch", emptyList(), skippedReason = "Daily 6-call cap reached")
        }

        try {
            val q = "${query.what} in ${query.where}".trim()
            val resp = api.searchJobs(apiKey = key, query = q)
            preferencesRepository.incrementDailyQuota(JobSourceType.JSEARCH, 1)
            val now = System.currentTimeMillis()
            val mapped = resp.data.take(60).map { JSearchMapper.toDomain(it, now) }
            val filtered = (resp.data.size - mapped.size).coerceAtLeast(0)
            JobSourceFetchResult(
                source = sourceType,
                sourceLabel = "JSearch",
                jobs = mapped,
                rawFetchedCount = resp.data.size,
                filteredOutCount = filtered
            )
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (err: Exception) {
            JobSourceFetchResult(
                source = sourceType,
                sourceLabel = "JSearch",
                jobs = emptyList(),
                errorMessage = err.message ?: "JSearch request failed"
            )
        }
    }

    suspend fun testKey(apiKey: String): Result<Int> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        try {
            val resp = api.searchJobs(apiKey = apiKey.trim(), query = "Software Engineer in India")
            Result.success(resp.data.size)
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (err: Exception) {
            Result.failure(err)
        }
    }

    companion object {
        const val BASE_URL = "https://jsearch.p.rapidapi.com/"
        const val MAX_DAILY_CALLS = 6
    }
}
