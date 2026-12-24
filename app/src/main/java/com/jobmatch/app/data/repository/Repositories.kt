package com.jobmatch.app.data.repository

import com.jobmatch.app.core.datastore.PreferencesRepository
import com.jobmatch.app.core.util.SkillNormalizer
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
import com.jobmatch.app.domain.dedup.JobDeduplicator
import com.jobmatch.app.domain.model.ActionTask
import com.jobmatch.app.domain.model.AnswerBankEntry
import com.jobmatch.app.domain.model.JobPosting
import com.jobmatch.app.domain.model.RunLogEntry
import com.jobmatch.app.domain.model.ScoreBand
import com.jobmatch.app.domain.model.TrackerStatus
import com.jobmatch.app.domain.model.UserProfile
import com.jobmatch.app.domain.model.WorkMode
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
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
    val sourceErrors: List<String>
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
            return SyncSummary(6, 0, 92, 4, emptyList())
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

        val toSave = mutableListOf<JobPosting>()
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
            toSave.add(scoreBaseline(merged, profile))
        }

        if (toSave.isNotEmpty()) {
            jobDao.upsertAll(toSave.map { it.toEntity(json, JobDeduplicator.buildDedupKey(it)) })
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
        }
        runLogDao.insertAll(logs)

        // Prune unsaved jobs older than 30 days
        jobDao.deleteUnsavedOlderThan(now - 30L * 86_400_000L)

        val minScore = profile?.minMatchScore ?: 60
        val topScore = toSave.maxOfOrNull { it.matchScore } ?: 0
        val aboveMin = toSave.count { it.isNewToday && it.matchScore >= minScore }
        val errors = results.mapNotNull { it.errorMessage }
        return SyncSummary(
            fetchedCount = allFetched.size,
            newSavedCount = newCount,
            topScore = topScore,
            aboveMinCount = aboveMin,
            sourceErrors = errors
        )
    }

    private fun scoreBaseline(job: JobPosting, profile: UserProfile?): JobPosting {
        if (profile == null) return job
        val userSkillsNormalized = profile.skills.map { SkillNormalizer.normalize(it) }.toSet()
        val hay = "${job.title} ${job.description}".lowercase()
        val matched = profile.skills.filter { skill ->
            val norm = SkillNormalizer.normalize(skill)
            job.requiredSkills.any { SkillNormalizer.normalize(it) == norm } ||
                hay.contains(skill.lowercase())
        }.distinct()
        val missing = job.requiredSkills.filter { req ->
            userSkillsNormalized.none { it == SkillNormalizer.normalize(req) }
        }
        val skillScore = when {
            job.requiredSkills.isNotEmpty() -> {
                val hits = job.requiredSkills.count { req ->
                    userSkillsNormalized.contains(SkillNormalizer.normalize(req))
                }
                (hits * 100) / job.requiredSkills.size
            }
            profile.skills.isNotEmpty() -> ((matched.size * 100) / profile.skills.size.coerceAtLeast(1)).coerceAtMost(100)
            else -> 50
        }
        val titleScore = if (profile.targetRoles.any { role ->
                job.title.contains(role, ignoreCase = true) ||
                    role.split(" ").any { word -> word.length > 2 && job.title.contains(word, ignoreCase = true) }
            }
        ) 85 else 45
        val locScore = if (profile.preferredLocations.any { loc ->
                job.location.contains(loc, ignoreCase = true) ||
                    (loc.equals("Remote", true) && job.workMode == WorkMode.REMOTE)
            }
        ) 100 else 40
        val total = ((skillScore * 40 + 50 * 10 + titleScore * 30 + locScore * 20) / 100).coerceIn(0, 100)
        return job.copy(
            matchedSkills = matched,
            missingSkills = missing,
            matchScore = total,
            scoreBand = ScoreBand.fromScore(total),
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
            val rescored = scoreBaseline(entity.toDomain(json), profile)
            rescored.toEntity(json, entity.dedupKey)
        }
        jobDao.upsertAll(updated)
        return updated.size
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
