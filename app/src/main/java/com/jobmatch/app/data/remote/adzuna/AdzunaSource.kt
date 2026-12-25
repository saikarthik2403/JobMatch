package com.jobmatch.app.data.remote.adzuna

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
import kotlinx.serialization.json.JsonPrimitive
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class AdzunaSearchResponse(
    val results: List<AdzunaJobDto> = emptyList(),
    val count: Int? = null
)

@Serializable
data class AdzunaJobDto(
    val id: JsonPrimitive? = null,
    val title: String = "",
    val description: String = "",
    val created: String? = null,
    @SerialName("redirect_url") val redirectUrl: String = "",
    @SerialName("salary_min") val salaryMin: Double? = null,
    @SerialName("salary_max") val salaryMax: Double? = null,
    @SerialName("contract_time") val contractTime: String? = null,
    @SerialName("contract_type") val contractType: String? = null,
    val location: AdzunaLocationDto? = null,
    val company: AdzunaCompanyDto? = null,
    val category: AdzunaCategoryDto? = null
)

@Serializable
data class AdzunaLocationDto(
    @SerialName("display_name") val displayName: String? = null,
    val area: List<String> = emptyList()
)

@Serializable
data class AdzunaCompanyDto(
    @SerialName("display_name") val displayName: String? = null
)

@Serializable
data class AdzunaCategoryDto(
    val label: String? = null,
    val tag: String? = null
)

interface AdzunaApi {
    @GET("v1/api/jobs/in/search/{page}")
    suspend fun searchIndiaJobs(
        @Path("page") page: Int,
        @Query("app_id") appId: String,
        @Query("app_key") appKey: String,
        @Query("what") what: String,
        @Query("where") where: String? = null,
        @Query("max_days_old") maxDaysOld: Int = 14,
        @Query("sort_by") sortBy: String = "date",
        @Query("results_per_page") resultsPerPage: Int = 25,
        @Query("content-type") contentType: String = "application/json"
    ): AdzunaSearchResponse
}

object AdzunaMapper {
    fun toDomain(dto: AdzunaJobDto, nowEpochMs: Long = System.currentTimeMillis()): JobPosting {
        val rawId = dto.id?.content?.takeIf { it.isNotBlank() }
            ?: "${dto.title}_${dto.company?.displayName}".hashCode().toString()
        val cleanTitle = HtmlUtils.htmlToPlainText(dto.title).ifBlank { "Untitled Role" }
        val cleanDesc = HtmlUtils.htmlToPlainText(dto.description)
        val companyName = dto.company?.displayName?.trim().orEmpty().ifBlank { "Company" }
        val locationName = dto.location?.displayName?.trim().orEmpty()
            .ifBlank { dto.location?.area?.lastOrNull().orEmpty() }
            .ifBlank { "India" }

        val combinedText = "$cleanTitle $cleanDesc $locationName".lowercase()
        val workMode = when {
            combinedText.contains("remote") -> WorkMode.REMOTE
            combinedText.contains("hybrid") -> WorkMode.HYBRID
            else -> WorkMode.UNSPECIFIED
        }

        val salaryText = when {
            dto.salaryMin != null && dto.salaryMax != null && dto.salaryMax > 0 ->
                "₹${dto.salaryMin.toLong()} – ₹${dto.salaryMax.toLong()}"
            dto.salaryMin != null && dto.salaryMin > 0 -> "₹${dto.salaryMin.toLong()}+"
            else -> ""
        }

        val isSnippet = cleanDesc.length < 400 || cleanDesc.endsWith("...")

        return JobPosting(
            id = "adzuna_$rawId",
            externalId = rawId,
            source = JobSourceType.ADZUNA,
            sourceAttribution = "Jobs by Adzuna",
            sourceUrl = dto.redirectUrl,
            applyUrl = dto.redirectUrl,
            title = cleanTitle,
            company = companyName,
            location = locationName,
            workMode = workMode,
            description = cleanDesc,
            isSnippetOnly = isSnippet,
            postedAtEpochMs = HtmlUtils.parseIsoToEpochMs(dto.created, nowEpochMs),
            fetchedAtEpochMs = nowEpochMs,
            salaryText = salaryText,
            isLowConfidence = isSnippet
        )
    }
}

@Singleton
class AdzunaSource @Inject constructor(
    private val api: AdzunaApi,
    private val preferencesRepository: PreferencesRepository
) : JobSource {

    override val sourceType: JobSourceType = JobSourceType.ADZUNA

    override suspend fun fetchJobs(query: JobQuery): JobSourceFetchResult = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val settings = preferencesRepository.settingsFlow.first()
        if (!settings.adzunaEnabled) {
            return@withContext JobSourceFetchResult(sourceType, "Adzuna", emptyList(), skippedReason = "Disabled in Settings")
        }
        val (appId, appKey) = preferencesRepository.getAdzunaCredentials()
        if (appId.isBlank() || appKey.isBlank()) {
            return@withContext JobSourceFetchResult(sourceType, "Adzuna", emptyList(), skippedReason = "Missing Adzuna API credentials")
        }
        if (!preferencesRepository.canConsumeDailyQuota(JobSourceType.ADZUNA, MAX_DAILY_CALLS)) {
            return@withContext JobSourceFetchResult(sourceType, "Adzuna", emptyList(), skippedReason = "Daily 100-call cap reached")
        }

        try {
            val whereParam = query.where.takeIf { it.isNotBlank() && !it.equals("Remote", ignoreCase = true) }
            val resp = api.searchIndiaJobs(
                page = 1,
                appId = appId,
                appKey = appKey,
                what = query.what,
                where = whereParam,
                maxDaysOld = query.maxDaysOld
            )
            preferencesRepository.incrementDailyQuota(JobSourceType.ADZUNA, 1)
            val now = System.currentTimeMillis()
            val mapped = resp.results.take(60).map { AdzunaMapper.toDomain(it, now) }
            val filtered = (resp.results.size - mapped.size).coerceAtLeast(0)
            JobSourceFetchResult(
                source = sourceType,
                sourceLabel = "Adzuna",
                jobs = mapped,
                rawFetchedCount = resp.results.size,
                filteredOutCount = filtered
            )
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (err: Exception) {
            JobSourceFetchResult(
                source = sourceType,
                sourceLabel = "Adzuna",
                jobs = emptyList(),
                errorMessage = err.message ?: "Adzuna request failed"
            )
        }
    }

    suspend fun testCredentials(appId: String, appKey: String): Result<Int> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        try {
            val resp = api.searchIndiaJobs(
                page = 1,
                appId = appId.trim(),
                appKey = appKey.trim(),
                what = "software",
                where = "India",
                maxDaysOld = 14,
                resultsPerPage = 5
            )
            Result.success(resp.results.size)
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (err: Exception) {
            Result.failure(err)
        }
    }

    companion object {
        const val BASE_URL = "https://api.adzuna.com/"
        const val MAX_DAILY_CALLS = 100
    }
}
