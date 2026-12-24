package com.jobmatch.app

import com.jobmatch.app.domain.model.JobPosting
import com.jobmatch.app.domain.model.JobSourceType
import com.jobmatch.app.domain.model.ScoreBand
import com.jobmatch.app.domain.model.UserProfile
import com.jobmatch.app.domain.model.WorkMode
import com.jobmatch.app.domain.scoring.ExtractedJobFacts
import com.jobmatch.app.domain.scoring.LocalJobExtractor
import com.jobmatch.app.domain.scoring.MatchScorer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoringEngineTest {

    private val profile = UserProfile(
        fullName = "Test User",
        targetRoles = listOf("Senior Android Engineer", "Kotlin Engineer"),
        skills = listOf("Kotlin", "Jetpack Compose", "JS", "Kubernetes", "Room"),
        yearsOfExperience = 4,
        preferredLocations = listOf("Bengaluru", "India", "Remote"),
        preferredWorkModes = setOf(WorkMode.REMOTE, WorkMode.HYBRID)
    )

    private fun baseJob(
        title: String = "Senior Android Engineer",
        location: String = "Bengaluru, India",
        desc: String = "Required: Kotlin, Jetpack Compose, JavaScript, k8s. Preferred: GraphQL.",
        isSnippet: Boolean = false
    ) = JobPosting(
        id = "j1",
        externalId = "1",
        source = JobSourceType.GREENHOUSE,
        sourceAttribution = "Greenhouse",
        sourceUrl = "https://example.com",
        applyUrl = "https://example.com",
        title = title,
        company = "Acme",
        location = location,
        workMode = WorkMode.HYBRID,
        description = desc,
        isSnippetOnly = isSnippet,
        postedAtEpochMs = 1_000_000L,
        fetchedAtEpochMs = 1_000_000L
    )

    @Test
    fun `match scorer is deterministic and handles synonyms`() {
        val job = baseJob()
        val facts = ExtractedJobFacts(
            requiredSkills = listOf("Kotlin", "Jetpack Compose", "JavaScript", "Kubernetes"),
            preferredSkills = listOf("Room", "GraphQL"),
            normalizedTitle = "Senior Android Engineer",
            locationText = "Bengaluru, India",
            workMode = WorkMode.HYBRID,
            experienceYearsRequired = 3
        )

        val first = MatchScorer.score(job, facts, profile, isBasicScore = false)
        val second = MatchScorer.score(job, facts, profile, isBasicScore = false)

        assertEquals(first.matchScore, second.matchScore)
        // Req=100(40) + Pref=50(10) + Title=100(30) + Loc=100(20) => 40 + 5 + 30 + 20 = 95
        assertEquals(95, first.matchScore)
        assertEquals(ScoreBand.STRONG, first.scoreBand)
        assertFalse(first.isBasicScore)
        assertTrue(first.matchedSkills.containsAll(listOf("Kotlin", "JavaScript", "Kubernetes", "Room")))
    }

    @Test
    fun `not stated metrics redistribute weight proportionally to sum to 100`() {
        val job = baseJob(location = "")
        val facts = ExtractedJobFacts(
            requiredSkills = listOf("Kotlin", "Jetpack Compose"),
            preferredSkills = emptyList(),
            normalizedTitle = "Senior Android Engineer",
            locationText = "",
            workMode = WorkMode.UNSPECIFIED,
            experienceYearsRequired = null
        )

        val scored = MatchScorer.score(job, facts, profile, isBasicScore = true)
        val prefMetric = scored.metricScores.first { it.name == "Preferred skills" }
        val locMetric = scored.metricScores.first { it.name == "Location" }
        assertFalse(prefMetric.stated)
        assertFalse(locMetric.stated)
        assertEquals("Not stated", prefMetric.note)
        assertEquals("Not stated", locMetric.note)

        val totalEffectiveWeight = scored.metricScores.sumOf { it.effectiveWeight }
        assertEquals(100, totalEffectiveWeight)
        assertEquals(100, scored.matchScore)
        assertTrue(scored.isBasicScore)
    }

    @Test
    fun `snippet only posting is marked low confidence`() {
        val job = baseJob(isSnippet = true)
        val facts = LocalJobExtractor.extract(job)
        val scored = MatchScorer.score(job, facts, profile, isBasicScore = true)
        assertTrue(scored.isLowConfidence)
        assertTrue(scored.explanation.contains("Low confidence"))
    }

    @Test
    fun `experience and posting date do not alter match score`() {
        val job1 = baseJob(desc = "Required: Kotlin, Room. 2+ years experience.").copy(postedAtEpochMs = 1_000L)
        val job2 = baseJob(desc = "Required: Kotlin, Room. 10+ years experience.").copy(postedAtEpochMs = 999_999_999L)
        val facts1 = LocalJobExtractor.extract(job1)
        val facts2 = LocalJobExtractor.extract(job2)
        val score1 = MatchScorer.score(job1, facts1, profile, isBasicScore = true).matchScore
        val score2 = MatchScorer.score(job2, facts2, profile, isBasicScore = true).matchScore
        assertEquals(score1, score2)
    }
}
