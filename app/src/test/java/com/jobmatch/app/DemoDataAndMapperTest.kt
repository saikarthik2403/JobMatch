package com.jobmatch.app

import com.jobmatch.app.core.security.KeystoreCrypto
import com.jobmatch.app.data.demo.DemoDataProvider
import com.jobmatch.app.data.local.EntityMappers.toDomain
import com.jobmatch.app.data.local.EntityMappers.toEntity
import com.jobmatch.app.domain.model.ScoreBand
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DemoDataAndMapperTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    @Test
    fun `demo data contains strong good weak and low confidence jobs`() {
        val jobs = DemoDataProvider.sampleJobs(1_700_000_000_000L)
        assertTrue(jobs.any { it.scoreBand == ScoreBand.STRONG })
        assertTrue(jobs.any { it.scoreBand == ScoreBand.GOOD })
        assertTrue(jobs.any { it.scoreBand == ScoreBand.WEAK })
        assertTrue(jobs.any { it.isLowConfidence })
    }

    @Test
    fun `entity roundtrip preserves profile and job fields`() {
        val profile = DemoDataProvider.sampleProfile(1_700_000_000_000L)
        val restoredProfile = profile.toEntity(json).toDomain(json)
        assertEquals(profile.fullName, restoredProfile.fullName)
        assertEquals(profile.skills, restoredProfile.skills)
        assertEquals(profile.preferredWorkModes, restoredProfile.preferredWorkModes)

        val job = DemoDataProvider.sampleJobs(1_700_000_000_000L).first()
        val restoredJob = job.toEntity(json, "dedup").toDomain(json)
        assertEquals(job.id, restoredJob.id)
        assertEquals(job.matchScore, restoredJob.matchScore)
        assertEquals(job.metricScores, restoredJob.metricScores)
    }

    @Test
    fun `keystore crypto fallback encrypts and decrypts cleanly in JVM test`() {
        val crypto = KeystoreCrypto()
        val secret = "AIzaSyExampleTestKey12345"
        val encrypted = crypto.encrypt(secret)
        assertTrue(encrypted != secret)
        assertEquals(secret, crypto.decrypt(encrypted))
    }
}
