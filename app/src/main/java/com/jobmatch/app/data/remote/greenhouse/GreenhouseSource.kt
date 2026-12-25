package com.jobmatch.app.data.remote.greenhouse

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
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.ResponseBody
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming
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
    @Streaming
    @GET("v1/boards/{company}/jobs")
    suspend fun fetchBoardJobsRaw(
        @Path("company") company: String,
        @Query("content") content: Boolean = true
    ): ResponseBody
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
    private val preferencesRepository: PreferencesRepository,
    private val json: Json
) : JobSource {

    override val sourceType: JobSourceType = JobSourceType.GREENHOUSE

    override suspend fun fetchJobs(query: JobQuery): JobSourceFetchResult = withContext(Dispatchers.IO) {
        val settings = preferencesRepository.settingsFlow.first()
        if (!settings.greenhouseEnabled) {
            return@withContext JobSourceFetchResult(sourceType, "Greenhouse", emptyList(), skippedReason = "Disabled in Settings")
        }
        val boards = settings.companyBoards.filter { it.ats == JobSourceType.GREENHOUSE && it.enabled }
        if (boards.isEmpty()) {
            return@withContext JobSourceFetchResult(sourceType, "Greenhouse", emptyList(), skippedReason = "No enabled boards")
        }

        val now = System.currentTimeMillis()
        val perBoardResults = coroutineScope {
            boards.map { board ->
                async {
                    try {
                        withTimeout(PER_BOARD_TIMEOUT_MS) {
                            api.fetchBoardJobsRaw(board.slug, content = true).use { body ->
                                val boardJobs = mutableListOf<JobPosting>()
                                var readCount = 0
                                body.byteStream().use { stream ->
                                    readCount = JsonStreamingReader.streamArrayField(
                                        inputStream = stream,
                                        arrayKey = "jobs",
                                        maxItems = MAX_JOBS_PER_BOARD,
                                        json = json,
                                        deserializer = GreenhouseJobDto.serializer()
                                    ) { dto ->
                                        boardJobs.add(
                                            GreenhouseMapper.toDomain(dto, board.slug, board.displayName, now)
                                        )
                                    }
                                }
                                Triple(boardJobs, readCount, null as String?)
                            }
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (err: Exception) {
                        Triple(emptyList<JobPosting>(), 0, "${board.displayName}: ${err.message}")
                    }
                }
            }.awaitAll()
        }

        val allJobs = perBoardResults.flatMap { it.first }
        val rawFetched = perBoardResults.sumOf { it.second }
        val errors = perBoardResults.mapNotNull { it.third }
        val capped = allJobs.sortedByDescending { it.postedAtEpochMs }.take(MAX_JOBS_TOTAL)
        val filteredOut = (allJobs.size - capped.size).coerceAtLeast(0)

        JobSourceFetchResult(
            source = sourceType,
            sourceLabel = "Greenhouse",
            jobs = capped,
            errorMessage = if (capped.isEmpty() && errors.isNotEmpty()) errors.joinToString("; ") else null,
            rawFetchedCount = rawFetched,
            filteredOutCount = filteredOut
        )
    }

    companion object {
        const val BASE_URL = "https://boards-api.greenhouse.io/"
        const val MAX_JOBS_PER_BOARD = 25
        const val MAX_JOBS_TOTAL = 80
        private const val PER_BOARD_TIMEOUT_MS = 15_000L
    }
}
