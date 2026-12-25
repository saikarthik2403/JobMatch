package com.jobmatch.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.jobmatch.app.core.util.HtmlUtils
import com.jobmatch.app.core.util.JsonStreamingReader
import com.jobmatch.app.data.demo.DemoDataProvider
import com.jobmatch.app.data.local.EntityMappers.toDomain
import com.jobmatch.app.data.local.EntityMappers.toEntity
import com.jobmatch.app.data.local.JobMatchDatabase
import com.jobmatch.app.data.remote.greenhouse.GreenhouseJobDto
import com.jobmatch.app.domain.dedup.JobDeduplicator
import com.jobmatch.app.domain.model.JobPosting
import com.jobmatch.app.domain.model.JobSourceType
import com.jobmatch.app.domain.model.WorkMode
import com.jobmatch.app.domain.scoring.LocalJobExtractor
import com.jobmatch.app.domain.scoring.MatchScorer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets

@RunWith(RobolectricTestRunner::class)
class LargeDatasetPerformanceTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
        explicitNulls = false
    }

    @Test
    fun `processes 3000 large HTML jobs off main thread with deduplication scoring and Room persistence`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, JobMatchDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        try {
            val profile = DemoDataProvider.sampleProfile()
            val htmlParagraph = buildString {
                repeat(45) { idx ->
                    append("<p>Requirement block $idx: Build scalable Kotlin, Jetpack Compose, Android, Coroutines, Flow, Room, Retrofit, and Hilt modules. ")
                    append("Nice to have: GraphQL, CI/CD, and performance tuning on distributed mobile apps.</p>")
                }
            } // ~6 KB HTML per record

            val count = 3_000
            val now = System.currentTimeMillis()
            val startMs = System.currentTimeMillis()

            val (dedupedCount, savedCount) = withContext(Dispatchers.Default) {
                val generated = ArrayList<JobPosting>(count)
                for (i in 0 until count) {
                    val plain = HtmlUtils.htmlToPlainText(htmlParagraph)
                    // Introduce 500 duplicates by reusing title/company/location on i >= 2500
                    val group = i % 2500
                    generated.add(
                        JobPosting(
                            id = "stress_$i",
                            externalId = "ext_$i",
                            source = JobSourceType.GREENHOUSE,
                            sourceAttribution = "Greenhouse (Company ${group % 20})",
                            sourceUrl = "https://boards.greenhouse.io/c$group/jobs/$i",
                            applyUrl = "https://boards.greenhouse.io/c$group/jobs/$i",
                            title = "Senior Android Engineer #$group",
                            company = "Company ${group % 20}",
                            location = if (group % 2 == 0) "Bengaluru, India" else "Remote",
                            workMode = if (group % 2 == 0) WorkMode.HYBRID else WorkMode.REMOTE,
                            description = if (i >= 2500) "$plain Extra detail for longer description." else plain,
                            isSnippetOnly = false,
                            postedAtEpochMs = now - (i * 1000L),
                            fetchedAtEpochMs = now
                        )
                    )
                }

                val deduped = JobDeduplicator.deduplicate(generated)
                val scoredEntities = deduped.map { job ->
                    val facts = LocalJobExtractor.extract(job)
                    val scored = MatchScorer.score(job, facts, profile, isBasicScore = true)
                    scored.toEntity(json, JobDeduplicator.buildDedupKey(scored))
                }

                withContext(Dispatchers.IO) {
                    db.jobDao().upsertAll(scoredEntities)
                }
                val loaded = withContext(Dispatchers.IO) {
                    db.jobDao().getAllJobsOnce().map { it.toDomain(json) }
                }
                deduped.size to loaded.size
            }

            val elapsedMs = System.currentTimeMillis() - startMs
            assertEquals(2_500, dedupedCount)
            assertEquals(2_500, savedCount)
            assertTrue("Expected 3000 large jobs to complete quickly off-main, took ${elapsedMs}ms", elapsedMs < 30_000L)
        } finally {
            db.close()
        }
    }

    @Test
    fun `streaming reader stops early at maxItems on 2000 item Greenhouse payload`() {
        val count = 2_000
        val payload = buildString {
            append("""{"meta":{"total":$count},"jobs":[""")
            for (i in 0 until count) {
                if (i > 0) append(',')
                append(
                    """{"id":${10000 + i},"title":"Android Engineer $i","company_name":"TestCo","location":{"name":"Bengaluru"},"absolute_url":"https://example.com/$i","content":"&lt;p&gt;Kotlin Jetpack Compose&lt;/p&gt;"}"""
                )
            }
            append("]}")
        }

        val stream = ByteArrayInputStream(payload.toByteArray(StandardCharsets.UTF_8))
        val parsed = mutableListOf<GreenhouseJobDto>()
        val decodedCount = JsonStreamingReader.streamArrayField(
            inputStream = stream,
            arrayKey = "jobs",
            maxItems = 25,
            json = json,
            deserializer = GreenhouseJobDto.serializer()
        ) { dto ->
            parsed.add(dto)
        }

        assertEquals(25, decodedCount)
        assertEquals(25, parsed.size)
        assertEquals(10000L, parsed.first().id)
        assertEquals("Android Engineer 24", parsed.last().title)
    }
}
