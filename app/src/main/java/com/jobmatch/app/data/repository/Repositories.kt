package com.jobmatch.app.data.repository

import com.jobmatch.app.core.datastore.PreferencesRepository
import com.jobmatch.app.data.demo.DemoDataProvider
import com.jobmatch.app.data.local.EntityMappers.toDomain
import com.jobmatch.app.data.local.EntityMappers.toEntity
import com.jobmatch.app.data.local.dao.ActionTaskDao
import com.jobmatch.app.data.local.dao.AiScoreCacheDao
import com.jobmatch.app.data.local.dao.AnswerBankDao
import com.jobmatch.app.data.local.dao.JobDao
import com.jobmatch.app.data.local.dao.ProfileDao
import com.jobmatch.app.data.local.dao.RunLogDao
import com.jobmatch.app.data.local.dao.TailoredApplicationDao
import com.jobmatch.app.data.local.dao.TrackerDao
import com.jobmatch.app.data.local.entity.RunLogEntity
import com.jobmatch.app.data.local.entity.TrackerEntity
import com.jobmatch.app.data.remote.JobQuery
import com.jobmatch.app.data.remote.JobSource
import com.jobmatch.app.data.remote.JobSourceFetchResult
import com.jobmatch.app.data.remote.gemini.AiBatchOutcome
import com.jobmatch.app.data.remote.gemini.GeminiService
import com.jobmatch.app.domain.application.ApplicationHelper
import com.jobmatch.app.domain.application.RecruiterReplyAnalysis
import com.jobmatch.app.domain.dedup.JobDeduplicator
import com.jobmatch.app.domain.model.ActionTask
import com.jobmatch.app.domain.model.AnswerBankEntry
import com.jobmatch.app.domain.model.JobPosting
import com.jobmatch.app.domain.model.RunLogEntry
import com.jobmatch.app.domain.model.TailoredApplication
import com.jobmatch.app.domain.model.TrackerStatus
import com.jobmatch.app.domain.model.UserProfile
import com.jobmatch.app.domain.scoring.LocalJobExtractor
import com.jobmatch.app.domain.scoring.MatchScorer
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProfileRepository @Inject constructor(
    private val profileDao: ProfileDao,
    private val json: Json
) {
    fun observeProfile(): Flow<UserProfile?> =
        profileDao.observeProfile().map { it?.toDomain(json) }

    suspend fun getProfile(): UserProfile? =
        profileDao.getProfile()?.toDomain(json)

    suspend fun saveProfile(profile: UserProfile) {
        profileDao.upsert(profile.copy(updatedAtEpochMs = System.currentTimeMillis()).toEntity(json))
    }

    suspend fun clear() {
        profileDao.deleteAll()
    }
}

data class SyncSummary(
    val fetchedCount: Int,
    val newSavedCount: Int,
    val topScore: Int,
    val aboveMinCount: Int,
    val aiUpgradedCount: Int = 0,
    val sourceErrors: List<String> = emptyList()
)

