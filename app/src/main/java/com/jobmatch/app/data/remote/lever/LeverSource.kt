package com.jobmatch.app.data.remote.lever

import com.jobmatch.app.core.datastore.PreferencesRepository
import com.jobmatch.app.core.util.HtmlUtils
import com.jobmatch.app.data.remote.JobQuery
import com.jobmatch.app.data.remote.JobSource
import com.jobmatch.app.data.remote.JobSourceFetchResult
import com.jobmatch.app.domain.model.JobPosting
import com.jobmatch.app.domain.model.JobSourceType
import com.jobmatch.app.domain.model.WorkMode
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class LeverPostingDto(
    val id: String = "",
    val text: String = "",
    val categories: LeverCategoriesDto? = null,
    val country: String? = null,
    val createdAt: Long? = null,
    val descriptionPlain: String? = null,
    val description: String? = null,
    val lists: List<LeverListItemDto> = emptyList(),
    val additionalPlain: String? = null,
    val hostedUrl: String = "",
    val applyUrl: String = "",
    val workplaceType: String? = null,
    val salaryDescriptionPlain: String? = null
)

@Serializable
data class LeverCategoriesDto(
    val location: String? = null,
    val commitment: String? = null,
    val team: String? = null,
    val department: String? = null,
    val allLocations: List<String> = emptyList()
)

@Serializable
data class LeverListItemDto(
    val text: String = "",
    val content: String = ""
)

interface LeverApi {
    @GET("v0/postings/{company}")
    suspend fun fetchPostings(
        @Path("company") company: String,
        @Query("mode") mode: String = "json"
    ): List<LeverPostingDto>
}

object LeverMapper {
    fun toDomain(
        dto: LeverPostingDto,
        boardSlug: String,
        boardDisplayName: String,
        nowEpochMs: Long = System.currentTimeMillis()
    ): JobPosting {
        val listText = dto.lists.joinToString("\n\n") { item ->
            "${item.text}\n${HtmlUtils.htmlToPlainText(item.content)}"
        }
        val baseDesc = dto.descriptionPlain?.takeIf { it.isNotBlank() }
            ?: HtmlUtils.htmlToPlainText(dto.description.orEmpty())
        val fullDesc = listOf(baseDesc, listText, dto.additionalPlain.orEmpty())
            .filter { it.isNotBlank() }
            .joinToString("\n\n")
            .trim()

        val loc = dto.categories?.location?.trim().orEmpty()
            .ifBlank { dto.categories?.allLocations?.firstOrNull().orEmpty() }
            .ifBlank { dto.country.orEmpty() }
            .ifBlank { "Location not specified" }

        val workMode = when (dto.workplaceType?.lowercase()) {
            "remote" -> WorkMode.REMOTE
            "hybrid" -> WorkMode.HYBRID
            "on-site", "onsite" -> WorkMode.ONSITE
            else -> if (loc.contains("remote", ignoreCase = true)) WorkMode.REMOTE else WorkMode.UNSPECIFIED
        }

        return JobPosting(
            id = "lever_${boardSlug}_${dto.id}",
            externalId = dto.id,
            source = JobSourceType.LEVER,
            sourceAttribution = "Lever ($boardDisplayName)",
            sourceUrl = dto.hostedUrl,
            applyUrl = dto.applyUrl.ifBlank { dto.hostedUrl },
            title = dto.text.trim().ifBlank { "Role" },
            company = boardDisplayName,
            location = loc,
            workMode = workMode,
            description = fullDesc,
            isSnippetOnly = false,
            postedAtEpochMs = dto.createdAt ?: nowEpochMs,
            fetchedAtEpochMs = nowEpochMs,
            salaryText = dto.salaryDescriptionPlain?.trim().orEmpty()
        )
    }
}

@Singleton
class LeverSource @Inject constructor(
    private val api: LeverApi,
    private val preferencesRepository: PreferencesRepository
) : JobSource {

    override val sourceType: JobSourceType = JobSourceType.LEVER

    override suspend fun fetchJobs(query: JobQuery): JobSourceFetchResult {
        val settings = preferencesRepository.settingsFlow.first()
        if (!settings.leverEnabled) {
            return JobSourceFetchResult(sourceType, "Lever", emptyList(), skippedReason = "Disabled in Settings")
        }
        val boards = settings.companyBoards.filter { it.ats == JobSourceType.LEVER && it.enabled }
        if (boards.isEmpty()) {
            return JobSourceFetchResult(sourceType, "Lever", emptyList(), skippedReason = "No enabled boards")
        }

        val collected = mutableListOf<JobPosting>()
        val errors = mutableListOf<String>()
        val now = System.currentTimeMillis()
        for (board in boards) {
            runCatching {
                val postings = api.fetchPostings(board.slug, mode = "json")
                collected.addAll(postings.map { LeverMapper.toDomain(it, board.slug, board.displayName, now) })
            }.onFailure { err ->
                errors.add("${board.displayName}: ${err.message}")
            }
        }
        return JobSourceFetchResult(
            source = sourceType,
            sourceLabel = "Lever",
            jobs = collected,
            errorMessage = if (collected.isEmpty() && errors.isNotEmpty()) errors.joinToString("; ") else null
        )
    }

    companion object {
        const val BASE_URL = "https://api.lever.co/"
    }
}
