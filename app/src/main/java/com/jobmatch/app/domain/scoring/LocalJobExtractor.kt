package com.jobmatch.app.domain.scoring

import com.jobmatch.app.core.util.SkillNormalizer
import com.jobmatch.app.domain.model.JobPosting
import com.jobmatch.app.domain.model.UserProfile
import com.jobmatch.app.domain.model.WorkMode

data class ExtractedJobFacts(
    val requiredSkills: List<String>,
    val preferredSkills: List<String>,
    val normalizedTitle: String,
    val locationText: String,
    val workMode: WorkMode,
    val experienceYearsRequired: Int?
)

object LocalJobExtractor {

    private val preferredHeaderRegex = Regex("(?i)\\b(?:preferred|nice to have|bonus|good to have|plus)\\b")
    private val requiredHeaderRegex = Regex("(?i)\\b(?:required|must have|requirements|qualifications|minimum|what you bring)\\b")
    private val yearsRegex = Regex("(?i)(\\d{1,2})\\s*\\+?\\s*(?:years|yrs)\\s*(?:of)?\\s*(?:experience|exp)?")

    fun extract(job: JobPosting): ExtractedJobFacts {
        val required = linkedSetOf<String>()
        val preferred = linkedSetOf<String>()

        // Include pre-tagged skills from sources like Remotive / Arbeitnow as required baseline
        job.requiredSkills.forEach { tag ->
            val trimmed = tag.trim()
            if (trimmed.isNotBlank() && required.none { SkillNormalizer.areEquivalent(it, trimmed) }) {
                required.add(trimmed)
            }
        }
        job.preferredSkills.forEach { tag ->
            val trimmed = tag.trim()
            if (trimmed.isNotBlank() && preferred.none { SkillNormalizer.areEquivalent(it, trimmed) }) {
                preferred.add(trimmed)
            }
        }

        val lines = job.description.lines()
        var inPreferredSection = false
        var inRequiredSection = false

        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            when {
                preferredHeaderRegex.containsMatchIn(trimmed) && trimmed.length < 70 -> {
                    inPreferredSection = true
                    inRequiredSection = false
                }
                requiredHeaderRegex.containsMatchIn(trimmed) && trimmed.length < 70 -> {
                    inRequiredSection = true
                    inPreferredSection = false
                }
            }

            val lineSkills = findKnownSkillsInText(trimmed)
            for (skill in lineSkills) {
                if (inPreferredSection && !inRequiredSection) {
                    if (required.none { SkillNormalizer.areEquivalent(it, skill) } &&
                        preferred.none { SkillNormalizer.areEquivalent(it, skill) }
                    ) {
                        preferred.add(skill)
                    }
                } else {
                    if (required.none { SkillNormalizer.areEquivalent(it, skill) }) {
                        required.add(skill)
                    }
                }
            }
        }

        // Also scan job title for explicit skills
        findKnownSkillsInText(job.title).forEach { skill ->
            if (required.none { SkillNormalizer.areEquivalent(it, skill) }) {
                required.add(skill)
            }
        }

        val expYears = yearsRegex.find(job.description)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val combined = "${job.title} ${job.location} ${job.description}".lowercase()
        val detectedMode = if (job.workMode != WorkMode.UNSPECIFIED) {
            job.workMode
        } else {
            when {
                combined.contains("remote") -> WorkMode.REMOTE
                combined.contains("hybrid") -> WorkMode.HYBRID
                combined.contains("on-site") || combined.contains("onsite") || combined.contains("in-office") -> WorkMode.ONSITE
                else -> WorkMode.UNSPECIFIED
            }
        }

        return ExtractedJobFacts(
            requiredSkills = required.toList(),
            preferredSkills = preferred.toList(),
            normalizedTitle = job.title.trim(),
            locationText = job.location.trim(),
            workMode = detectedMode,
            experienceYearsRequired = expYears ?: job.experienceYearsRequired
        )
    }

    fun findKnownSkillsInText(text: String): List<String> {
        val found = mutableListOf<String>()
        for (skill in SkillNormalizer.knownSkillDisplayNames()) {
            val escaped = Regex.escape(skill)
            if (Regex("(?i)(?:^|[^A-Za-z0-9])$escaped(?:$|[^A-Za-z0-9])").containsMatchIn(text)) {
                found.add(skill)
            }
        }
        // Check common short synonyms explicitly (e.g. JS, TS, K8s)
        val extraTokens = mapOf(
            "js" to "JavaScript",
            "ts" to "TypeScript",
            "k8s" to "Kubernetes",
            "golang" to "Go",
            "reactjs" to "React",
            "nodejs" to "Node.js",
            "nextjs" to "Next.js",
            "dagger" to "Hilt"
        )
        for ((alias, canonical) in extraTokens) {
            if (Regex("(?i)(?:^|[^A-Za-z0-9])$alias(?:$|[^A-Za-z0-9])").containsMatchIn(text)) {
                if (found.none { SkillNormalizer.areEquivalent(it, canonical) }) {
                    found.add(canonical)
                }
            }
        }
        return found
    }

    /**
     * Fast local pre-filter score used to pick the top 30 new jobs for Gemini extraction.
     */
    fun preFilterOverlapScore(job: JobPosting, profile: UserProfile): Int {
        val facts = extract(job)
        val userSkills = profile.skills.map { SkillNormalizer.normalize(it) }.toSet()
        val skillHits = facts.requiredSkills.count { userSkills.contains(SkillNormalizer.normalize(it)) }
        val titleHits = profile.targetRoles.count { role ->
            role.lowercase().split(Regex("\\s+")).any { word ->
                word.length > 2 && job.title.contains(word, ignoreCase = true)
            }
        }
        return skillHits * 10 + titleHits * 15
    }
}
