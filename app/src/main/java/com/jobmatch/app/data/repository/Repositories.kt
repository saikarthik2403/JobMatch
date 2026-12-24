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
import com.jobmatch.app.domain.model.ActionTask
import com.jobmatch.app.domain.model.AnswerBankEntry
import com.jobmatch.app.domain.model.JobPosting
import com.jobmatch.app.domain.model.RunLogEntry
import com.jobmatch.app.domain.model.TrackerStatus
import com.jobmatch.app.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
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
            val dedupKey = "${job.title.lowercase().trim()}|${job.company.lowercase().trim()}|${job.location.lowercase().trim()}"
            job.toEntity(json, dedupKey)
        }
        jobDao.upsertAll(jobs)
        DemoDataProvider.sampleTrackerEntries(now).forEach { trackerDao.upsert(it) }
        if (answerBankDao.getAllOnce().isEmpty()) {
            answerBankDao.upsertAll(DemoDataProvider.sampleAnswerBank(now).map { it.toEntity() })
        }
        actionTaskDao.upsertAll(DemoDataProvider.sampleActionTasks(now).map { it.toEntity() })
        runLogDao.insertAll(DemoDataProvider.sampleRunLogs(now))
    }

    suspend fun refreshDemoMode() {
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
        val userSkillsNormalized = profile.skills.map { com.jobmatch.app.core.util.SkillNormalizer.normalize(it) }.toSet()
        val updated = existing.map { entity ->
            val job = entity.toDomain(json)
            val matched = job.requiredSkills.filter { req ->
                val n = com.jobmatch.app.core.util.SkillNormalizer.normalize(req)
                userSkillsNormalized.contains(n)
            }
            val missing = job.requiredSkills.filter { req ->
                val n = com.jobmatch.app.core.util.SkillNormalizer.normalize(req)
                !userSkillsNormalized.contains(n)
            }
            val skillScore = if (job.requiredSkills.isNotEmpty()) {
                (matched.size * 100) / job.requiredSkills.size
            } else {
                job.metricScores.firstOrNull { it.name == "Required skills" }?.score ?: 50
            }
            val titleScore = if (profile.targetRoles.any { role ->
                    job.title.contains(role, ignoreCase = true) ||
                        role.split(" ").any { word -> word.length > 2 && job.title.contains(word, ignoreCase = true) }
                }
            ) 85 else 45
            val locScore = if (profile.preferredLocations.any { loc ->
                    job.location.contains(loc, ignoreCase = true) ||
                        (loc.equals("Remote", true) && job.workMode == com.jobmatch.app.domain.model.WorkMode.REMOTE)
                }
            ) 100 else 40
            val newTotal = ((skillScore * 40 + 50 * 10 + titleScore * 30 + locScore * 20) / 100).coerceIn(0, 100)
            val band = com.jobmatch.app.domain.model.ScoreBand.fromScore(newTotal)
            entity.copy(
                matchedSkillsJson = json.encodeToString(kotlinx.serialization.builtins.ListSerializer(kotlinx.serialization.serializer<String>()), matched),
                missingSkillsJson = json.encodeToString(kotlinx.serialization.builtins.ListSerializer(kotlinx.serialization.serializer<String>()), missing),
                matchScore = newTotal,
                scoreBand = band.name
            )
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
