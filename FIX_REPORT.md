# JobMatch Fix & Redesign Report

## 1. Root Causes Investigated

### Problem 1: App Freeze / ANR on "Refresh now" & No Jobs Shown
1. **Main-thread blocking (`Repositories.kt`, ATS sources, HTML stripping, skill extraction)**:
   - `refreshLiveOrDemo()` executed source loops, Room queries, and CPU-heavy scoring work without explicit `Dispatchers.IO` / `Dispatchers.Default` isolation from callers.
   - `HtmlUtils.htmlToPlainText()` compiled and executed multiple per-call `Regex` passes and ~35 sequential `.replace(...)` allocations per job description.
   - `LocalJobExtractor.findKnownSkillsInText()` compiled ~76 separate `Regex` patterns (`Regex("(?<!\\w)...")`) **per line, per job** — creating ~250,000+ regex compilations across a large sync batch and stalling the main looper until Android triggered an ANR ("JobMatch isn't responding").
2. **Unbounded sequential multi-MB JSON buffering & all-or-nothing persistence**:
   - Greenhouse and Lever/Ashby looped across every configured board sequentially without per-source parallelism or timeouts, and `GreenhouseSource` / `ArbeitnowSource` deserialized multi-megabyte JSON arrays completely into memory before processing.
   - `JobRepository` waited for **all** enabled sources, deduplication, local scoring, batched Gemini AI extraction calls, and daily review-queue generation to finish before saving any jobs to Room or updating the UI. If one source stalled, nothing appeared.
   - `RunLogEntity` only stored `fetched` and `newSaved`, omitting `filteredOut` counts and progressive per-source status.

### Problem 2: Settings & API Key UX
1. Feedback lived in a single `statusMessage` banner at the top of `SettingsScreen`, scrolled out of sight when tapping **Test** below.
2. Saving a key cleared the input field instead of showing a masked `"Saved ••••1234"` state with **Replace**, **Remove**, and persistent **Test** actions backed by encrypted Android Keystore storage.
3. Missing `imePadding()` + `BringIntoViewRequester` caused the soft keyboard to obscure inputs and buttons on smaller screens.

### Problem 3: Layout Bugs
1. **Jobs sort control squashed**: `AllJobsScreen` packed three `FilterChip` sort options alongside the result count and Reset action in a single non-scrollable `Row`, crushing `"Company A-Z"` into one character per line.
2. **Doubled Settings top blank space**: `JobMatchNavHost` passed its outer `Scaffold` top inset padding down into child screens (`SettingsScreen`, `ProfileScreen`, `JobDetailScreen`, `OnboardingScreen`) that already rendered their own `Scaffold` + `TopAppBar`, doubling the status-bar top inset.

### Problem 4: Material 3 UI & Navigation Redesign
- Standardized the theme onto one light/dark color palette, Material 3 type scale, and 8dp grid (`JobMatchSpacing`), consolidated bottom navigation to **4 tabs** (`Home`, `Jobs`, `Tracker`, `Actions`) with **Insights** embedded directly inside **Home**, upgraded Job Cards (company initial avatar, animated score ring, matched/missing skill chips, inline bookmark), Job Detail (hero score header, metric breakdown bars, fixed bottom Apply bar), skeleton loading, and centered empty states.

---

## 2. Fixes Implemented

- **Non-blocking Concurrency & Streaming (`app/src/main/java/com/jobmatch/app/...`)**:
  - `core/util/JsonStreamingReader.kt`: Streaming UTF-8 `InputStream` JSON array-object parser with early `maxItems` cutoff for large payloads (`GreenhouseSource`, `ArbeitnowSource`).
  - `core/util/HtmlUtils.kt`: Single-pass HTML tag/entity scanner with zero per-call regex compilations.
  - `domain/scoring/LocalJobExtractor.kt`: Combined pre-compiled skill regex + batched required/preferred text scanning.
  - `data/remote/*` (`GreenhouseSource`, `ArbeitnowSource`, `LeverSource`, `AshbySource`, `AdzunaSource`, `RemotiveSource`, `JSearchSource`, `GeminiService`): Moved network + parsing to `Dispatchers.IO`, rethrew `CancellationException`, parallelized ATS board fetches with per-board and per-source caps.
  - `data/repository/Repositories.kt`: Runs sources concurrently with a **30-second timeout per source**, saves & updates Room progressively as each source finishes, runs Gemini AI scoring asynchronously in the background without blocking the job list, exposes live `RefreshProgressState` with per-source progress (`PENDING`, `FETCHING`, `SAVED`, `FAILED`, `TIMED_OUT`), a **Cancel** control, guaranteed `finally` cleanup so refreshing always ends, empty-profile/below-min banners, and `filteredOutCount` in `RunLogEntity` (`JobMatchDatabase` v2 with exported schema `2.json`).
- **Settings & Key UX (`core/datastore/PreferencesRepository.kt`, `SettingsViewModel.kt`, `SettingsScreen.kt`)**:
  - Per-key `KeyTestState` (`Idle`, `Testing`, `Success`, `Error`) rendered directly under each key card.
  - Masked `"Saved ••••XXXX"` state with **Replace**, **Remove**, and working **Test** for saved or entered keys, plus `imePadding()` + `BringIntoViewRequester`.
