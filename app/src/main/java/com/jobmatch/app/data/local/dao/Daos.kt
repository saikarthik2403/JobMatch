package com.jobmatch.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.jobmatch.app.data.local.entity.ActionTaskEntity
import com.jobmatch.app.data.local.entity.AiScoreCacheEntity
import com.jobmatch.app.data.local.entity.AnswerBankEntity
import com.jobmatch.app.data.local.entity.JobEntity
import com.jobmatch.app.data.local.entity.ProfileEntity
import com.jobmatch.app.data.local.entity.RunLogEntity
import com.jobmatch.app.data.local.entity.TailoredApplicationEntity
import com.jobmatch.app.data.local.entity.TrackerEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM user_profile WHERE id = 1")
    fun observeProfile(): Flow<ProfileEntity?>

    @Query("SELECT * FROM user_profile WHERE id = 1")
    suspend fun getProfile(): ProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: ProfileEntity)

    @Query("DELETE FROM user_profile")
    suspend fun deleteAll()
}

@Dao
interface JobDao {
    @Query("SELECT * FROM jobs ORDER BY matchScore DESC, postedAtEpochMs DESC")
    fun observeAllJobs(): Flow<List<JobEntity>>

    @Query("SELECT * FROM jobs WHERE isNewToday = 1 ORDER BY matchScore DESC, postedAtEpochMs DESC")
    fun observeTodayJobs(): Flow<List<JobEntity>>

    @Query("SELECT * FROM jobs WHERE id = :id")
    fun observeJobById(id: String): Flow<JobEntity?>

    @Query("SELECT * FROM jobs WHERE id = :id")
    suspend fun getJobById(id: String): JobEntity?

    @Query("SELECT * FROM jobs")
    suspend fun getAllJobsOnce(): List<JobEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(jobs: List<JobEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(job: JobEntity)

    @Query("UPDATE jobs SET isNewToday = 0 WHERE fetchedAtEpochMs < :startOfTodayEpochMs")
    suspend fun markOlderJobsNotToday(startOfTodayEpochMs: Long)

    @Query(
        """
        DELETE FROM jobs
        WHERE fetchedAtEpochMs < :cutoffEpochMs
          AND id NOT IN (SELECT jobId FROM job_tracker)
        """
    )
    suspend fun deleteUnsavedOlderThan(cutoffEpochMs: Long): Int

    @Query("DELETE FROM jobs WHERE source = 'DEMO'")
    suspend fun deleteDemoJobs()

    @Query("DELETE FROM jobs")
    suspend fun deleteAll()
}

@Dao
interface TrackerDao {
    @Query("SELECT * FROM job_tracker ORDER BY updatedAtEpochMs DESC")
    fun observeAll(): Flow<List<TrackerEntity>>

    @Query("SELECT * FROM job_tracker WHERE jobId = :jobId")
    fun observeForJob(jobId: String): Flow<TrackerEntity?>

    @Query("SELECT * FROM job_tracker WHERE jobId = :jobId")
    suspend fun getForJob(jobId: String): TrackerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: TrackerEntity)

    @Query("DELETE FROM job_tracker WHERE jobId = :jobId")
    suspend fun delete(jobId: String)

    @Query("DELETE FROM job_tracker")
    suspend fun deleteAll()
}

@Dao
interface AnswerBankDao {
    @Query("SELECT * FROM answer_bank ORDER BY id ASC")
    fun observeAll(): Flow<List<AnswerBankEntity>>

    @Query("SELECT * FROM answer_bank ORDER BY id ASC")
    suspend fun getAllOnce(): List<AnswerBankEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: AnswerBankEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<AnswerBankEntity>)

    @Query("DELETE FROM answer_bank WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM answer_bank")
    suspend fun deleteAll()
}

@Dao
interface ActionTaskDao {
    @Query("SELECT * FROM action_tasks ORDER BY isCompleted ASC, createdAtEpochMs DESC")
    fun observeAll(): Flow<List<ActionTaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(tasks: List<ActionTaskEntity>)

    @Query("UPDATE action_tasks SET isCompleted = :completed WHERE id = :id")
    suspend fun setCompleted(id: String, completed: Boolean)

    @Query("DELETE FROM action_tasks")
    suspend fun deleteAll()
}

@Dao
interface RunLogDao {
    @Query("SELECT * FROM run_logs ORDER BY timestampEpochMs DESC LIMIT 50")
    fun observeRecent(): Flow<List<RunLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(logs: List<RunLogEntity>)

    @Query("DELETE FROM run_logs")
    suspend fun deleteAll()
}

@Dao
interface AiScoreCacheDao {
    @Query("SELECT * FROM ai_score_cache WHERE cacheKey = :cacheKey")
    suspend fun getByKey(cacheKey: String): AiScoreCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: AiScoreCacheEntity)

    @Query("DELETE FROM ai_score_cache")
    suspend fun deleteAll()
}

@Dao
interface TailoredApplicationDao {
    @Query("SELECT * FROM tailored_applications ORDER BY createdAtEpochMs DESC")
    fun observeAll(): Flow<List<TailoredApplicationEntity>>

    @Query("SELECT * FROM tailored_applications WHERE jobId = :jobId")
    fun observeForJob(jobId: String): Flow<TailoredApplicationEntity?>

    @Query("SELECT * FROM tailored_applications WHERE jobId = :jobId")
    suspend fun getForJob(jobId: String): TailoredApplicationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: TailoredApplicationEntity)

    @Query("DELETE FROM tailored_applications")
    suspend fun deleteAll()
}
