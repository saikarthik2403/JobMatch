package com.jobmatch.app.data.remote.ashby

import com.jobmatch.app.core.datastore.PreferencesRepository
import com.jobmatch.app.core.util.HtmlUtils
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
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class AshbyBoardResponse(
    val apiVersion: String? = null,
    val jobs: List<AshbyJobDto> = emptyList()
)

@Serializable
data class AshbyJobDto(
    val id: String? = null,
    val title: String = "",
    val department: String? = null,
    val team: String? = null,
    val location: String? = null,
    val isListed: Boolean? = true,
    val isRemote: Boolean? = null,
    val workplaceType: String? = null,
    val descriptionHtml: String? = null,
    val descriptionPlain: String? = null,
    val publishedAt: String? = null,
    val employmentType: String? = null,
    val jobUrl: String = "",
    val applyUrl: String = "",
    val compensation: AshbyCompensationDto? = null
)

@Serializable
data class AshbyCompensationDto(
    val compensationTierSummary: String? = null,
    val scrapeableCompensationSalarySummary: String? = null
)

interface AshbyApi {
    @GET("posting-api/job-board/{company}")
    suspend fun fetchBoard(
        @Path("company") company: String,
        @Query("includeCompensation") includeCompensation: Boolean = true
    ): AshbyBoardResponse
}

object AshbyMapper {
    fun toDomain(
        dto: AshbyJobDto,
        boardSlug: String,
        boardDisplayName: String,
        nowEpochMs: Long = System.currentTimeMillis()
    ): JobPosting {
        val rawId = dto.id?.takeIf { it.isNotBlank() } ?: dto.jobUrl.hashCode().toString()
        val desc = dto.descriptionPlain?.takeIf { it.isNotBlank() }
            ?: HtmlUtils.htmlToPlainText(dto.descriptionHtml.orEmpty())
        val loc = dto.location?.trim().orEmpty().ifBlank { "Location not specified" }

        val workMode = when (dto.workplaceType?.lowercase()) {
            "remote" -> WorkMode.REMOTE
            "hybrid" -> WorkMode.HYBRID
            "onsite", "on-site" -> WorkMode.ONSITE
            else -> if (dto.isRemote == true) WorkMode.REMOTE else WorkMode.UNSPECIFIED
        }

        val salary = dto.compensation?.scrapeableCompensationSalarySummary
            ?: dto.compensation?.compensationTierSummary
            ?: ""

        return JobPosting(
            id = "ashby_${boardSlug}_$rawId",
            externalId = rawId,
            source = JobSourceType.ASHBY,
            sourceAttribution = "Ashby ($boardDisplayName)",
            sourceUrl = dto.jobUrl,
            applyUrl = dto.applyUrl.ifBlank { dto.jobUrl },
            title = dto.title.trim().ifBlank { "Role" },
            company = boardDisplayName,
            location = loc,
            workMode = workMode,
            description = desc,
            isSnippetOnly = false,
            postedAtEpochMs = HtmlUtils.parseIsoToEpochMs(dto.publishedAt, nowEpochMs),
            fetchedAtEpochMs = nowEpochMs,
            salaryText = salary.trim()
        )
    }
}

@Singleton
class AshbySource @Inject constructor(
    private val api: AshbyApi,
    private val preferencesRepository: PreferencesRepository
) : JobSource {

    override val sourceType: JobSourceType = JobSourceType.ASHBY

    override suspend fun fetchJobs(query: JobQuery): JobSourceFetchResult = withContext(Dispatchers.IO) {
        val settings = preferencesRepository.settingsFlow.first()
        if (!settings.ashbyEnabled) {
            return@withContext JobSourceFetchResult(sourceType, "Ashby", emptyList(), skippedReason = "Disabled in Settings")
        }
        val boards = settings.companyBoards.filter { it.ats == JobSourceType.ASHBY && it.enabled }
        if (boards.isEmpty()) {
            return@withContext JobSourceFetchResult(sourceType, "Ashby", emptyList(), skippedReason = "No enabled boards")
        }

        val now = System.currentTimeMillis()
        val results = coroutineScope {
            boards.map { board ->
                async {
                    try {
                        withTimeout(PER_BOARD_TIMEOUT_MS) {
                            val resp = api.fetchBoard(board.slug, includeCompensation = true)
                            val listed = resp.jobs.filter { it.isListed != false }.take(MAX_JOBS_PER_BOARD)
                            val mapped = listed.map { AshbyMapper.toDomain(it, board.slug, board.displayName, now) }
                            Triple(mapped, resp.jobs.size, null as String?)
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (err: Exception) {
                        Triple(emptyList(), 0, "${board.displayName}: ${err.message}")
                    }
                }
            }.awaitAll()
        }

        val collected = results.flatMap { it.first }
        val rawFetched = results.sumOf { it.second }
        val errors = results.mapNotNull { it.third }
        val capped = collected.sortedByDescending { it.postedAtEpochMs }.take(MAX_JOBS_TOTAL)
        val filteredOut = (rawFetched - capped.size).coerceAtLeast(0)

        JobSourceFetchResult(
            source = sourceType,
            sourceLabel = "Ashby",
            jobs = capped,
            errorMessage = if (capped.isEmpty() && errors.isNotEmpty()) errors.joinToString("; ") else null,
            rawFetchedCount = rawFetched,
            filteredOutCount = filteredOut
        )
    }

    companion object {
        const val BASE_URL = "https://api.ashbyhq.com/"
        const val MAX_JOBS_PER_BOARD = 25
        const val MAX_JOBS_TOTAL = 80
        private const val PER_BOARD_TIMEOUT_MS = 15_000L
    }
}
