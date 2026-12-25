package com.jobmatch.app.data.local

import com.jobmatch.app.data.local.entity.ActionTaskEntity
import com.jobmatch.app.data.local.entity.AnswerBankEntity
import com.jobmatch.app.data.local.entity.JobEntity
import com.jobmatch.app.data.local.entity.ProfileEntity
import com.jobmatch.app.data.local.entity.RunLogEntity
import com.jobmatch.app.data.local.entity.TailoredApplicationEntity
import com.jobmatch.app.data.local.entity.TrackerEntity
import com.jobmatch.app.domain.model.ActionTask
import com.jobmatch.app.domain.model.ActionTaskType
import com.jobmatch.app.domain.model.AnswerBankEntry
import com.jobmatch.app.domain.model.EducationItem
import com.jobmatch.app.domain.model.ExperienceItem
import com.jobmatch.app.domain.model.JobPosting
import com.jobmatch.app.domain.model.JobSourceType
import com.jobmatch.app.domain.model.MetricScore
import com.jobmatch.app.domain.model.RunLogEntry
import com.jobmatch.app.domain.model.ScoreBand
import com.jobmatch.app.domain.model.TailoredApplication
import com.jobmatch.app.domain.model.TrackerStatus
import com.jobmatch.app.domain.model.UserProfile
import com.jobmatch.app.domain.model.WorkMode
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object EntityMappers {

    fun ProfileEntity.toDomain(json: Json): UserProfile = UserProfile(
        id = id,
        fullName = fullName,
        email = email,
        phone = phone,
        location = location,
        links = decodeList(json, linksJson),
        summary = summary,
        targetRoles = decodeList(json, targetRolesJson),
        skills = decodeList(json, skillsJson),
        titles = decodeList(json, titlesJson),
        yearsOfExperience = yearsOfExperience,
        preferredLocations = decodeList(json, preferredLocationsJson),
        preferredWorkModes = decodeList<String>(json, preferredWorkModesJson)
            .mapNotNull { runCatching { WorkMode.valueOf(it) }.getOrNull() }
            .toSet()
            .ifEmpty { setOf(WorkMode.REMOTE, WorkMode.HYBRID, WorkMode.ONSITE) },
        minMatchScore = minMatchScore,
        experiences = decodeList(json, experiencesJson),
        education = decodeList(json, educationJson),
        rawResumeText = rawResumeText,
        updatedAtEpochMs = updatedAtEpochMs
    )

    fun UserProfile.toEntity(json: Json): ProfileEntity = ProfileEntity(
        id = id,
        fullName = fullName,
        email = email,
        phone = phone,
        location = location,
        linksJson = json.encodeToString(links),
        summary = summary,
        targetRolesJson = json.encodeToString(targetRoles),
        skillsJson = json.encodeToString(skills),
        titlesJson = json.encodeToString(titles),
        yearsOfExperience = yearsOfExperience,
        preferredLocationsJson = json.encodeToString(preferredLocations),
        preferredWorkModesJson = json.encodeToString(preferredWorkModes.map { it.name }),
        minMatchScore = minMatchScore,
        experiencesJson = json.encodeToString(experiences),
        educationJson = json.encodeToString(education),
        rawResumeText = rawResumeText,
        updatedAtEpochMs = updatedAtEpochMs
    )

    fun JobEntity.toDomain(json: Json, tracker: TrackerEntity? = null): JobPosting = JobPosting(
        id = id,
        externalId = externalId,
        source = runCatching { JobSourceType.valueOf(source) }.getOrDefault(JobSourceType.DEMO),
        sourceAttribution = sourceAttribution,
        sourceUrl = sourceUrl,
        applyUrl = applyUrl,
        title = title,
        company = company,
        location = location,
        workMode = runCatching { WorkMode.valueOf(workMode) }.getOrDefault(WorkMode.UNSPECIFIED),
        description = description,
        isSnippetOnly = isSnippetOnly,
        postedAtEpochMs = postedAtEpochMs,
        fetchedAtEpochMs = fetchedAtEpochMs,
        salaryText = salaryText,
        requiredSkills = decodeList(json, requiredSkillsJson),
        preferredSkills = decodeList(json, preferredSkillsJson),
        matchedSkills = decodeList(json, matchedSkillsJson),
        missingSkills = decodeList(json, missingSkillsJson),
        matchScore = matchScore,
        scoreBand = runCatching { ScoreBand.valueOf(scoreBand) }.getOrDefault(ScoreBand.fromScore(matchScore)),
        isBasicScore = isBasicScore,
        isLowConfidence = isLowConfidence,
        metricScores = decodeList(json, metricScoresJson),
        explanation = explanation,
        improvementTips = decodeList(json, improvementTipsJson),
        experienceYearsRequired = experienceYearsRequired,
        isNewToday = isNewToday,
        trackerStatus = tracker?.let { runCatching { TrackerStatus.valueOf(it.status) }.getOrNull() },
        trackerNotes = tracker?.notes.orEmpty()
    )

    fun JobPosting.toEntity(json: Json, dedupKey: String): JobEntity = JobEntity(
        id = id,
        externalId = externalId,
        dedupKey = dedupKey,
        source = source.name,
        sourceAttribution = sourceAttribution,
        sourceUrl = sourceUrl,
        applyUrl = applyUrl,
        title = title,
        company = company,
        location = location,
        workMode = workMode.name,
        description = description,
        isSnippetOnly = isSnippetOnly,
        postedAtEpochMs = postedAtEpochMs,
        fetchedAtEpochMs = fetchedAtEpochMs,
        salaryText = salaryText,
        requiredSkillsJson = json.encodeToString(requiredSkills),
        preferredSkillsJson = json.encodeToString(preferredSkills),
        matchedSkillsJson = json.encodeToString(matchedSkills),
        missingSkillsJson = json.encodeToString(missingSkills),
        matchScore = matchScore,
        scoreBand = scoreBand.name,
        isBasicScore = isBasicScore,
        isLowConfidence = isLowConfidence,
        metricScoresJson = json.encodeToString(metricScores),
        explanation = explanation,
        improvementTipsJson = json.encodeToString(improvementTips),
        experienceYearsRequired = experienceYearsRequired,
        isNewToday = isNewToday
    )

    fun AnswerBankEntity.toDomain(): AnswerBankEntry = AnswerBankEntry(
        id = id,
        questionKey = questionKey,
        label = label,
        answer = answer,
        updatedAtEpochMs = updatedAtEpochMs
    )

    fun AnswerBankEntry.toEntity(): AnswerBankEntity = AnswerBankEntity(
        id = id,
        questionKey = questionKey,
        label = label,
        answer = answer,
        updatedAtEpochMs = updatedAtEpochMs
    )

    fun ActionTaskEntity.toDomain(): ActionTask = ActionTask(
        id = id,
        title = title,
        subtitle = subtitle,
        type = runCatching { ActionTaskType.valueOf(type) }.getOrDefault(ActionTaskType.GENERAL),
        relatedJobId = relatedJobId,
        isCompleted = isCompleted,
        createdAtEpochMs = createdAtEpochMs
    )

    fun ActionTask.toEntity(): ActionTaskEntity = ActionTaskEntity(
        id = id,
        title = title,
        subtitle = subtitle,
        type = type.name,
        relatedJobId = relatedJobId,
        isCompleted = isCompleted,
        createdAtEpochMs = createdAtEpochMs
    )

    fun RunLogEntity.toDomain(): RunLogEntry = RunLogEntry(
        id = id,
        timestampEpochMs = timestampEpochMs,
        sourceName = sourceName,
        fetchedCount = fetchedCount,
        newSavedCount = newSavedCount,
        filteredOutCount = filteredOutCount,
        status = status,
        errorMessage = errorMessage
    )

    fun TailoredApplicationEntity.toDomain(json: Json): TailoredApplication = TailoredApplication(
        jobId = jobId,
        tailoredSummary = tailoredSummary,
        reorderedSkills = decodeList(json, reorderedSkillsJson),
        tailoredBullets = decodeList(json, tailoredBulletsJson),
        changeLog = decodeList(json, changeLogJson),
        coverLetter = coverLetter,
        referralMessage = referralMessage,
        hiringManagerEmail = hiringManagerEmail,
        isApproved = isApproved,
        createdAtEpochMs = createdAtEpochMs
    )

    fun TailoredApplication.toEntity(json: Json): TailoredApplicationEntity = TailoredApplicationEntity(
        jobId = jobId,
        tailoredSummary = tailoredSummary,
        reorderedSkillsJson = json.encodeToString(reorderedSkills),
        tailoredBulletsJson = json.encodeToString(tailoredBullets),
        changeLogJson = json.encodeToString(changeLog),
        coverLetter = coverLetter,
        referralMessage = referralMessage,
        hiringManagerEmail = hiringManagerEmail,
        isApproved = isApproved,
        createdAtEpochMs = createdAtEpochMs
    )

    private inline fun <reified T> decodeList(json: Json, raw: String): List<T> {
        if (raw.isBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<T>>(raw) }.getOrDefault(emptyList())
    }
}