@Singleton
class JobRepository @Inject constructor(
    private val jobDao: JobDao,
    private val trackerDao: TrackerDao,
    private val runLogDao: RunLogDao,
    private val aiScoreCacheDao: AiScoreCacheDao,
    private val tailoredApplicationDao: TailoredApplicationDao,
    private val actionTaskDao: ActionTaskDao,
    private val answerBankDao: AnswerBankDao,
    private val profileRepository: ProfileRepository,
    private val preferencesRepository: PreferencesRepository,
    private val jobSources: Set<@JvmSuppressWildcards JobSource>,
    private val geminiService: GeminiService,
    private val applicationHelper: ApplicationHelper,
    private val json: Json
) {
    fun observeAllJobs(): Flow<List<JobPosting>> = combine(
        jobDao.observeAllJobs(),
        trackerDao.observeAll()
    ) { jobs, trackers ->
        val trackerMap = trackers.associateBy { it.jobId }
        jobs.map { it.toDomain(json, trackerMap[it.id]) }
    }

    fun observeTodayJobs(): Flow<List<JobPosting>> = combine(
        jobDao.observeTodayJobs(),
        trackerDao.observeAll()
    ) { jobs, trackers ->
        val trackerMap = trackers.associateBy { it.jobId }
        jobs.map { it.toDomain(json, trackerMap[it.id]) }
    }

    fun observeJobById(jobId: String): Flow<JobPosting?> = combine(
        jobDao.observeJobById(jobId),
        trackerDao.observeForJob(jobId)
    ) { job, tracker ->
        job?.toDomain(json, tracker)
    }

    fun observeRunLogs(): Flow<List<RunLogEntry>> =
        runLogDao.observeRecent().map { list -> list.map { it.toDomain() } }

    fun observeAnswerBank(): Flow<List<AnswerBankEntry>> =
        answerBankDao.observeAll().map { list -> list.map { it.toDomain() } }

    fun observeActionTasks(): Flow<List<ActionTask>> =
        actionTaskDao.observeAll().map { list -> list.map { it.toDomain() } }

    fun observeAllTailoredApplications(): Flow<List<TailoredApplication>> =
        tailoredApplicationDao.observeAll().map { list -> list.map { it.toDomain(json) } }

    fun observeTailoredApplication(jobId: String): Flow<TailoredApplication?> =
        tailoredApplicationDao.observeForJob(jobId).map { it?.toDomain(json) }

    suspend fun prepareTailoredApplication(jobId: String): TailoredApplication? {
        val job = jobDao.getJobById(jobId)?.toDomain(json) ?: return null
        val profile = profileRepository.getProfile() ?: return null
        val settings = preferencesRepository.settingsFlow.first()
        val geminiKey = preferencesRepository.getGeminiApiKey()
        val tailored = applicationHelper.buildTailoredApplication(
            job = job,
            profile = profile,
            geminiKey = geminiKey,
            model = settings.selectedGeminiModel
        )
        tailoredApplicationDao.upsert(tailored.toEntity(json))
        return tailored
    }

    suspend fun approveTailoredApplication(jobId: String) {
        val existing = tailoredApplicationDao.getForJob(jobId)?.toDomain(json) ?: return
        tailoredApplicationDao.upsert(existing.copy(isApproved = true).toEntity(json))
    }

    suspend fun analyzeRecruiterReply(
        recruiterMessage: String,
        jobTitle: String,
        company: String
    ): RecruiterReplyAnalysis {
        val profile = profileRepository.getProfile()
        val settings = preferencesRepository.settingsFlow.first()
        val geminiKey = preferencesRepository.getGeminiApiKey()
        return applicationHelper.analyzeRecruiterReply(
            recruiterMessage = recruiterMessage,
            jobTitle = jobTitle,
            company = company,
            profile = profile,
            geminiKey = geminiKey,
            model = settings.selectedGeminiModel
        )
    }

    suspend fun prepareDailyReviewQueue(maxPerDay: Int = 3) {
        val profile = profileRepository.getProfile() ?: return
        val startOfToday = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val existingTailored = tailoredApplicationDao.observeAll().first()
        val createdToday = existingTailored.count { it.createdAtEpochMs >= startOfToday }
        val remaining = (maxPerDay - createdToday).coerceAtLeast(0)
        if (remaining == 0) return

        val existingIds = existingTailored.map { it.jobId }.toSet()
        val candidates = jobDao.getAllJobsOnce()
            .map { it.toDomain(json) }
            .filter { it.matchScore >= 80 && !existingIds.contains(it.id) }
            .sortedByDescending { it.matchScore }
            .take(remaining)

        val settings = preferencesRepository.settingsFlow.first()
        val geminiKey = preferencesRepository.getGeminiApiKey()
        for (job in candidates) {
            val tailored = applicationHelper.buildTailoredApplication(
                job = job,
                profile = profile,
                geminiKey = geminiKey,
                model = settings.selectedGeminiModel
            )
            tailoredApplicationDao.upsert(tailored.toEntity(json))
        }

        val allJobs = jobDao.getAllJobsOnce().map { it.toDomain(json) }
        val suggested = applicationHelper.generateSuggestedTasks(allJobs)
        if (suggested.isNotEmpty()) {
            actionTaskDao.upsertAll(suggested.map { it.toEntity() })
        }
    }

    suspend fun enableDemoModeAndSeed() {
        val now = System.currentTimeMillis()
        preferencesRepository.setDemoMode(true)
        preferencesRepository.setOnboardingCompleted(true)
        profileRepository.saveProfile(DemoDataProvider.sampleProfile(now))
        val jobs = DemoDataProvider.sampleJobs(now).map { job ->
            job.toEntity(json, JobDeduplicator.buildDedupKey(job))
        }
        jobDao.upsertAll(jobs)
        DemoDataProvider.sampleTrackerEntries(now).forEach { trackerDao.upsert(it) }
        if (answerBankDao.getAllOnce().isEmpty()) {
            answerBankDao.upsertAll(DemoDataProvider.sampleAnswerBank(now).map { it.toEntity() })
        }
        actionTaskDao.upsertAll(DemoDataProvider.sampleActionTasks(now).map { it.toEntity() })
        runLogDao.insertAll(DemoDataProvider.sampleRunLogs(now))
        prepareDailyReviewQueue(maxPerDay = 3)
    }

    suspend fun refreshLiveOrDemo(): SyncSummary {
        val settings = preferencesRepository.settingsFlow.first()
        if (settings.demoModeEnabled) {
            val now = System.currentTimeMillis()
            runLogDao.insertAll(
                listOf(
                    RunLogEntity(
                        timestampEpochMs = now,
                        sourceName = "Demo Mode",
                        fetchedCount = 6,
                        newSavedCount = 0,
                        status = "Success (Demo)",
                        errorMessage = null
                    )
                )
            )
            return SyncSummary(6, 0, 92, 4, 0, emptyList())
        }

        val now = System.currentTimeMillis()
        val startOfToday = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        jobDao.markOlderJobsNotToday(startOfToday)

        val profile = profileRepository.getProfile()
        val query = JobQuery.fromProfile(profile)

        val results: List<JobSourceFetchResult> = coroutineScope {
            jobSources.map { source ->
                async {
                    runCatching { source.fetchJobs(query) }
                        .getOrElse { err ->
                            JobSourceFetchResult(
                                source = source.sourceType,
                                sourceLabel = source.sourceType.displayName,
                                jobs = emptyList(),
                                errorMessage = err.message ?: "Unexpected source failure"
                            )
                        }
                }
            }.awaitAll()
        }

        val existingEntities = jobDao.getAllJobsOnce()
        val existingByDedup = existingEntities.associateBy { it.dedupKey }
        val allFetched = results.flatMap { it.jobs }
        val deduplicated = JobDeduplicator.deduplicate(allFetched)

        val mergedList = mutableListOf<JobPosting>()
        for (job in deduplicated) {
            val dedupKey = JobDeduplicator.buildDedupKey(job)
            val existing = existingByDedup[dedupKey]
            val merged = if (existing != null) {
                val existingDomain = existing.toDomain(json)
                val keepExistingDesc = existingDomain.description.length > job.description.length
                val chosen = if (keepExistingDesc) existingDomain else job.copy(id = existingDomain.id)
                chosen.copy(isNewToday = existingDomain.isNewToday)
            } else {
                job.copy(isNewToday = true)
            }
            mergedList.add(scoreBaseline(merged, profile))
        }

        if (mergedList.isNotEmpty()) {
            jobDao.upsertAll(mergedList.map { it.toEntity(json, JobDeduplicator.buildDedupKey(it)) })
        }

        // Upgrade top 30 new or still-Basic jobs via Gemini when key is configured
        var aiUpgradedCount = 0
        var aiLog: RunLogEntity? = null
        val geminiKey = preferencesRepository.getGeminiApiKey()
        if (profile != null && geminiKey.isNotBlank()) {
            val candidatesForAi = jobDao.getAllJobsOnce()
                .map { it.toDomain(json) }
                .filter { it.isBasicScore }
                .sortedByDescending { LocalJobExtractor.preFilterOverlapScore(it, profile) }
                .take(GeminiService.MAX_AI_JOBS_PER_RUN)

            if (candidatesForAi.isNotEmpty()) {
                when (val outcome = geminiService.extractJobsInBatches(
                    apiKey = geminiKey,
                    model = settings.selectedGeminiModel,
                    profile = profile,
                    jobs = candidatesForAi
                )) {
                    is AiBatchOutcome.Success -> {
                        val upgraded = candidatesForAi.mapNotNull { job ->
                            val pair = outcome.extractedByJobId[job.id] ?: return@mapNotNull null
                            val (facts, dto) = pair
                            MatchScorer.score(
                                job = job,
                                facts = facts,
                                profile = profile,
                                isBasicScore = false,
                                aiExplanation = dto.explanation,
                                aiTips = dto.improvementTips
                            ).toEntity(json, JobDeduplicator.buildDedupKey(job))
                        }
                        if (upgraded.isNotEmpty()) {
                            jobDao.upsertAll(upgraded)
                            aiUpgradedCount = upgraded.size
                        }
                        aiLog = RunLogEntity(
                            timestampEpochMs = now,
                            sourceName = "Gemini (${settings.selectedGeminiModel})",
                            fetchedCount = candidatesForAi.size,
                            newSavedCount = aiUpgradedCount,
                            status = "Success",
                            errorMessage = null
                        )
                    }
                    is AiBatchOutcome.QuotaExceeded -> {
                        aiLog = RunLogEntity(
                            timestampEpochMs = now,
                            sourceName = "Gemini (${settings.selectedGeminiModel})",
                            fetchedCount = candidatesForAi.size,
                            newSavedCount = 0,
                            status = "Fallback (Basic score kept)",
                            errorMessage = outcome.message
                        )
                    }
                    is AiBatchOutcome.Failed -> {
                        aiLog = RunLogEntity(
                            timestampEpochMs = now,
                            sourceName = "Gemini (${settings.selectedGeminiModel})",
                            fetchedCount = candidatesForAi.size,
                            newSavedCount = 0,
                            status = "Error (Basic score kept)",
                            errorMessage = outcome.message
                        )
                    }
                }
            }
        }

        val newCount = deduplicated.count { !existingByDedup.containsKey(JobDeduplicator.buildDedupKey(it)) }
        val logs = results.map { res ->
            val status = when {
                res.errorMessage != null -> "Error"
                res.skippedReason != null -> "Skipped (${res.skippedReason})"
                else -> "Success"
            }
            RunLogEntity(
                timestampEpochMs = now,
                sourceName = res.sourceLabel,
                fetchedCount = res.jobs.size,
                newSavedCount = res.jobs.count { !existingByDedup.containsKey(JobDeduplicator.buildDedupKey(it)) },
                status = status,
                errorMessage = res.errorMessage
            )
        } + listOfNotNull(aiLog)
        runLogDao.insertAll(logs)

        // Prune unsaved jobs older than 30 days
        jobDao.deleteUnsavedOlderThan(now - 30L * 86_400_000L)
        prepareDailyReviewQueue(maxPerDay = 3)

        val currentToday = jobDao.getAllJobsOnce().map { it.toDomain(json) }.filter { it.isNewToday }
        val minScore = profile?.minMatchScore ?: 60
        val topScore = currentToday.maxOfOrNull { it.matchScore } ?: 0
        val aboveMin = currentToday.count { it.matchScore >= minScore }
        val errors = results.mapNotNull { it.errorMessage }
        return SyncSummary(
            fetchedCount = allFetched.size,
            newSavedCount = newCount,
            topScore = topScore,
            aboveMinCount = aboveMin,
            aiUpgradedCount = aiUpgradedCount,
            sourceErrors = errors
        )
    }

    private fun scoreBaseline(job: JobPosting, profile: UserProfile?): JobPosting {
        if (profile == null) return job
        val facts = LocalJobExtractor.extract(job)
        return MatchScorer.score(
            job = job,
            facts = facts,
            profile = profile,
            isBasicScore = true
        )
    }

    suspend fun updateTrackerStatus(jobId: String, status: TrackerStatus?, notes: String? = null) {
        val existing = trackerDao.getForJob(jobId)
        if (status == null) {
            trackerDao.delete(jobId)
            return
        }
        val now = System.currentTimeMillis()
        trackerDao.upsert(
            TrackerEntity(
                jobId = jobId,
                status = status.name,
                notes = notes ?: existing?.notes.orEmpty(),
                updatedAtEpochMs = now,
                appliedAtEpochMs = if (status == TrackerStatus.APPLIED) (existing?.appliedAtEpochMs ?: now) else existing?.appliedAtEpochMs
            )
        )
    }

    suspend fun saveAnswerBankEntry(entry: AnswerBankEntry) {
        answerBankDao.upsert(entry.copy(updatedAtEpochMs = System.currentTimeMillis()).toEntity())
    }

    suspend fun toggleTaskCompleted(taskId: String, completed: Boolean) {
        actionTaskDao.setCompleted(taskId, completed)
    }

    suspend fun rescoreJobsForProfile(profile: UserProfile): Int {
        val existing = jobDao.getAllJobsOnce()
        if (existing.isEmpty()) return 0
        val updated = existing.map { entity ->
            val job = entity.toDomain(json)
            val facts = if (!job.isBasicScore && (job.requiredSkills.isNotEmpty() || job.preferredSkills.isNotEmpty())) {
                com.jobmatch.app.domain.scoring.ExtractedJobFacts(
                    requiredSkills = job.requiredSkills,
                    preferredSkills = job.preferredSkills,
                    normalizedTitle = job.title,
                    locationText = job.location,
                    workMode = job.workMode,
                    experienceYearsRequired = job.experienceYearsRequired
                )
            } else {
                LocalJobExtractor.extract(job)
            }
            val rescored = MatchScorer.score(
                job = job,
                facts = facts,
                profile = profile,
                isBasicScore = job.isBasicScore,
                aiExplanation = job.explanation.takeIf { !job.isBasicScore },
                aiTips = job.improvementTips.takeIf { !job.isBasicScore }.orEmpty()
            )
            rescored.toEntity(json, entity.dedupKey)
        }
        jobDao.upsertAll(updated)
        return updated.size
    }

    suspend fun exportAllDataJson(): String {
        val profile = profileRepository.getProfile()
        val jobs = jobDao.getAllJobsOnce().map { it.toDomain(json) }
        val trackers = trackerDao.getForJob("") // unused; use observeAll or build summary
        val answers = answerBankDao.getAllOnce().map { it.toDomain() }
        val payload = mapOf(
            "exportedAtEpochMs" to System.currentTimeMillis().toString(),
            "profileName" to (profile?.fullName ?: ""),
            "skills" to (profile?.skills?.joinToString(", ") ?: ""),
            "jobsCount" to jobs.size.toString(),
            "trackedJobsCount" to jobs.count { it.trackerStatus != null }.toString(),
            "answerBankCount" to answers.size.toString()
        )
        return json.encodeToString(
            kotlinx.serialization.builtins.MapSerializer(
                kotlinx.serialization.serializer<String>(),
                kotlinx.serialization.serializer<String>()
            ),
            payload
        )
    }

    suspend fun deleteAllUserData() {
        jobDao.deleteAll()
        trackerDao.deleteAll()
        answerBankDao.deleteAll()
        actionTaskDao.deleteAll()
        runLogDao.deleteAll()
        aiScoreCacheDao.deleteAll()
        tailoredApplicationDao.deleteAll()
        profileRepository.clear()
        preferencesRepository.clearAll()
    }
}
