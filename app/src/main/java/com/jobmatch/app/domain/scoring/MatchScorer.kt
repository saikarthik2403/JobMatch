package com.jobmatch.app.domain.scoring

import com.jobmatch.app.core.util.SkillNormalizer
import com.jobmatch.app.domain.model.JobPosting
import com.jobmatch.app.domain.model.MetricScore
import com.jobmatch.app.domain.model.ScoreBand
import com.jobmatch.app.domain.model.UserProfile
import com.jobmatch.app.domain.model.WorkMode
import kotlin.math.roundToInt

object MatchScorer {

    private const val WEIGHT_REQUIRED_SKILLS = 40
    private const val WEIGHT_PREFERRED_SKILLS = 10
    private const val WEIGHT_TITLE = 30
    private const val WEIGHT_LOCATION = 20

    private val indiaCities = setOf(
        "india", "bengaluru", "bangalore", "mumbai", "hyderabad", "pune",
        "chennai", "gurugram", "gurgaon", "noida", "delhi", "new delhi",
        "kolkata", "ahmedabad", "kochi", "jaipur", "indore", "chandigarh"
    )

    private val titleStopWords = setOf(
        "and", "or", "the", "of", "for", "in", "at", "with", "to", "a", "an",
        "i", "ii", "iii", "iv", "sde", "eng"
    )

    /**
     * Deterministically scores a job against a user profile from extracted facts.
     * Experience, work mode, and posting date are filters, never part of the score.
     * When a metric has no information in the posting, its weight is shared proportionally
     * among stated metrics and it is marked "Not stated".
     */
    fun score(
        job: JobPosting,
        facts: ExtractedJobFacts,
        profile: UserProfile,
        isBasicScore: Boolean,
        aiExplanation: String? = null,
        aiTips: List<String> = emptyList()
    ): JobPosting {
        val userSkillSet = (profile.skills + extractResumeSkillFallback(profile))
            .map { SkillNormalizer.normalize(it) }
            .filter { it.isNotBlank() }
            .toSet()

        // 1. Required skills (40)
        val reqSkills = facts.requiredSkills.distinctBy { SkillNormalizer.normalize(it) }
        val reqMatched = reqSkills.filter { userSkillSet.contains(SkillNormalizer.normalize(it)) }
        val reqMissing = reqSkills.filter { !userSkillSet.contains(SkillNormalizer.normalize(it)) }
        val reqStated = reqSkills.isNotEmpty()
        val reqScore = if (reqStated) ((reqMatched.size * 100.0) / reqSkills.size).roundToInt().coerceIn(0, 100) else null

        // 2. Preferred skills (10)
        val prefSkills = facts.preferredSkills.distinctBy { SkillNormalizer.normalize(it) }
        val prefMatched = prefSkills.filter { userSkillSet.contains(SkillNormalizer.normalize(it)) }
        val prefMissing = prefSkills.filter { !userSkillSet.contains(SkillNormalizer.normalize(it)) }
        val prefStated = prefSkills.isNotEmpty()
        val prefScore = if (prefStated) ((prefMatched.size * 100.0) / prefSkills.size).roundToInt().coerceIn(0, 100) else null

        // 3. Job title similarity (30)
        val titleText = facts.normalizedTitle.ifBlank { job.title }.trim()
        val titleStated = titleText.isNotBlank()
        val titleScore = if (titleStated) computeTitleSimilarity(titleText, profile) else null

        // 4. Location (20)
        val locText = facts.locationText.ifBlank { job.location }.trim()
        val locStated = locText.isNotBlank() &&
            !locText.equals("not specified", ignoreCase = true) &&
            !locText.equals("unknown", ignoreCase = true)
        val locScore = if (locStated) computeLocationScore(locText, facts.workMode, profile) else null

        val rawMetrics = listOf(
            Triple("Required skills", WEIGHT_REQUIRED_SKILLS, reqScore to if (reqStated) "${reqMatched.size}/${reqSkills.size} required skills matched" else "Not stated"),
            Triple("Preferred skills", WEIGHT_PREFERRED_SKILLS, prefScore to if (prefStated) "${prefMatched.size}/${prefSkills.size} preferred skills matched" else "Not stated"),
            Triple("Job title similarity", WEIGHT_TITLE, titleScore to if (titleStated) "Compared against target roles" else "Not stated"),
            Triple("Location", WEIGHT_LOCATION, locScore to if (locStated) locText else "Not stated")
        )

        val statedWeightSum = rawMetrics.sumOf { (_, baseW, pair) -> if (pair.first != null) baseW else 0 }
        val finalMetrics = mutableListOf<MetricScore>()
        var weightedTotal = 0.0
        var assignedWeightSum = 0

        val lastStatedIndex = rawMetrics.indexOfLast { it.third.first != null }

        rawMetrics.forEachIndexed { idx, (name, baseW, pair) ->
            val metricVal = pair.first
            val note = pair.second
            if (metricVal == null || statedWeightSum == 0) {
                finalMetrics.add(MetricScore(name = name, score = null, effectiveWeight = 0, stated = false, note = "Not stated"))
            } else {
                val effWeight = if (idx == lastStatedIndex) {
                    100 - assignedWeightSum
                } else {
                    ((baseW.toDouble() / statedWeightSum.toDouble()) * 100.0).roundToInt()
                }
                assignedWeightSum += effWeight
                weightedTotal += metricVal * (effWeight / 100.0)
                finalMetrics.add(MetricScore(name = name, score = metricVal, effectiveWeight = effWeight, stated = true, note = note))
            }
        }

        val totalScore = if (statedWeightSum == 0) 0 else weightedTotal.roundToInt().coerceIn(0, 100)
        val band = ScoreBand.fromScore(totalScore)
        val allMatched = (reqMatched + prefMatched).distinctBy { SkillNormalizer.normalize(it) }
        val allMissing = (reqMissing + prefMissing).distinctBy { SkillNormalizer.normalize(it) }

        val explanation = aiExplanation?.takeIf { it.isNotBlank() }
            ?: buildExplanation(totalScore, isBasicScore, job.isSnippetOnly, reqMatched.size, reqSkills.size, locStated, locText)
        val tips = if (aiTips.isNotEmpty()) aiTips else buildTips(reqMissing, job.isSnippetOnly, facts.experienceYearsRequired, profile)

        return job.copy(
            requiredSkills = reqSkills,
            preferredSkills = prefSkills,
            matchedSkills = allMatched,
            missingSkills = allMissing,
            matchScore = totalScore,
            scoreBand = band,
            isBasicScore = isBasicScore,
            isLowConfidence = job.isSnippetOnly,
            metricScores = finalMetrics,
            explanation = explanation,
            improvementTips = tips,
            workMode = facts.workMode,
            experienceYearsRequired = facts.experienceYearsRequired
        )
    }

