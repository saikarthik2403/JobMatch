# JobMatch Morning Report

**Build Date:** 2026-12-24  
**Branch:** `main`  
**Output APK:** `release/JobMatch-debug.apk` (30 MB)  
**GitHub Actions CI:** `.github/workflows/android-ci.yml` (runs `./gradlew testDebugUnitTest`, `./gradlew assembleDebug`, and uploads `JobMatch-debug-apk`)

---

## What Works

1. **Core Architecture & Persistence**
   - Single-activity Jetpack Compose + Material 3 app (light and dark themes), Hilt DI, Room database (8 tables with exported schema), DataStore preferences, and Android Keystore AES-GCM encryption for stored API keys.
   - All 9 screens implemented and wired: Onboarding, Today, All Jobs, Job Detail, Tracker, Insights, Profile, Settings, and Action Center.

2. **Resume Parsing, Privacy & Profile**
   - PDF extraction (`PdfBox-Android`), DOCX extraction (`word/document.xml` from zip), and plain-text parsing without inventing unstated facts.
   - `TextSanitizer` strips name, email, phone, address, and links before any Gemini API call; **Profile** shows an AI-sanitized preview and allows editing every section with automatic job rescoring.

3. **Job Sources, Verification & Deduplication**
   - All 7 sources sit behind the `JobSource` interface with isolated per-source error handling so one failing source never blocks others:
     - Adzuna (`in`, 100/day cap, `"Jobs by Adzuna"` attribution, snippet Low Confidence handling)
     - Remotive (4/day cap, linkback)
     - Arbeitnow
     - Greenhouse, Lever, and Ashby public boards (editable company list; shipped defaults were verified against live public endpoints on 2026-12-24)
     - JSearch (optional, off by default, 6/day cap)
   - `JobDeduplicator` deduplicates on normalized `title + company + location` keeping the longest description.

4. **Deterministic Scoring & Gemini Extraction**
   - `MatchScorer` calculates scores deterministically in Kotlin (Required skills 40, Preferred skills 10, Title similarity 30, Location 20), redistributes weight and displays `Not stated` when a metric is omitted, handles skill synonyms (e.g., `JS` = `JavaScript`), applies Strong/Good/Weak bands, flags snippet-only postings as `Low confidence`, and displays the disclaimer that the score is not a probability of getting hired.
   - `GeminiService` targets `v1beta` with `x-goog-api-key`, structured JSON schema output, free-tier model listing (default `gemini-3.1-flash-lite`), top-30 pre-filtering, 5-job batching, Room caching, `HTTP 429` exponential backoff + `Basic score` fallback, and `<untrusted_job_data>` prompt-injection isolation.

5. **Application Help, Action Center & Automation**
   - Non-inventive per-job resume tailoring with diff approval and on-device A4 PDF export (`ResumePdfExporter`) restoring contact details locally.
   - Cover letter, referral request, and hiring manager email drafts (copy or `mailto:` intent), LinkedIn people search browser shortcut, recruiter reply drafting + confirmation-gated Tracker/Calendar updates, Answer Bank (never sent to AI), daily Review Queue (max 3/day for 80+ matches), up to 6 suggested tasks, and "While You Were Away" home summary.
   - Daily `WorkManager` sync (`DailyJobSyncWorker`), reboot rescheduling (`BootCompletedReceiver`), local notifications, run log, 30-day unsaved job cleanup, JSON export, and full data wipe.

---

## What Was Tested

Executed `./gradlew test assembleDebug` with **0 failures, 0 skipped, and 0 errors** across both `testDebugUnitTest` and `testReleaseUnitTest` (30 tests total across 9 suites):

| Suite | Count | Coverage |
| --- | --- | --- |
| `AllSourceMappersTest` | 5 | Greenhouse, Lever, Ashby, Arbeitnow, JSearch JSON mapping + snippet handling |
| `ApplicationHelperTest` | 3 | Deterministic tailoring without inventing facts, recruiter reply interview detection, suggested tasks cap (<= 6) |
| `DemoDataAndMapperTest` | 3 | Demo profile/jobs seeding, Room entity round-trip mapping, `KeystoreCrypto` fallback round-trip |
| `GeminiServiceTest` | 3 | MockWebServer `v1beta` structured extraction + Room cache hit, `HTTP 429` backoff/fallback, `listFreeTierModels` filtering |
| `JobSourcesAndDedupTest` | 3 | Adzuna mapping + snippet detection, Remotive mapping, deduplication keeping longest description |
| `MainFlowUiSmokeTest` | 2 | Robolectric Compose UI smoke test (`OnboardingScreen` -> Demo Mode -> `TodayScreen` -> job click callback; Dark theme loading/empty/offline/Not stated/Basic score/Low confidence states) |
| `ResumeParsingAndSanitizerTest` | 4 | PII stripping, skill synonyms, DOCX zip XML parsing, plain-text parsing |
| `ScoringEngineTest` | 4 | Deterministic weights, missing-metric weight redistribution (`Not stated`), synonym matching, snippet `Low confidence` |
| `WorkSchedulerAndRetentionTest` | 3 | Daily schedule delay math, Robolectric `WorkManager` unique network-constrained enqueue, Room 30-day unsaved job pruning |

Also verified live public ATS/board HTTP 200 responses with real job payloads during Milestone 0/7 for all shipped default company boards (`Greenhouse`, `Lever`, `Ashby`, `Remotive`, `Arbeitnow`).

---

## What Was Not Tested

- **Emulator / Physical Device Instrumentation (`connectedAndroidTest`)**: No Android emulator binary is installed in the cloud sandbox (`/opt/android-sdk/emulator` is absent), so emulator installation, runtime permission dialogs (notifications/storage), real Android Keystore hardware-backed key generation, and live `PdfDocument` rendering on a device were **not** executed here. Compose UI smoke tests ran via Robolectric (`testDebugUnitTest` and `testReleaseUnitTest`).
- **Live Keyed API Requests**: Live calls to **Gemini**, **Adzuna**, and **JSearch** with real personal API keys were not executed in the sandbox (verified using `MockWebServer` fixtures and recorded-style JSON instead, with no keys hardcoded).

---

## Known Problems / Notes

1. **Public ATS Company Slugs Change Over Time**: Company job boards on Greenhouse, Lever, and Ashby can rename or retire boards; you can edit/toggle them in **Settings -> Company Boards**.
2. **Deprecation Warnings**:
   - `ActionCenterScreen.kt` and `JobDetailScreen.kt` trigger a Kotlin compiler deprecation warning for `LocalClipboardManager` (works synchronously today; migrating to `LocalClipboard` suspend API is straightforward in a future cleanup).
   - `MainFlowUiSmokeTest.kt` uses `androidx.compose.ui.test.junit4.createComposeRule` (deprecated in favor of `v2.createComposeRule`).
3. **Maven Central Sandbox Mirror**: In `settings.gradle.kts` and `app/build.gradle.kts`, Google's Maven Central mirror (`https://maven-central.storage-download.googleapis.com/maven2/`) is listed ahead of `mavenCentral()` because `repo1.maven.org` returned HTTP 429 from the shared sandbox IP.
4. **First Launch on Phone**: Android 13+ requires granting notification permission (or manually tapping **Refresh now**) for daily background alerts to appear.
