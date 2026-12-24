# Architectural & Default Decisions

This file records sensible defaults and architectural choices made autonomously per `SPEC.md`.

1. **Package & Application ID**: `com.jobmatch.app` (single-module clean architecture organized by `core`, `data`, `domain`, `worker`, `ui`).
2. **Build Toolchain**:
   - `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36` (latest stable SDK available in the build environment).
   - Gradle `8.13` with Android Gradle Plugin `8.13.2`, Kotlin `2.2.21`, KSP `2.2.21-2.0.5`, Compose Compiler Gradle plugin, Hilt `2.57.1`, Room `2.8.5`.
   - Jetpack Compose BOM `2026.05.01` (or latest BOM compatible with `compileSdk 36`).
3. **API Key Encryption**:
   - Because `androidx.security:security-crypto` was deprecated, API keys (Gemini, Adzuna App ID & Key, JSearch) are encrypted directly using Android Keystore (`AES/GCM/NoPadding`, `KeyGenParameterSpec` under alias `jobmatch_api_key_master`) and stored as Base64 IV+ciphertext inside Jetpack DataStore (`Preferences`).
4. **Navigation Layout**:
   - 5 top-level bottom navigation tabs: **Today**, **Jobs**, **Action**, **Tracker**, **Insights**.
   - **Profile** and **Settings** are directly accessible from the top app bar on all top-level screens.
   - **Onboarding** appears on first launch (with an option to load Demo Mode immediately or upload/paste a resume) and can be revisited if the user clears data.
   - **Job Detail** opens from Today, All Jobs, Tracker, or Action Center review items.
5. **Verified Public ATS Company Boards**:
   - Every shipped company board slug was verified live via HTTP GET on 2026-12-24 before inclusion:
     - **Greenhouse**: `groww`, `stripe`, `figma`, `airbnb`, `coinbase`, `databricks`, `cloudflare`, `gitlab`, `discord`, `duolingo`, `anthropic` (excluded `razorpay`, `postman`, `browserstack`, `phonepe` which returned 404).
     - **Lever**: `meesho`, `cred`, `palantir`, `ro`, `wealthfront`, `zoox`, `coupa` (excluded `spotify`, `shieldai` which had 0 active jobs).
     - **Ashby**: `ashby`, `linear`, `notion`, `openai`, `replit`, `ramp`, `cohere`, `perplexity`, `elevenlabs`, `posthog` (excluded `vercel` which had 0 active jobs).
   - Users can view, toggle, add, and remove company slugs in Settings.
6. **Gemini Default Model & Schema**:
   - Default model: `gemini-3.1-flash-lite` (with runtime `GET /v1beta/models` loading in Settings filtered to free-tier / `generateContent`-capable models).
   - Uses `POST https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent` with `x-goog-api-key` header and `generationConfig.responseMimeType = "application/json"` + `responseSchema`.
   - Prompts explicitly wrap job descriptions as untrusted data blocks and instruct the model to ignore any embedded instructions.
   - Resume PII (name, email, phone, address, URLs/links) is stripped locally by `TextSanitizer` before any Gemini call and re-attached on-device when exporting a tailored PDF.
7. **Deterministic Scoring**:
   - Base weights: Required skills = 40, Preferred skills = 10, Job title similarity = 30, Location = 20.
   - When a job posting lacks data for any metric (e.g., no preferred skills or no location stated), that metric is marked `"Not stated"` and its weight is proportionally redistributed across the stated metrics so the score remains on a 0–100 scale.
   - Snippet-only postings (such as short Adzuna snippets) are flagged `"Low confidence"`.
   - Every score screen clearly states that the match score is a skill/role alignment indicator and **not** a probability of getting hired.
8. **Offline / Keyless Testing & Demo Mode**:
   - Full Demo Mode built in with realistic India & global remote tech listings, sample resume/profile, pre-populated tasks, answer bank, and run logs so all 9 screens are immediately interactive without API keys.
   - JVM unit tests + Robolectric UI smoke tests run in CI and locally without requiring an Android emulator.
