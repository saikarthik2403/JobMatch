package com.jobmatch.app.data.demo

import com.jobmatch.app.data.local.entity.RunLogEntity
import com.jobmatch.app.data.local.entity.TrackerEntity
import com.jobmatch.app.domain.model.ActionTask
import com.jobmatch.app.domain.model.ActionTaskType
import com.jobmatch.app.domain.model.AnswerBankEntry
import com.jobmatch.app.domain.model.EducationItem
import com.jobmatch.app.domain.model.ExperienceItem
import com.jobmatch.app.domain.model.JobPosting
import com.jobmatch.app.domain.model.JobSourceType
import com.jobmatch.app.domain.model.MetricScore
import com.jobmatch.app.domain.model.ScoreBand
import com.jobmatch.app.domain.model.TrackerStatus
import com.jobmatch.app.domain.model.UserProfile
import com.jobmatch.app.domain.model.WorkMode

object DemoDataProvider {

    fun sampleProfile(now: Long = System.currentTimeMillis()): UserProfile = UserProfile(
        id = 1L,
        fullName = "Aarav Sharma",
        email = "aarav.sharma@example.com",
        phone = "+91 98765 43210",
        location = "Bengaluru, India",
        links = listOf("https://github.com/aaravsharma", "https://linkedin.com/in/aaravsharma"),
        summary = "Android & Kotlin Engineer with 4+ years building offline-first Jetpack Compose apps, REST integrations, and clean MVVM architectures.",
        targetRoles = listOf("Senior Android Engineer", "Kotlin Engineer", "Mobile Engineer"),
        skills = listOf(
            "Kotlin", "Jetpack Compose", "Android", "Coroutines", "Flow",
            "Hilt", "Room", "Retrofit", "OkHttp", "REST APIs", "Git", "Unit Testing"
        ),
        titles = listOf("Android Engineer", "Software Engineer - Mobile"),
        yearsOfExperience = 4,
        preferredLocations = listOf("India", "Bengaluru", "Remote"),
        preferredWorkModes = setOf(WorkMode.REMOTE, WorkMode.HYBRID, WorkMode.ONSITE),
        minMatchScore = 60,
        experiences = listOf(
            ExperienceItem(
                id = "exp_1",
                title = "Android Engineer",
                company = "FinPay Technologies",
                duration = "2023 – Present",
                location = "Bengaluru, India",
                bullets = listOf(
                    "Built Jetpack Compose checkout and UPI flows serving 1.2M monthly active users.",
                    "Migrated legacy SQLite cache to Room with Coroutines and Flow, cutting cold start by 28%.",
                    "Added Retrofit + OkHttp retry policies and unit test suite reaching 82% domain coverage."
                )
            ),
            ExperienceItem(
                id = "exp_2",
                title = "Software Engineer - Mobile",
                company = "ShopSwift India",
                duration = "2021 – 2023",
                location = "Hyderabad, India",
                bullets = listOf(
                    "Implemented Hilt dependency injection and WorkManager background sync across 4 feature modules.",
                    "Collaborated with backend teams on REST API contracts and offline cart persistence."
                )
            )
        ),
        education = listOf(
            EducationItem(
                id = "edu_1",
                degree = "B.Tech in Computer Science",
                institution = "NIT Surathkal",
                year = "2021"
            )
        ),
        rawResumeText = "Aarav Sharma\naav@example.com | +91 98765 43210 | Bengaluru, India\nSkills: Kotlin, Jetpack Compose, Android, Coroutines, Flow, Hilt, Room, Retrofit, OkHttp, REST APIs, Git, Unit Testing",
        updatedAtEpochMs = now
    )