    private fun extractResumeSkillFallback(profile: UserProfile): List<String> =
        if (profile.skills.isNotEmpty()) emptyList()
        else LocalJobExtractor.findKnownSkillsInText(profile.rawResumeText)

    private fun computeTitleSimilarity(jobTitle: String, profile: UserProfile): Int {
        val candidates = (profile.targetRoles + profile.titles).filter { it.isNotBlank() }
        if (candidates.isEmpty()) return 50

        val jobTokens = tokenizeTitle(jobTitle)
        if (jobTokens.isEmpty()) return 50

        var best = 0
        for (target in candidates) {
            if (jobTitle.equals(target, ignoreCase = true)) return 100
            if (jobTitle.contains(target, ignoreCase = true) || target.contains(jobTitle, ignoreCase = true)) {
                best = maxOf(best, 90)
                continue
            }
            val targetTokens = tokenizeTitle(target)
            if (targetTokens.isEmpty()) continue
            val intersection = jobTokens.intersect(targetTokens).size
            val union = jobTokens.union(targetTokens).size
            val jaccard = if (union > 0) (intersection.toDouble() / union.toDouble()) else 0.0
            val coverage = intersection.toDouble() / targetTokens.size.toDouble()
            val candidateScore = ((jaccard * 0.5 + coverage * 0.5) * 100.0).roundToInt().coerceIn(0, 100)
            best = maxOf(best, candidateScore)
        }
        return best
    }

    private fun tokenizeTitle(title: String): Set<String> = title
        .lowercase()
        .replace(Regex("[^a-z0-9]+"), " ")
        .split(" ")
        .map { it.trim() }
        .filter { it.length > 1 && it !in titleStopWords }
        .toSet()

    private fun computeLocationScore(jobLocation: String, workMode: WorkMode, profile: UserProfile): Int {
        val prefs = profile.preferredLocations.filter { it.isNotBlank() }.ifEmpty { listOf("India") }
        val locLower = jobLocation.lowercase()

        // Exact or substring match with any preferred location
        for (pref in prefs) {
            val p = pref.trim().lowercase()
            if (locLower.contains(p)) return 100
        }

        // If user wants India and job lists a major Indian city
        val wantsIndia = prefs.any { it.trim().lowercase() in indiaCities }
        val jobInIndia = indiaCities.any { city -> Regex("\\b$city\\b").containsMatchIn(locLower) }
        if (wantsIndia && jobInIndia) {
            return 85
        }

        // Worldwide / APAC / EMEA remote checks
        val wantsRemote = prefs.any { it.equals("Remote", ignoreCase = true) } ||
            profile.preferredWorkModes.contains(WorkMode.REMOTE)
        if (workMode == WorkMode.REMOTE || locLower.contains("remote") || locLower.contains("anywhere")) {
            return when {
                locLower.contains("worldwide") || locLower.contains("global") || locLower.contains("anywhere") -> 100
                locLower.contains("apac") && wantsIndia -> 90
                wantsRemote && (locLower.contains("us") || locLower.contains("europe") || locLower.contains("emea")) -> 45
                wantsRemote -> 80
                else -> 50
            }
        }

        return 15
    }

    private fun buildExplanation(
        totalScore: Int,
        isBasicScore: Boolean,
        isSnippetOnly: Boolean,
        matchedCount: Int,
        totalRequired: Int,
        locStated: Boolean,
        locText: String
    ): String {
        val prefix = buildString {
            if (isBasicScore) append("Basic score: ")
            if (isSnippetOnly) append("Low confidence (snippet-only posting). ")
        }
        val skillPart = if (totalRequired > 0) {
            "Matched $matchedCount of $totalRequired required skills"
        } else {
            "Required skills not explicitly listed"
        }
        val locPart = if (locStated) "location: $locText" else "location not stated"
        return "$prefix$skillPart; $locPart (overall $totalScore/100)."
    }

    private fun buildTips(
        missingRequired: List<String>,
        isSnippetOnly: Boolean,
        expRequired: Int?,
        profile: UserProfile
    ): List<String> {
        val tips = mutableListOf<String>()
        if (missingRequired.isNotEmpty()) {
            tips.add("Consider addressing missing skills if you have related experience: ${missingRequired.take(4).joinToString(", ")}.")
        }
        if (expRequired != null && profile.yearsOfExperience < expRequired) {
            tips.add("Posting mentions $expRequired+ years experience (your profile lists ${profile.yearsOfExperience} yrs).")
        }
        if (isSnippetOnly) {
            tips.add("Open the original posting to read the full requirements before tailoring your resume.")
        }
        return tips
    }
}