- **Layout & Material 3 Redesign (`ui/theme/`, `ui/components/JobMatchComponents.kt`, `ui/navigation/JobMatchNavHost.kt`, `ui/screens/`)**:
  - Replaced inline sort chips with a `DropdownMenu` (`SortMenuButton`) on Jobs.
  - Zeroed outer `Scaffold` top/bottom padding when `showChrome == false` to eliminate Settings/Profile/Job Detail/Onboarding doubled status-bar insets.
  - Implemented cohesive light & dark themes, Hero Card + embedded Insights on `TodayScreen`, `JobCard` with skill preview chips and save toggle, `JobDetailScreen` with fixed bottom action bar, `JobCardSkeleton`, `EmptyStateView`, and deduplicated Action Center tasks (`DemoDataProvider`).
- **CI, Screenshots & Signing (`app/build.gradle.kts`, `.github/workflows/android-ci.yml`, `scripts/ci_emulator_screenshots.sh`, `app/src/androidTest/java/com/jobmatch/app/EmulatorScreensCaptureTest.kt`)**:
  - Added conditional stable release+debug signing via GitHub Secrets (`JOBMATCH_KEYSTORE_PATH/PASSWORD/ALIAS`, `JOBMATCH_KEY_PASSWORD`), falling back to debug signing when unset.
  - Added Android API 29 emulator screenshot verification in GitHub Actions capturing Onboarding, Home, Refresh, Insights, Jobs, Sort menu, Job Detail, Tracker, Actions, Profile, Settings (Light & Dark), and per-key Test feedback.

---

## 3. What Was Tested

| Check | Result | Details |
| :--- | :--- | :--- |
| `./gradlew test` (debug & release) | **Passed (37 / 37)** | 11 suites, 37 unit/Robolectric tests, 0 failures, 0 skipped in both `testDebugUnitTest` and `testReleaseUnitTest`. |
| Large-dataset & streaming benchmark (`LargeDatasetPerformanceTest`) | **Passed** | Parsed, stripped HTML, extracted skills, deduplicated, and scored **3,000 large (~6 KB HTML) job records** + verified 2,000-item streaming JSON cutoff (`~9.56s` JVM unit run). |
| Progressive sync & cancel (`ProgressiveSyncAndCancelTest`) | **Passed** | Verified fast sources save immediately before slow/failing sources finish, `filteredOutCount` logs accurately, and cooperative cancel ends refresh cleanly. |
| Compose UI smoke & small-screen checks (`MainFlowUiSmokeTest`) | **Passed (5 / 5)** | Verified Onboarding -> Demo Mode, Jobs Sort `DropdownMenu` (zero overlap/squashing), Settings masked `"Saved ••••1234"` + `Replace`/`Remove`/`Test`, plus **320dp width & `1.6f` fontScale** checks across Settings and Jobs. |
| `./gradlew assembleDebug` | **Passed** | Built and copied `release/JobMatch-debug.apk`. |
| GitHub Actions CI (`Android CI`) | **Passed** | `build-and-test` + `emulator-screenshots` (Android API 29 x86 emulator) passed; **15 screenshots** (Onboarding, Home, Refresh, Insights, Jobs, Sort menu, Company A-Z, Job Detail, Tracker, Actions, Reply helper, Profile, Settings, Settings key test, Settings Dark mode) downloaded from `ui-screenshots` artifact and visually verified. |

---

## 4. What Was Not Tested

- **Live third-party API calls with real user keys**: Gemini (`generativelanguage.googleapis.com`), Adzuna (`api.adzuna.com`), and JSearch (`rapidapi.com`) were tested via unit/mocked responses and in-app Demo/Mock refresh, not with live personal API keys from the cloud sandbox.
- **On-device Android 14/15 IME keyboard behavior on a physical handset**: `imePadding()` + `BringIntoViewRequester` was added and Settings/Forms render cleanly on the API 29 emulator and Robolectric `320dp`/`1.6f` smoke tests; interactive physical soft-keyboard overlap was not manually exercised on a physical phone.
- **Stable custom keystore signing in CI**: `JOBMATCH_KEYSTORE_*` GitHub Secrets are not yet configured in this repository, so CI builds currently fall back to the default Android debug keystore (`JOBMATCH_KEYSTORE_BASE64 secrets not set yet; falling back to default debug keystore`).

---

## 5. Required Action for Single Stable Signing Key (GitHub Secrets)

To sign every CI build with one persistent key (so future APK updates install over existing installs without uninstalling):

1. Generate a keystore locally (once):
   ```bash
   keytool -genkeypair -v -keystore jobmatch-release.jks -alias jobmatch \
     -keyalg RSA -keysize 2048 -validity 10000
   base64 -w 0 jobmatch-release.jks
   ```
2. In GitHub repo **Settings → Secrets and variables → Actions**, add:
   - `JOBMATCH_KEYSTORE_BASE64` — the base64 string of `jobmatch-release.jks`
   - `JOBMATCH_KEYSTORE_PASSWORD` — keystore password
   - `JOBMATCH_KEY_ALIAS` — key alias (e.g. `jobmatch`)
   - `JOBMATCH_KEY_PASSWORD` — key password