    fun sampleJobs(now: Long = System.currentTimeMillis()): List<JobPosting> {
        val dayMs = 86_400_000L
        return listOf(
            JobPosting(
                id = "demo_1",
                externalId = "demo_gh_groww_1",
                source = JobSourceType.GREENHOUSE,
                sourceAttribution = "Greenhouse (Groww)",
                sourceUrl = "https://boards.greenhouse.io/groww",
                applyUrl = "https://boards.greenhouse.io/groww",
                title = "Senior Android Engineer (Jetpack Compose)",
                company = "Groww",
                location = "Bengaluru, India",
                workMode = WorkMode.HYBRID,
                description = """
                    We are looking for a Senior Android Engineer in Bengaluru to build high-reliability wealth and investing experiences.
                    Required skills: Kotlin, Jetpack Compose, Android, Coroutines, Flow, Hilt, Room, Retrofit.
                    Preferred skills: GraphQL, CI/CD, Performance profiling.
                    Experience: 3+ years building production Android applications.
                """.trimIndent(),
                isSnippetOnly = false,
                postedAtEpochMs = now - 3_600_000L * 4,
                fetchedAtEpochMs = now,
                salaryText = "₹28L – ₹40L / yr",
                requiredSkills = listOf("Kotlin", "Jetpack Compose", "Android", "Coroutines", "Flow", "Hilt", "Room", "Retrofit"),
                preferredSkills = listOf("GraphQL", "CI/CD", "Performance profiling"),
                matchedSkills = listOf("Kotlin", "Jetpack Compose", "Android", "Coroutines", "Flow", "Hilt", "Room", "Retrofit"),
                missingSkills = listOf("GraphQL", "CI/CD"),
                matchScore = 92,
                scoreBand = ScoreBand.STRONG,
                isBasicScore = false,
                isLowConfidence = false,
                metricScores = listOf(
                    MetricScore("Required skills", 100, 40, true, "8/8 required skills matched"),
                    MetricScore("Preferred skills", 33, 10, true, "0/3 preferred skills matched"),
                    MetricScore("Job title similarity", 95, 30, true, "Matches target role Senior Android Engineer"),
                    MetricScore("Location", 100, 20, true, "Bengaluru, India matches preferred locations")
                ),
                explanation = "Strong match: all 8 required Android & Kotlin skills align with your profile, and Bengaluru matches your location preference.",
                improvementTips = listOf(
                    "Highlight your Jetpack Compose UPI/checkout scale metrics near the top.",
                    "Mention any CI/CD or performance profiling work if applicable."
                ),
                experienceYearsRequired = 3,
                isNewToday = true
            ),
            JobPosting(
                id = "demo_2",
                externalId = "demo_lever_cred_1",
                source = JobSourceType.LEVER,
                sourceAttribution = "Lever (CRED)",
                sourceUrl = "https://jobs.lever.co/cred",
                applyUrl = "https://jobs.lever.co/cred",
                title = "Android Engineer II",
                company = "CRED",
                location = "Bengaluru, India",
                workMode = WorkMode.ONSITE,
                description = """
                    Join CRED's Android platform team in Bengaluru to craft fluid animations and fintech reliability.
                    Required: Kotlin, Android, Jetpack Compose, Coroutines, OkHttp, Unit Testing.
                    Preferred: Custom Views, MotionLayout.
                """.trimIndent(),
                isSnippetOnly = false,
                postedAtEpochMs = now - dayMs,
                fetchedAtEpochMs = now,
                salaryText = "₹26L – ₹38L / yr",
                requiredSkills = listOf("Kotlin", "Android", "Jetpack Compose", "Coroutines", "OkHttp", "Unit Testing"),
                preferredSkills = listOf("Custom Views", "MotionLayout"),
                matchedSkills = listOf("Kotlin", "Android", "Jetpack Compose", "Coroutines", "OkHttp", "Unit Testing"),
                missingSkills = listOf("Custom Views", "MotionLayout"),
                matchScore = 88,
                scoreBand = ScoreBand.STRONG,
                isBasicScore = false,
                isLowConfidence = false,
                metricScores = listOf(
                    MetricScore("Required skills", 100, 40, true, "6/6 required skills matched"),
                    MetricScore("Preferred skills", 0, 10, true, "0/2 preferred skills matched"),
                    MetricScore("Job title similarity", 93, 30, true, "Close match to Android Engineer"),
                    MetricScore("Location", 100, 20, true, "Bengaluru, India matches")
                ),
                explanation = "Strong match across all core Android/Kotlin requirements and Bengaluru location.",
                improvementTips = listOf("Emphasize UI polish, unit test coverage (82%), and OkHttp reliability."),
                experienceYearsRequired = 3,
                isNewToday = true
            ),
            JobPosting(
                id = "demo_3",
                externalId = "demo_remotive_1",
                source = JobSourceType.REMOTIVE,
                sourceAttribution = "Remotive (remotive.com)",
                sourceUrl = "https://remotive.com/remote-jobs",
                applyUrl = "https://remotive.com/remote-jobs",
                title = "Mobile Engineer (Kotlin / Compose)",
                company = "CloudSync Labs",
                location = "Remote (APAC / India)",
                workMode = WorkMode.REMOTE,
                description = """
                    Fully remote Mobile Engineer role open to APAC / India time zones.
                    Required: Kotlin, Jetpack Compose, REST APIs, Git, Room, WorkManager.
                    Preferred: Kotlin Multiplatform.
                """.trimIndent(),
                isSnippetOnly = false,
                postedAtEpochMs = now - dayMs * 2,
                fetchedAtEpochMs = now,
                salaryText = "\$55k – \$75k / yr",
                requiredSkills = listOf("Kotlin", "Jetpack Compose", "REST APIs", "Git", "Room"),
                preferredSkills = listOf("Kotlin Multiplatform"),
                matchedSkills = listOf("Kotlin", "Jetpack Compose", "REST APIs", "Git", "Room"),
                missingSkills = listOf("Kotlin Multiplatform"),
                matchScore = 84,
                scoreBand = ScoreBand.STRONG,
                isBasicScore = true,
                isLowConfidence = false,
                metricScores = listOf(
                    MetricScore("Required skills", 100, 40, true, "5/5 required skills matched"),
                    MetricScore("Preferred skills", 0, 10, true, "0/1 preferred skills matched"),
                    MetricScore("Job title similarity", 80, 30, true, "Matches Mobile Engineer"),
                    MetricScore("Location", 100, 20, true, "Remote APAC/India matches")
                ),
                explanation = "Basic score: strong overlap in Kotlin, Compose, Room, and remote APAC availability.",
                improvementTips = listOf("Highlight WorkManager background sync experience from ShopSwift."),
                experienceYearsRequired = 3,
                isNewToday = true
            ),
            JobPosting(
                id = "demo_4",
                externalId = "demo_adzuna_1",
                source = JobSourceType.ADZUNA,
                sourceAttribution = "Jobs by Adzuna",
                sourceUrl = "https://www.adzuna.in",
                applyUrl = "https://www.adzuna.in",
                title = "Android Developer - Kotlin & Compose",
                company = "PayEdge India",
                location = "Mumbai, India",
                workMode = WorkMode.HYBRID,
                description = "Snippet: Looking for Android Developer with Kotlin, Jetpack Compose, Retrofit and Room experience for our Mumbai payments app...",
                isSnippetOnly = true,
                postedAtEpochMs = now - dayMs,
                fetchedAtEpochMs = now,
                salaryText = "₹18L – ₹25L / yr",
                requiredSkills = listOf("Kotlin", "Jetpack Compose", "Retrofit", "Room"),
                preferredSkills = emptyList(),
                matchedSkills = listOf("Kotlin", "Jetpack Compose", "Retrofit", "Room"),
                missingSkills = emptyList(),
                matchScore = 76,
                scoreBand = ScoreBand.GOOD,
                isBasicScore = true,
                isLowConfidence = true,
                metricScores = listOf(
                    MetricScore("Required skills", 100, 44, true, "4/4 snippet skills matched"),
                    MetricScore("Preferred skills", null, 0, false, "Not stated"),
                    MetricScore("Job title similarity", 78, 34, true, "Android Developer ~ Android Engineer"),
                    MetricScore("Location", 50, 22, true, "Mumbai, India (country matches, city differs)")
                ),
                explanation = "Low confidence (snippet-only Adzuna listing). Core Kotlin/Compose skills match well.",
                improvementTips = listOf("Review full job post on Adzuna before tailoring."),
                experienceYearsRequired = 2,
                isNewToday = true
            ),
            JobPosting(
                id = "demo_5",
                externalId = "demo_lever_meesho_1",
                source = JobSourceType.LEVER,
                sourceAttribution = "Lever (Meesho)",
                sourceUrl = "https://jobs.lever.co/meesho",
                applyUrl = "https://jobs.lever.co/meesho",
                title = "SDE II - Android",
                company = "Meesho",
                location = "Bengaluru, India",
                workMode = WorkMode.HYBRID,
                description = """
                    Build high-scale e-commerce experiences for Tier 2/3 India.
                    Required: Kotlin, Android, Java, Coroutines, Dagger/Hilt, Performance optimization.
                    Preferred: Jetpack Compose, GraphQL.
                """.trimIndent(),
                isSnippetOnly = false,
                postedAtEpochMs = now - dayMs * 3,
                fetchedAtEpochMs = now - dayMs,
                salaryText = "₹24L – ₹36L / yr",
                requiredSkills = listOf("Kotlin", "Android", "Java", "Coroutines", "Hilt"),
                preferredSkills = listOf("Jetpack Compose", "GraphQL"),
                matchedSkills = listOf("Kotlin", "Android", "Coroutines", "Hilt", "Jetpack Compose"),
                missingSkills = listOf("Java", "GraphQL"),
                matchScore = 73,
                scoreBand = ScoreBand.GOOD,
                isBasicScore = true,
                isLowConfidence = false,
                metricScores = listOf(
                    MetricScore("Required skills", 80, 40, true, "4/5 required skills matched"),
                    MetricScore("Preferred skills", 50, 10, true, "1/2 preferred skills matched"),
                    MetricScore("Job title similarity", 55, 30, true, "SDE II - Android"),
                    MetricScore("Location", 100, 20, true, "Bengaluru, India matches")
                ),
                explanation = "Good match on Kotlin, Android, Coroutines, Hilt, and Bengaluru location.",
                improvementTips = listOf("Note any Java interoperability experience if you worked on legacy modules."),
                experienceYearsRequired = 3,
                isNewToday = false
            ),
            JobPosting(
                id = "demo_6",
                externalId = "demo_ashby_linear_1",
                source = JobSourceType.ASHBY,
                sourceAttribution = "Ashby (Linear)",
                sourceUrl = "https://jobs.ashbyhq.com/linear",
                applyUrl = "https://jobs.ashbyhq.com/linear",
                title = "Mobile Software Engineer (React Native / TypeScript)",
                company = "Linear",
                location = "Remote (Europe / Americas)",
                workMode = WorkMode.REMOTE,
                description = """
                    Required: TypeScript, React Native, GraphQL, Offline sync.
                    Preferred: Swift, Kotlin.
                """.trimIndent(),
                isSnippetOnly = false,
                postedAtEpochMs = now - dayMs * 4,
                fetchedAtEpochMs = now - dayMs * 2,
                salaryText = "\$140k – \$180k / yr",
                requiredSkills = listOf("TypeScript", "React Native", "GraphQL"),
                preferredSkills = listOf("Swift", "Kotlin"),
                matchedSkills = listOf("Kotlin"),
                missingSkills = listOf("TypeScript", "React Native", "GraphQL"),
                matchScore = 38,
                scoreBand = ScoreBand.WEAK,
                isBasicScore = true,
                isLowConfidence = false,
                metricScores = listOf(
                    MetricScore("Required skills", 0, 40, true, "0/3 required skills matched"),
                    MetricScore("Preferred skills", 50, 10, true, "1/2 preferred skills matched (Kotlin)"),
                    MetricScore("Job title similarity", 75, 30, true, "Mobile Software Engineer"),
                    MetricScore("Location", 50, 20, true, "Remote, but outside India time zone")
                ),
                explanation = "Weak match: primarily requires React Native and TypeScript rather than native Kotlin Android.",
                improvementTips = listOf("Best skipped unless you have React Native/TypeScript projects."),
                experienceYearsRequired = 4,
                isNewToday = false
            )
        )
    }

