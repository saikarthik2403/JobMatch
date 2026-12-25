package com.jobmatch.app.domain.model

import kotlinx.serialization.Serializable

enum class WorkMode(val label: String) {
    REMOTE("Remote"),
    HYBRID("Hybrid"),
    ONSITE("Onsite"),
    UNSPECIFIED("Not specified")
}

enum class ScoreBand(val label: String) {
    STRONG("Strong"),
    GOOD("Good"),
    WEAK("Weak");

    companion object {
        fun fromScore(score: Int): ScoreBand = when {
            score >= 80 -> STRONG
            score >= 60 -> GOOD
            else -> WEAK
        }
    }
}

enum class TrackerStatus(val label: String) {
    SAVED("Saved"),
    APPLIED("Applied"),
    INTERVIEW("Interview"),
    OFFER("Offer"),
    REJECTED("Rejected")
}

enum class JobSourceType(val displayName: String, val requiresKey: Boolean) {
    ADZUNA("Adzuna", true),
    REMOTIVE("Remotive", false),
    GREENHOUSE("Greenhouse", false),
    LEVER("Lever", false),
    ASHBY("Ashby", false),
    ARBEITNOW("Arbeitnow", false),
    JSEARCH("JSearch", true),
    DEMO("Demo Mode", false)
}

@Serializable
data class ExperienceItem(
    val id: String,
    val title: String,
    val company: String,
    val duration: String,
    val location: String = "",
    val bullets: List<String> = emptyList()
)

@Serializable
data class EducationItem(
    val id: String,
    val degree: String,
    val institution: String,
    val year: String = ""
)

data class UserProfile(
    val id: Long = 1L,
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val location: String = "India",
    val links: List<String> = emptyList(),
    val summary: String = "",
    val targetRoles: List<String> = emptyList(),
    val skills: List<String> = emptyList(),
    val titles: List<String> = emptyList(),
    val yearsOfExperience: Int = 0,
    val preferredLocations: List<String> = listOf("India"),
    val preferredWorkModes: Set<WorkMode> = setOf(WorkMode.REMOTE, WorkMode.HYBRID, WorkMode.ONSITE),
    val minMatchScore: Int = 60,
    val experiences: List<ExperienceItem> = emptyList(),
    val education: List<EducationItem> = emptyList(),
    val rawResumeText: String = "",
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

@Serializable
data class MetricScore(
    val name: String,
    val score: Int?, // null when Not stated
    val effectiveWeight: Int,
    val stated: Boolean,
    val note: String = ""
)

data class JobPosting(
    val id: String,
    val externalId: String,
    val source: JobSourceType,
    val sourceAttribution: String,
    val sourceUrl: String,
    val applyUrl: String,
    val title: String,
    val company: String,
    val location: String,
    val workMode: WorkMode,
    val description: String,
    val isSnippetOnly: Boolean,
    val postedAtEpochMs: Long,
    val fetchedAtEpochMs: Long,
    val salaryText: String = "",
    val requiredSkills: List<String> = emptyList(),
    val preferredSkills: List<String> = emptyList(),
    val matchedSkills: List<String> = emptyList(),
    val missingSkills: List<String> = emptyList(),
    val matchScore: Int = 0,
    val scoreBand: ScoreBand = ScoreBand.WEAK,
    val isBasicScore: Boolean = true,
    val isLowConfidence: Boolean = false,
    val metricScores: List<MetricScore> = emptyList(),
    val explanation: String = "",
    val improvementTips: List<String> = emptyList(),
    val experienceYearsRequired: Int? = null,
    val isNewToday: Boolean = true,
    val trackerStatus: TrackerStatus? = null,
    val trackerNotes: String = ""
)

data class AnswerBankEntry(
    val id: Long = 0,
    val questionKey: String,
    val label: String,
    val answer: String,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

enum class ActionTaskType {
    TAILOR_RESUME,
    UPDATE_PROFILE,
    FOLLOW_UP,
    PREPARE_REFERRAL,
    REVIEW_REPLY,
    GENERAL
}

data class ActionTask(
    val id: String,
    val title: String,
    val subtitle: String,
    val type: ActionTaskType,
    val relatedJobId: String? = null,
    val isCompleted: Boolean = false,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

data class RunLogEntry(
    val id: Long = 0,
    val timestampEpochMs: Long,
    val sourceName: String,
    val fetchedCount: Int,
    val newSavedCount: Int,
    val filteredOutCount: Int = 0,
    val status: String,
    val errorMessage: String? = null
)

enum class SyncPhase {
    PENDING,
    FETCHING,
    DONE,
    SKIPPED,
    TIMED_OUT,
    ERROR,
    CANCELLED
}

data class SourceSyncProgress(
    val source: JobSourceType,
    val label: String,
    val phase: SyncPhase = SyncPhase.PENDING,
    val fetchedCount: Int = 0,
    val savedCount: Int = 0,
    val filteredOutCount: Int = 0,
    val message: String? = null
)

data class RefreshProgressState(
    val isRefreshing: Boolean = false,
    val isAiScoringInBackground: Boolean = false,
    val aiStatusMessage: String? = null,
    val sourceProgress: List<SourceSyncProgress> = emptyList(),
    val summaryMessage: String? = null
)

data class TailoredApplication(
    val jobId: String,
    val tailoredSummary: String,
    val reorderedSkills: List<String>,
    val tailoredBullets: List<String>,
    val changeLog: List<String>,
    val coverLetter: String,
    val referralMessage: String,
    val hiringManagerEmail: String,
    val isApproved: Boolean = false,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

data class CompanyBoardConfig(
    val ats: JobSourceType,
    val slug: String,
    val displayName: String,
    val enabled: Boolean = true
)
