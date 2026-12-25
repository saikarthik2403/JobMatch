package com.jobmatch.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_profile")
data class ProfileEntity(
    @PrimaryKey val id: Long = 1L,
    val fullName: String,
    val email: String,
    val phone: String,
    val location: String,
    val linksJson: String,
    val summary: String,
    val targetRolesJson: String,
    val skillsJson: String,
    val titlesJson: String,
    val yearsOfExperience: Int,
    val preferredLocationsJson: String,
    val preferredWorkModesJson: String,
    val minMatchScore: Int,
    val experiencesJson: String,
    val educationJson: String,
    val rawResumeText: String,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "jobs")
data class JobEntity(
    @PrimaryKey val id: String,
    val externalId: String,
    val dedupKey: String,
    val source: String,
    val sourceAttribution: String,
    val sourceUrl: String,
    val applyUrl: String,
    val title: String,
    val company: String,
    val location: String,
    val workMode: String,
    val description: String,
    val isSnippetOnly: Boolean,
    val postedAtEpochMs: Long,
    val fetchedAtEpochMs: Long,
    val salaryText: String,
    val requiredSkillsJson: String,
    val preferredSkillsJson: String,
    val matchedSkillsJson: String,
    val missingSkillsJson: String,
    val matchScore: Int,
    val scoreBand: String,
    val isBasicScore: Boolean,
    val isLowConfidence: Boolean,
    val metricScoresJson: String,
    val explanation: String,
    val improvementTipsJson: String,
    val experienceYearsRequired: Int?,
    val isNewToday: Boolean
)

@Entity(tableName = "job_tracker")
data class TrackerEntity(
    @PrimaryKey val jobId: String,
    val status: String,
    val notes: String,
    val updatedAtEpochMs: Long,
    val appliedAtEpochMs: Long?
)

@Entity(tableName = "answer_bank")
data class AnswerBankEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val questionKey: String,
    val label: String,
    val answer: String,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "action_tasks")
data class ActionTaskEntity(
    @PrimaryKey val id: String,
    val title: String,
    val subtitle: String,
    val type: String,
    val relatedJobId: String?,
    val isCompleted: Boolean,
    val createdAtEpochMs: Long
)

@Entity(tableName = "run_logs")
data class RunLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampEpochMs: Long,
    val sourceName: String,
    val fetchedCount: Int,
    val newSavedCount: Int,
    val filteredOutCount: Int = 0,
    val status: String,
    val errorMessage: String?
)

@Entity(tableName = "ai_score_cache")
data class AiScoreCacheEntity(
    @PrimaryKey val cacheKey: String,
    val jobId: String,
    val modelName: String,
    val extractedJson: String,
    val createdAtEpochMs: Long
)

@Entity(tableName = "tailored_applications")
data class TailoredApplicationEntity(
    @PrimaryKey val jobId: String,
    val tailoredSummary: String,
    val reorderedSkillsJson: String,
    val tailoredBulletsJson: String,
    val changeLogJson: String,
    val coverLetter: String,
    val referralMessage: String,
    val hiringManagerEmail: String,
    val isApproved: Boolean,
    val createdAtEpochMs: Long
)