    fun sampleTrackerEntries(now: Long = System.currentTimeMillis()): List<TrackerEntity> = listOf(
        TrackerEntity(
            jobId = "demo_2",
            status = TrackerStatus.SAVED.name,
            notes = "Strong role at CRED — tailor resume for animation & UPI metrics before applying.",
            updatedAtEpochMs = now - 3_600_000L * 2,
            appliedAtEpochMs = null
        ),
        TrackerEntity(
            jobId = "demo_5",
            status = TrackerStatus.APPLIED.name,
            notes = "Applied via Lever careers page; follow up in 7 days.",
            updatedAtEpochMs = now - 86_400_000L * 3,
            appliedAtEpochMs = now - 86_400_000L * 3
        )
    )

    fun sampleAnswerBank(now: Long = System.currentTimeMillis()): List<AnswerBankEntry> = listOf(
        AnswerBankEntry(1, "notice_period", "Notice Period", "30 days (negotiable to 15 days)", now),
        AnswerBankEntry(2, "current_ctc", "Current CTC", "₹22 LPA (Fixed ₹20L + Variable ₹2L)", now),
        AnswerBankEntry(3, "expected_ctc", "Expected CTC", "₹30 – ₹34 LPA (open to ESOPs)", now),
        AnswerBankEntry(4, "work_auth", "Work Authorisation", "Indian Citizen — Authorized to work in India without sponsorship", now),
        AnswerBankEntry(5, "relocation", "Relocation", "Based in Bengaluru; open to Hybrid/Remote across India", now)
    )

