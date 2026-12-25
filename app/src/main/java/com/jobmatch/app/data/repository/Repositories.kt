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
import com.jobmatch.app.domain.model.JobSourceType
import com.jobmatch.app.domain.model.RefreshProgressState
import com.jobmatch.app.domain.model.RunLogEntry
import com.jobmatch.app.domain.model.SourceSyncProgress
import com.jobmatch.app.domain.model.SyncPhase
import com.jobmatch.app.domain.model.TailoredApplication
import com.jobmatch.app.domain.model.TrackerStatus
import com.jobmatch.app.domain.model.UserProfile
import com.jobmatch.app.domain.scoring.LocalJobExtractor
import com.jobmatch.app.domain.scoring.MatchScorer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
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
        profileDao.observeProfile()
            .map { it?.toDomain(json) }
            .flowOn(Dispatchers.Default)

    suspend fun getProfile(): UserProfile? = withContext(Dispatchers.IO) {
        profileDao.getProfile()?.toDomain(json)
    }

    suspend fun saveProfile(profile: UserProfile) = withContext(Dispatchers.IO) {
        profileDao.upsert(profile.copy(updatedAtEpochMs = System.currentTimeMillis()).toEntity(json))
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        profileDao.deleteAll()
    }
}

data class SyncSummary(
    val fetchedCount: Int,
    val newSavedCount: Int,
    val topScore: Int,
    val aboveMinCount: Int,
    val aiUpgradedCount: Int = 0,
    val sourceErrors: List<String> = emptyList(),
    val filteredOutCount: Int = 0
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
    private val repositoryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mergeMutex = Mutex()
    private val _refreshProgress = MutableStateFlow(RefreshProgressState())
    val refreshProgress: StateFlow<RefreshProgressState> = _refreshProgress.asStateFlow()

    @Volatile
    private var activeRefreshJob: Job? = null

    @Volatile
    private var activeAiJob: Job? = null

    fun observeAllJobs(): Flow<List<JobPosting>> = combine(
        jobDao.observeAllJobs(),
        trackerDao.observeAll()
    ) { jobs, trackers ->
        val trackerMap = trackers.associateBy { it.jobId }
        jobs.map { it.toDomain(json, trackerMap[it.id]) }
    }.flowOn(Dispatchers.Default)

    fun observeTodayJobs(): Flow<List<JobPosting>> = combine(
        jobDao.observeTodayJobs(),
        trackerDao.observeAll()
    ) { jobs, trackers ->
        val trackerMap = trackers.associateBy { it.jobId }
        jobs.map { it.toDomain(json, trackerMap[it.id]) }
    }.flowOn(Dispatchers.Default)

    fun observeJobById(jobId: String): Flow<JobPosting?> = combine(
        jobDao.observeJobById(jobId),
        trackerDao.observeForJob(jobId)
    ) { job, tracker ->
        job?.toDomain(json, tracker)
    }.flowOn(Dispatchers.Default)

    fun observeRunLogs(): Flow<List<RunLogEntry>> =
        runLogDao.observeRecent()
            .map { list -> list.map { it.toDomain() } }
            .flowOn(Dispatchers.Default)

    fun observeAnswerBank(): Flow<List<AnswerBankEntry>> =
        answerBankDao.observeAll()
            .map { list -> list.map { it.toDomain() } }
            .flowOn(Dispatchers.Default)

    fun observeActionTasks(): Flow<List<ActionTask>> =
        actionTaskDao.observeAll()
            .map { list -> list.map { it.toDomain() } }
            .flowOn(Dispatchers.Default)

    fun observeAllTailoredApplications(): Flow<List<TailoredApplication>> =
        tailoredApplicationDao.observeAll()
            .map { list -> list.map { it.toDomain(json) } }
            .flowOn(Dispatchers.Default)

    fun observeTailoredApplication(jobId: String): Flow<TailoredApplication?> =
        tailoredApplicationDao.observeForJob(jobId)
            .map { it?.toDomain(json) }
            .flowOn(Dispatchers.Default)

    suspend fun prepareTailoredApplication(jobId: String): TailoredApplication? = withContext(Dispatchers.IO) {
        val job = jobDao.getJobById(jobId)?.toDomain(json) ?: return@withContext null
        val profile = profileRepository.getProfile() ?: return@withContext null
        val settings = preferencesRepository.settingsFlow.first()
        val geminiKey = preferencesRepository.getGeminiApiKey()
        val tailored = applicationHelper.buildTailoredApplication(
            job = job,
            profile = profile,
            geminiKey = geminiKey,
            model = settings.selectedGeminiModel
        )
        tailoredApplicationDao.upsert(tailored.toEntity(json))
        tailored
    }

    suspend fun approveTailoredApplication(jobId: String) = withContext(Dispatchers.IO) {
        val existing = tailoredApplicationDao.getForJob(jobId)?.toDomain(json) ?: return@withContext
        tailoredApplicationDao.upsert(existing.copy(isApproved = true).toEntity(json))
    }

    suspend fun analyzeRecruiterReply(
        recruiterMessage: String,
        jobTitle: String,
        company: String
    ): RecruiterReplyAnalysis = withContext(Dispatchers.IO) {
        val profile = profileRepository.getProfile()
        val settings = preferencesRepository.settingsFlow.first()
        val geminiKey = preferencesRepository.getGeminiApiKey()
        applicationHelper.analyzeRecruiterReply(
            recruiterMessage = recruiterMessage,
            jobTitle = jobTitle,
            company = company,
            profile = profile,
            geminiKey = geminiKey,
            model = settings.selectedGeminiModel
        )
    }

    suspend fun prepareDailyReviewQueue(maxPerDay: Int = 3) = withContext(Dispatchers.IO) {
        val profile = profileRepository.getProfile() ?: return@withContext
        val startOfToday = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val existingTailored = tailoredApplicationDao.observeAll().first()
        val createdToday = existingTailored.count { it.createdAtEpochMs >= startOfToday }
        val remaining = (maxPerDay - createdToday).coerceAtLeast(0)
        if (remaining > 0) {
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
        }

        val allJobs = jobDao.getAllJobsOnce().map { it.toDomain(json) }
        val suggested = applicationHelper.generateSuggestedTasks(allJobs)
        if (suggested.isNotEmpty()) {
            actionTaskDao.upsertAll(suggested.map { it.toEntity() })
        }
    }

    suspend fun enableDemoModeAndSeed() = withContext(Dispatchers.IO) {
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

    fun triggerInteractiveRefresh() {
        if (activeRefreshJob?.isActive == true) return
        activeRefreshJob = repositoryScope.launch {
            try {
                val summary = performSync(awaitAi = false)
                _refreshProgress.update { current ->
                    current.copy(
                        isRefreshing = false,
                        summaryMessage = buildSummaryMessage(summary)
                    )
                }
            } catch (_: CancellationException) {
                _refreshProgress.update { current ->
                    current.copy(
                        isRefreshing = false,
                        sourceProgress = current.sourceProgress.map { sp ->
                            if (sp.phase == SyncPhase.FETCHING || sp.phase == SyncPhase.PENDING) {
                                sp.copy(phase = SyncPhase.CANCELLED, message = "Cancelled")
                            } else sp
                        },
                        summaryMessage = "Refresh cancelled"
                    )
                }
            } catch (err: Exception) {
                _refreshProgress.update { current ->
                    current.copy(
                        isRefreshing = false,
                        summaryMessage = err.message ?: "Refresh failed"
                    )
                }
            }
        }
    }

    fun cancelInteractiveRefresh() {
        activeRefreshJob?.cancel()
        activeAiJob?.cancel()
        _refreshProgress.update { current ->
            current.copy(
                isRefreshing = false,
                isAiScoringInBackground = false,
                aiStatusMessage = null,
                sourceProgress = current.sourceProgress.map { sp ->
                    if (sp.phase == SyncPhase.FETCHING || sp.phase == SyncPhase.PENDING) {
                        sp.copy(phase = SyncPhase.CANCELLED, message = "Cancelled")
                    } else sp
                },
                summaryMessage = "Refresh cancelled"
            )
        }
    }

    suspend fun refreshLiveOrDemo(): SyncSummary = withContext(Dispatchers.IO) {
        performSync(awaitAi = true)
    }

    private suspend fun performSync(awaitAi: Boolean): SyncSummary {
        val settings = preferencesRepository.settingsFlow.first()
        if (settings.demoModeEnabled) {
            try {
                val now = System.currentTimeMillis()
                val demoJobs = DemoDataProvider.sampleJobs(now)
                val entities = demoJobs.map { it.toEntity(json, JobDeduplicator.buildDedupKey(it)) }
                jobDao.upsertAll(entities)
                _refreshProgress.value = RefreshProgressState(
                    isRefreshing = true,
                    sourceProgress = listOf(
                        SourceSyncProgress(
                            source = JobSourceType.DEMO,
                            label = "Demo Mode",
                            phase = SyncPhase.DONE,
                            fetchedCount = demoJobs.size,
                            savedCount = demoJobs.size,
                            filteredOutCount = 0,
                            message = "Loaded ${demoJobs.size} sample jobs"
                        )
                    )
                )
                runLogDao.insertAll(
                    listOf(
                        RunLogEntity(
                            timestampEpochMs = now,
                            sourceName = "Demo Mode",
                            fetchedCount = demoJobs.size,
                            newSavedCount = 0,
                            filteredOutCount = 0,
                            status = "Success (Demo)",
                            errorMessage = null
                        )
                    )
                )
                val profile = profileRepository.getProfile()
                val minScore = profile?.minMatchScore ?: 60
                val topScore = demoJobs.maxOfOrNull { it.matchScore } ?: 0
                val aboveMin = demoJobs.count { it.matchScore >= minScore }
                return SyncSummary(
                    fetchedCount = demoJobs.size,
                    newSavedCount = 0,
                    topScore = topScore,
                    aboveMinCount = aboveMin,
                    aiUpgradedCount = 0,
                    sourceErrors = emptyList()
                )
            } finally {
                _refreshProgress.update { it.copy(isRefreshing = false) }
            }
        }

        val now = System.currentTimeMillis()
        val startOfToday = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        jobDao.markOlderJobsNotToday(startOfToday)

        val profile = profileRepository.getProfile()
        val query = JobQuery.fromProfile(profile)

        val orderedSources = jobSources.sortedBy { it.sourceType.displayName }
        _refreshProgress.value = RefreshProgressState(
            isRefreshing = true,
            sourceProgress = orderedSources.map {
                SourceSyncProgress(
                    source = it.sourceType,
                    label = it.sourceType.displayName,
                    phase = SyncPhase.FETCHING,
                    message = "Fetching..."
                )
            },
            summaryMessage = null
        )

        val existingMap = mergeMutex.withLock {
            jobDao.getAllJobsOnce().associateBy { it.dedupKey }.toMutableMap()
        }

        var totalFetched = 0
        var totalNewSaved = 0
        var totalFilteredOut = 0
        val errors = mutableListOf<String>()

        try {
            coroutineScope {
                orderedSources.map { source ->
                    async(Dispatchers.IO) {
                        val res = fetchSingleSourceWithTimeout(source, query)
                        val persisted = processAndPersistSourceResult(
                            res = res,
                            now = now,
                            profile = profile,
                            existingMap = existingMap
                        )
                        mergeMutex.withLock {
                            totalFetched += res.rawFetchedCount
                            totalNewSaved += persisted.newSavedCount
                            totalFilteredOut += persisted.filteredOutCount
                            if (res.errorMessage != null) {
                                errors.add("${res.sourceLabel}: ${res.errorMessage}")
                            }
                        }
                    }
                }.awaitAll()
            }

            // Prune unsaved jobs older than 30 days
            jobDao.deleteUnsavedOlderThan(now - 30L * 86_400_000L)

            val geminiKey = preferencesRepository.getGeminiApiKey()
            var aiUpgradedCount = 0
            if (profile != null && geminiKey.isNotBlank()) {
                if (awaitAi) {
                    aiUpgradedCount = runBackgroundAiUpgrade(profile, geminiKey, settings.selectedGeminiModel, now)
                } else {
                    launchBackgroundAiUpgrade(profile, geminiKey, settings.selectedGeminiModel, now)
                }
            }

            // Prepare local deterministic review queue / tasks without blocking UI
            repositoryScope.launch {
                runCatching { prepareDailyReviewQueue(maxPerDay = 3) }
            }

            val currentToday = withContext(Dispatchers.Default) {
                jobDao.getAllJobsOnce().map { it.toDomain(json) }.filter { it.isNewToday }
            }
            val minScore = profile?.minMatchScore ?: 60
            val topScore = currentToday.maxOfOrNull { it.matchScore } ?: 0
            val aboveMin = currentToday.count { it.matchScore >= minScore }

            return SyncSummary(
                fetchedCount = totalFetched,
                newSavedCount = totalNewSaved,
                topScore = topScore,
                aboveMinCount = aboveMin,
                aiUpgradedCount = aiUpgradedCount,
                sourceErrors = errors,
                filteredOutCount = totalFilteredOut
            )
        } finally {
            _refreshProgress.update { it.copy(isRefreshing = false) }
        }
    }

    private suspend fun fetchSingleSourceWithTimeout(
        source: JobSource,
        query: JobQuery
    ): JobSourceFetchResult {
        return try {
            withTimeout(SOURCE_TIMEOUT_MS) {
                source.fetchJobs(query)
            }
        } catch (_: TimeoutCancellationException) {
            JobSourceFetchResult(
                source = source.sourceType,
                sourceLabel = source.sourceType.displayName,
                jobs = emptyList(),
                errorMessage = "Timed out after ${SOURCE_TIMEOUT_MS / 1000}s"
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (err: Exception) {
            JobSourceFetchResult(
                source = source.sourceType,
                sourceLabel = source.sourceType.displayName,
                jobs = emptyList(),
                errorMessage = err.message ?: "Unexpected source failure"
            )
        }
    }

    private data class PersistedSourceStats(
        val newSavedCount: Int,
        val filteredOutCount: Int
    )

    private suspend fun processAndPersistSourceResult(
        res: JobSourceFetchResult,
        now: Long,
        profile: UserProfile?,
        existingMap: MutableMap<String, com.jobmatch.app.data.local.entity.JobEntity>
    ): PersistedSourceStats {
        val (dedupedBatch, internalDedupRemoved) = withContext(Dispatchers.Default) {
            val deduped = JobDeduplicator.deduplicate(res.jobs)
            deduped to (res.jobs.size - deduped.size).coerceAtLeast(0)
        }

        val scoredEntities = withContext(Dispatchers.Default) {
            dedupedBatch.map { job ->
                val key = JobDeduplicator.buildDedupKey(job)
                val scored = scoreBaseline(job.copy(isNewToday = true), profile)
                key to scored
            }
        }

        var newCount = 0
        var existingShorterReplacedOrSkipped = 0
        val toUpsert = mutableListOf<com.jobmatch.app.data.local.entity.JobEntity>()

        mergeMutex.withLock {
            for ((key, incomingScored) in scoredEntities) {
                val existing = existingMap[key]
                if (existing != null) {
                    val existingDomain = existing.toDomain(json)
                    if (existingDomain.description.length > incomingScored.description.length) {
                        val updated = existingDomain.copy(isNewToday = existingDomain.isNewToday)
                            .let { scoreBaseline(it, profile) }
                            .toEntity(json, key)
                        existingMap[key] = updated
                        toUpsert.add(updated)
                        existingShorterReplacedOrSkipped++
                    } else {
                        val updated = incomingScored.copy(
                            id = existingDomain.id,
                            isNewToday = existingDomain.isNewToday
                        ).toEntity(json, key)
                        existingMap[key] = updated
                        toUpsert.add(updated)
                    }
                } else {
                    val entity = incomingScored.toEntity(json, key)
                    existingMap[key] = entity
                    toUpsert.add(entity)
                    newCount++
                }
            }
        }

        if (toUpsert.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                jobDao.upsertAll(toUpsert)
            }
        }

        val totalFiltered = res.filteredOutCount + internalDedupRemoved + existingShorterReplacedOrSkipped
        val phase = when {
            res.errorMessage?.contains("Timed out", ignoreCase = true) == true -> SyncPhase.TIMED_OUT
            res.errorMessage != null -> SyncPhase.ERROR
            res.skippedReason != null -> SyncPhase.SKIPPED
            else -> SyncPhase.DONE
        }
        val statusText = when (phase) {
            SyncPhase.TIMED_OUT -> "Timed out (30s)"
            SyncPhase.ERROR -> "Error"
            SyncPhase.SKIPPED -> "Skipped (${res.skippedReason})"
            else -> "Success"
        }

        runLogDao.insertAll(
            listOf(
                RunLogEntity(
                    timestampEpochMs = now,
                    sourceName = res.sourceLabel,
                    fetchedCount = res.rawFetchedCount,
                    newSavedCount = newCount,
                    filteredOutCount = totalFiltered,
                    status = statusText,
                    errorMessage = res.errorMessage
                )
            )
        )

        val progressMsg = when (phase) {
            SyncPhase.DONE -> "${res.rawFetchedCount} fetched • $newCount new"
            SyncPhase.SKIPPED -> res.skippedReason ?: "Skipped"
            SyncPhase.TIMED_OUT -> res.errorMessage ?: "Timed out"
            SyncPhase.ERROR -> res.errorMessage ?: "Error"
            else -> ""
        }
        _refreshProgress.update { current ->
            val updatedList = current.sourceProgress.map { item ->
                if (item.source == res.source) {
                    item.copy(
                        phase = phase,
                        fetchedCount = res.rawFetchedCount,
                        savedCount = newCount,
                        filteredOutCount = totalFiltered,
                        message = progressMsg
                    )
                } else item
            }
            current.copy(sourceProgress = updatedList)
        }

        return PersistedSourceStats(
            newSavedCount = newCount,
            filteredOutCount = totalFiltered
        )
    }

    private fun launchBackgroundAiUpgrade(
        profile: UserProfile,
        geminiKey: String,
        model: String,
        now: Long
    ) {
        activeAiJob?.cancel()
        activeAiJob = repositoryScope.launch {
            runCatching {
                runBackgroundAiUpgrade(profile, geminiKey, model, now)
            }
        }
    }

    private suspend fun runBackgroundAiUpgrade(
        profile: UserProfile,
        geminiKey: String,
        model: String,
        now: Long
    ): Int {
        val candidatesForAi = withContext(Dispatchers.Default) {
            jobDao.getAllJobsOnce()
                .map { it.toDomain(json) }
                .filter { it.isBasicScore }
                .sortedByDescending { LocalJobExtractor.preFilterOverlapScore(it, profile) }
                .take(GeminiService.MAX_AI_JOBS_PER_RUN)
        }
        if (candidatesForAi.isEmpty()) return 0

        _refreshProgress.update {
            it.copy(
                isAiScoringInBackground = true,
                aiStatusMessage = "AI scoring top ${candidatesForAi.size} jobs in background..."
            )
        }

        var aiUpgradedCount = 0
        var aiLog: RunLogEntity? = null
        try {
            when (val outcome = geminiService.extractJobsInBatches(
                apiKey = geminiKey,
                model = model,
                profile = profile,
                jobs = candidatesForAi
            )) {
                is AiBatchOutcome.Success -> {
                    val upgraded = withContext(Dispatchers.Default) {
                        candidatesForAi.mapNotNull { job ->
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
                    }
                    if (upgraded.isNotEmpty()) {
                        jobDao.upsertAll(upgraded)
                        aiUpgradedCount = upgraded.size
                    }
                    aiLog = RunLogEntity(
                        timestampEpochMs = now,
                        sourceName = "Gemini ($model)",
                        fetchedCount = candidatesForAi.size,
                        newSavedCount = aiUpgradedCount,
                        filteredOutCount = (candidatesForAi.size - aiUpgradedCount).coerceAtLeast(0),
                        status = "Success",
                        errorMessage = null
                    )
                }
                is AiBatchOutcome.QuotaExceeded -> {
                    aiLog = RunLogEntity(
                        timestampEpochMs = now,
                        sourceName = "Gemini ($model)",
                        fetchedCount = candidatesForAi.size,
                        newSavedCount = 0,
                        filteredOutCount = candidatesForAi.size,
                        status = "Fallback (Basic score kept)",
                        errorMessage = outcome.message
                    )
                }
                is AiBatchOutcome.Failed -> {
                    aiLog = RunLogEntity(
                        timestampEpochMs = now,
                        sourceName = "Gemini ($model)",
                        fetchedCount = candidatesForAi.size,
                        newSavedCount = 0,
                        filteredOutCount = candidatesForAi.size,
                        status = "Error (Basic score kept)",
                        errorMessage = outcome.message
                    )
                }
            }
        } finally {
            aiLog?.let { runLogDao.insertAll(listOf(it)) }
            _refreshProgress.update {
                it.copy(
                    isAiScoringInBackground = false,
                    aiStatusMessage = if (aiUpgradedCount > 0) "AI upgraded $aiUpgradedCount jobs" else null
                )
            }
        }
        return aiUpgradedCount
    }

    private fun buildSummaryMessage(summary: SyncSummary): String {
        val errNote = if (summary.sourceErrors.isNotEmpty()) {
            " • ${summary.sourceErrors.size} warning(s)"
        } else ""
        return "Fetched ${summary.fetchedCount} jobs • ${summary.newSavedCount} new$errNote"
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

    suspend fun updateTrackerStatus(jobId: String, status: TrackerStatus?, notes: String? = null) = withContext(Dispatchers.IO) {
        val existing = trackerDao.getForJob(jobId)
        if (status == null) {
            trackerDao.delete(jobId)
            return@withContext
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

    suspend fun saveAnswerBankEntry(entry: AnswerBankEntry) = withContext(Dispatchers.IO) {
        answerBankDao.upsert(entry.copy(updatedAtEpochMs = System.currentTimeMillis()).toEntity())
    }

    suspend fun toggleTaskCompleted(taskId: String, completed: Boolean) = withContext(Dispatchers.IO) {
        actionTaskDao.setCompleted(taskId, completed)
    }

    suspend fun rescoreJobsForProfile(profile: UserProfile): Int = withContext(Dispatchers.Default) {
        val existing = jobDao.getAllJobsOnce()
        if (existing.isEmpty()) return@withContext 0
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
        withContext(Dispatchers.IO) {
            jobDao.upsertAll(updated)
        }
        updated.size
    }

    suspend fun exportAllDataJson(): String = withContext(Dispatchers.IO) {
        val profile = profileRepository.getProfile()
        val jobs = jobDao.getAllJobsOnce().map { it.toDomain(json) }
        val answers = answerBankDao.getAllOnce().map { it.toDomain() }
        val payload = mapOf(
            "exportedAtEpochMs" to System.currentTimeMillis().toString(),
            "profileName" to (profile?.fullName ?: ""),
            "skills" to (profile?.skills?.joinToString(", ") ?: ""),
            "jobsCount" to jobs.size.toString(),
            "trackedJobsCount" to jobs.count { it.trackerStatus != null }.toString(),
            "answerBankCount" to answers.size.toString()
        )
        json.encodeToString(
            kotlinx.serialization.builtins.MapSerializer(
                kotlinx.serialization.serializer<String>(),
                kotlinx.serialization.serializer<String>()
            ),
            payload
        )
    }

    suspend fun deleteAllUserData() = withContext(Dispatchers.IO) {
        activeRefreshJob?.cancel()
        activeAiJob?.cancel()
        jobDao.deleteAll()
        trackerDao.deleteAll()
        answerBankDao.deleteAll()
        actionTaskDao.deleteAll()
        runLogDao.deleteAll()
        aiScoreCacheDao.deleteAll()
        tailoredApplicationDao.deleteAll()
        profileRepository.clear()
        preferencesRepository.clearAll()
        _refreshProgress.value = RefreshProgressState()
    }

    companion object {
        const val SOURCE_TIMEOUT_MS = 30_000L
    }
}
