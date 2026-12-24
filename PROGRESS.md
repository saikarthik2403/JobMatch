# JobMatch Build Progress

## Environment Notes
- Cloud sandbox with pre-installed Android SDK (`/opt/android-sdk`: platforms 34, 35, 36; build-tools 33.0.2, 34.0.0, 35.0.0), JDK 21, Gradle 8.13 wrapper.
- Maven Central (`repo1.maven.org`) returned HTTP 429 from the shared sandbox IP; `settings.gradle.kts` prioritizes Google's Maven Central mirror (`https://maven-central.storage-download.googleapis.com/maven2/`) ahead of `mavenCentral()`.
- Robolectric uses the same Google Maven Central mirror via `robolectric.dependency.repo.url` in `app/build.gradle.kts`.
- No Android emulator installed in sandbox; emulator tests will be skipped and noted in `MORNING_REPORT.md`.

## Milestones
- [x] **Milestone 1**: Project setup, navigation, Room, Demo Mode. Debug APK builds. (+ GitHub Actions CI workflow)
  - Verified: `./gradlew testDebugUnitTest assembleDebug` passed (3 unit tests passed, `app-debug.apk` built).
- [x] **Milestone 2**: Resume upload, parsing, editable profile.
  - Verified: PDF (PdfBox-Android), DOCX (`word/document.xml`), plain text parsing, PII sanitizer (`TextSanitizer`), editable Profile with experience/education management and rescoring trigger; 7 unit tests passing.
- [x] **Milestone 3**: Adzuna and Remotive, job list and detail.
  - Verified: `JobSource` interface, `AdzunaSource` (100/day cap, attribution, Test button), `RemotiveSource` (4/day cap, linkback), `JobDeduplicator` (normalized title+company+location keeping longest description); 10 unit tests passing.
- [x] **Milestone 4**: Local scoring with metrics.
  - Verified: `LocalJobExtractor` + deterministic `MatchScorer` (40/10/30/20 weights, proportional redistribution when Not stated, skill synonyms, Strong/Good/Weak bands, Low confidence snippets); 14 unit tests passing.
- [x] **Milestone 5**: Gemini extraction and scoring with fallback.
  - Verified: `GeminiApi` + `GeminiService` (`v1beta`, `x-goog-api-key`, structured schema JSON, free-tier model listing, top-30 pre-filter, 5/batch, caching, 429 backoff fallback to Basic score, prompt injection defense); 17 unit tests passing.
- [x] **Milestone 6**: Daily worker and notifications.
  - Verified: `DailyJobSyncWorker` (`HiltWorker`), `WorkScheduler` (network-constrained daily periodic work), `BootCompletedReceiver`, `NotificationHelper`, 30-day unsaved job cleanup; 20 unit tests passing (including Robolectric WorkManager + Room retention tests).
- [x] **Milestone 7**: Remaining sources, filters, tracker, insights.
  - Verified: `GreenhouseSource`, `LeverSource`, `AshbySource` (editable verified boards), `ArbeitnowSource`, `JSearchSource` (off by default, 6/day cap, Test button), experience filter, JSON export; 25 unit tests passing.
- [x] **Milestone 8**: Application help and Action Center.
  - Verified: `ApplicationHelper`, `ResumePdfExporter` (on-device PDF export re-attaching contact details), `JobDetailScreen` tailor diff/approval + message drafting + LinkedIn referral browser link, `ActionCenterScreen` (Review Queue 80+ max 3/day, Suggested Tasks max 6, Recruiter Reply Helper + Tracker/Calendar intents, Answer Bank), "While You Were Away" home summary; `./gradlew testDebugUnitTest assembleDebug` passed.
- [x] **Milestone 9**: Tests, polish, README, release APK, MORNING_REPORT.md.
  - Verified: `MainFlowUiSmokeTest` (Robolectric Compose UI smoke tests), `exportAllDataJson` cleanup, `./gradlew test assembleDebug` passed (30 tests across 9 suites in both debug and release with 0 failures/skips), `release/JobMatch-debug.apk` packaged, `README.md` and `MORNING_REPORT.md` written.
