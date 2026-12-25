package com.jobmatch.app.data.remote.arbeitnow

import com.jobmatch.app.core.datastore.PreferencesRepository
import com.jobmatch.app.core.util.HtmlUtils
import com.jobmatch.app.core.util.JsonStreamingReader
import com.jobmatch.app.data.remote.JobQuery
import com.jobmatch.app.data.remote.JobSource
import com.jobmatch.app.data.remote.JobSourceFetchResult
import com.jobmatch.app.domain.model.JobPosting
import com.jobmatch.app.domain.model.JobSourceType
import com.jobmatch.app.domain.model.WorkMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.ResponseBody
import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.Streaming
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
    @Streaming
    @GET("api/job-board-api")
    suspend fun fetchJobsRaw(@Query("page") page: Int = 1): ResponseBody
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
    private val preferencesRepository: PreferencesRepository,
    private val json: Json
) : JobSource {

    override val sourceType: JobSourceType = JobSourceType.ARBEITNOW

    override suspend fun fetchJobs(query: JobQuery): JobSourceFetchResult = withContext(Dispatchers.IO) {
        val settings = preferencesRepository.settingsFlow.first()
        if (!settings.arbeitnowEnabled) {
            return@withContext JobSourceFetchResult(sourceType, "Arbeitnow", emptyList(), skippedReason = "Disabled in Settings")
        }
        try {
            val now = System.currentTimeMillis()
            val mapped = mutableListOf<JobPosting>()
            var rawRead = 0
            // Page 1 (and page 2 only if page 1 had fewer than MAX_JOBS_PER_SOURCE)
            for (page in 1..2) {
                val remaining = MAX_JOBS_PER_SOURCE - mapped.size
                if (remaining <= 0) break
                var pageRead = 0
                api.fetchJobsRaw(page = page).use { body ->
                    body.byteStream().use { stream ->
                        pageRead = JsonStreamingReader.streamArrayField(
                            inputStream = stream,
                            arrayKey = "data",
                            maxItems = remaining,
                            json = json,
                            deserializer = ArbeitnowJobDto.serializer()
                        ) { dto ->
                            mapped.add(ArbeitnowMapper.toDomain(dto, now))
                        }
                    }
                }
                rawRead += pageRead
                if (pageRead < remaining) break
            }
            JobSourceFetchResult(
                source = sourceType,
                sourceLabel = "Arbeitnow",
                jobs = mapped,
                rawFetchedCount = rawRead,
                filteredOutCount = 0
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (err: Exception) {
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
        const val MAX_JOBS_PER_SOURCE = 60
    }
}