    fun sampleActionTasks(now: Long = System.currentTimeMillis()): List<ActionTask> = listOf(
        ActionTask(
            id = "auto_tailor_demo_1",
            title = "Tailor resume for Senior Android Engineer (Jetpack Compose) at Groww",
            subtitle = "92% match • Review AI/local suggestions & export PDF",
            type = ActionTaskType.TAILOR_RESUME,
            relatedJobId = "demo_1",
            isCompleted = false,
            createdAtEpochMs = now
        ),
        ActionTask(
            id = "auto_referral_demo_2",
            title = "Find referrals at CRED",
            subtitle = "88% match • Open LinkedIn people search & draft message",
            type = ActionTaskType.PREPARE_REFERRAL,
            relatedJobId = "demo_2",
            isCompleted = false,
            createdAtEpochMs = now - 1000
        ),
        ActionTask(
            id = "task_3",
            title = "Follow up on Meesho SDE II application",
            subtitle = "Applied 3 days ago • Draft polite follow-up note",
            type = ActionTaskType.FOLLOW_UP,
            relatedJobId = "demo_5",
            isCompleted = false,
            createdAtEpochMs = now - 2000
        ),
        ActionTask(
            id = "task_4",
            title = "Update LinkedIn headline with Jetpack Compose & Kotlin",
            subtitle = "Boost recruiter visibility for Bengaluru & Remote roles",
            type = ActionTaskType.UPDATE_PROFILE,
            relatedJobId = null,
            isCompleted = false,
            createdAtEpochMs = now - 3000
        ),
        ActionTask(
            id = "task_5",
            title = "Refresh Naukri resume summary with UPI & fintech metrics",
            subtitle = "Keep your India job portal profile aligned with target roles",
            type = ActionTaskType.UPDATE_PROFILE,
            relatedJobId = null,
            isCompleted = false,
            createdAtEpochMs = now - 4000
        )
    )

    fun sampleRunLogs(now: Long = System.currentTimeMillis()): List<RunLogEntity> = listOf(
        RunLogEntity(
            timestampEpochMs = now - 1_800_000L,
            sourceName = "Demo Mode",
            fetchedCount = 6,
            newSavedCount = 6,
            status = "Success",
            errorMessage = null
        )
    )
}
