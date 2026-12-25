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

        val requiredBuffer = StringBuilder(minOf(job.description.length, 4096))
        val preferredBuffer = StringBuilder(512)
        var inPreferredSection = false
        var inRequiredSection = false

        for (line in job.description.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            if (trimmed.length < 70) {
                when {
                    preferredHeaderRegex.containsMatchIn(trimmed) -> {
                        inPreferredSection = true
                        inRequiredSection = false
                    }
                    requiredHeaderRegex.containsMatchIn(trimmed) -> {
                        inRequiredSection = true
                        inPreferredSection = false
                    }
                }
            }
            if (inPreferredSection && !inRequiredSection) {
                preferredBuffer.append(trimmed).append('\n')
            } else {
                requiredBuffer.append(trimmed).append('\n')
            }
        }

        if (requiredBuffer.isNotEmpty()) {
            for (skill in findKnownSkillsInText(requiredBuffer.toString())) {
                if (required.none { SkillNormalizer.areEquivalent(it, skill) }) {
                    required.add(skill)
                }
            }
        }
        if (preferredBuffer.isNotEmpty()) {
            for (skill in findKnownSkillsInText(preferredBuffer.toString())) {
                if (required.none { SkillNormalizer.areEquivalent(it, skill) } &&
                    preferred.none { SkillNormalizer.areEquivalent(it, skill) }
                ) {
                    preferred.add(skill)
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

    private val aliasToCanonical: Map<String, String> = mapOf(
        "js" to "JavaScript",
        "ts" to "TypeScript",
        "k8s" to "Kubernetes",
        "golang" to "Go",
        "reactjs" to "React",
        "nodejs" to "Node.js",
        "nextjs" to "Next.js",
        "dagger" to "Hilt"
    )

    private val canonicalByLower: Map<String, String> = buildMap {
        SkillNormalizer.knownSkillDisplayNames().forEach { skill ->
            put(skill.lowercase(), skill)
        }
        aliasToCanonical.forEach { (alias, canonical) ->
            put(alias.lowercase(), canonical)
        }
    }

    private val combinedSkillRegex: Regex = run {
        val alternation = canonicalByLower.keys
            .sortedByDescending { it.length }
            .joinToString("|") { Regex.escape(it) }
        Regex("(?i)(?<![A-Za-z0-9])(?:$alternation)(?![A-Za-z0-9])")
    }

    fun findKnownSkillsInText(text: String): List<String> {
        if (text.isBlank()) return emptyList()
        val seenNormalized = HashSet<String>()
        val found = mutableListOf<String>()
        for (match in combinedSkillRegex.findAll(text)) {
            val canonical = canonicalByLower[match.value.lowercase()] ?: continue
            val norm = SkillNormalizer.normalize(canonical)
            if (seenNormalized.add(norm)) {
                found.add(canonical)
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
