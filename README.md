# JobMatch

**JobMatch** is a private, local-first Android app (Kotlin + Jetpack Compose + Material 3) for discovering, deterministically scoring, tracking, and preparing applications for software/tech jobs—without any backend server, subscription, or scraping.

> **Score disclaimer:** Match scores (0–100) measure overlap across required skills (40%), preferred skills (10%), job title similarity (30%), and location (20%) with proportional weight redistribution when a posting omits a metric. The score is **not** a probability of getting hired.

---

## Key Features

- **Onboarding & Resume Parsing**: Import PDF (`PdfBox-Android`), DOCX (`word/document.xml`), or pasted resume text; customize target roles, skills, experience, locations (default India), work modes, and minimum alert threshold (default 60), or try **Demo Mode** immediately with zero keys.
- **Editable Profile & Privacy Guard**: Edit parsed skills, titles, experience, and education at any time (triggers rescoring). Before any Gemini API request, `TextSanitizer` strips your name, email, phone, address, and URLs. Contact details are re-attached strictly on-device when exporting a tailored PDF.
- **7 Job Sources Behind One Fault-Tolerant Pipeline**:
  - **Adzuna India** (requires free App ID & Key, capped at 100 calls/day, shows attribution; snippet-only jobs marked *Low confidence*)
  - **Remotive** (no key required, remote jobs, capped at 4 fetches/day, shows source linkback)
  - **Arbeitnow** (no key required)
  - **Greenhouse**, **Lever**, and **Ashby** public ATS boards (shipped with an editable list of verified company slugs)
  - **JSearch** via RapidAPI (optional, off by default, capped at 6 calls/day)
  - Deduplication on normalized `title + company + location`, keeping the longest description.
- **Deterministic + AI-Assisted Scoring**:
  - Local pre-filter selects the top 30 new/basic postings and batches 5 per Gemini request with SHA-256 Room caching, `HTTP 429` exponential backoff, and automatic fallback to `Basic score`.
  - Prompt-injection isolation wraps untrusted job descriptions in data tags.
- **Application Help & Action Center**:
  - **Tailor Resume**: Reorders/rewords existing facts only, shows a reviewable diff, and exports an A4 PDF on-device with your contact header restored.
  - **Draft Messages & Find Referrals**: Generates cover letters, referral requests, and hiring manager emails (copy or open in email app—never auto-sent) plus a LinkedIn people search browser shortcut.
  - **Recruiter Reply Helper**: Paste a recruiter message to draft a reply, confirm a Tracker update, and insert an interview into your calendar app.
  - **Review Queue & Answer Bank**: Prepares up to 3 high-match (≥ 80) drafts/day, tracks up to 6 suggested tasks, and keeps an on-device Answer Bank (notice period, CTC, work authorization, relocation) that is never sent to AI.
- **Daily Background Sync & Insights**: WorkManager daily sync (default 8:00 AM, network-constrained, reboot-resilient), local notifications, run logs, 30-day pruning of unsaved jobs, Application Tracker, and Insights charts.

---

## Getting Your Free API Keys

No credit card or billing account is required.

1. **Gemini API Key (Recommended for AI extraction & tailoring)**
   - Visit [Google AI Studio](https://aistudio.google.com) and create a free API key.
   - Note: On Gemini's free tier, Google may use prompts to improve its products. JobMatch automatically strips your name, phone, email, address, and links before sending resume text to Gemini.
   - Default model: `gemini-3.1-flash-lite` (you can load other free-tier models directly in **Settings**).

2. **Adzuna App ID & App Key (Recommended for India jobs)**
   - Register at [Adzuna Developer Portal](https://developer.adzuna.com) for free API credentials.
   - Enter both the **App ID** and **App Key** in **Settings**.

3. **JSearch Key (Optional, off by default)**
   - Subscribe to the free tier of JSearch on [RapidAPI](https://rapidapi.com) (~200 requests/month; JobMatch caps usage at 6 requests/day and disables JSearch by default).

4. **Zero-Key Sources (Work Immediately)**
   - **Remotive**, **Arbeitnow**, **Greenhouse**, **Lever**, and **Ashby** work with no API keys.

---

## Installing the APK on Your Phone

### Option 1: From GitHub Actions (Cloud Build)
1. Open your repository on GitHub and tap the **Actions** tab.
2. Open the latest green **Android CI** workflow run.
3. Download the **`JobMatch-debug-apk`** artifact zip and extract `app-debug.apk`.

### Option 2: From This Repository
- Use [`release/JobMatch-debug.apk`](release/JobMatch-debug.apk) directly.

### Sideloading Steps on Android
1. Transfer/download the `.apk` file onto your Android phone (Android 8.0 / API 26 or newer).
2. Tap the `.apk` file in your Downloads or Files app.
3. When prompted, allow **Install unknown apps** for your browser or file manager, then tap **Install**.

---

## Running Demo Mode & Your First Live Search

1. **Explore Instantly (Demo Mode)**:
   - On the Onboarding screen, tap **Launch Demo Mode** to load sample India & remote Android jobs, scored metrics, sample tracker entries, suggested tasks, and an answer bank—no keys needed.
2. **Switch to Your Own Resume & Live Jobs**:
   - In **Onboarding** or **Profile**, upload your `.pdf` or `.docx` resume (or paste plain text) and verify your target roles, skills, locations (default `India`), work modes, and minimum match score.
   - Open **Settings**, paste your **Gemini API key** and **Adzuna App ID + App Key**, and tap **Test** beside each key to verify connectivity.
   - (Optional) Tap **Load Free-Tier Gemini Models** to pick another free-tier model, enable/disable specific job sources, or customize the Greenhouse/Lever/Ashby company slugs.
   - Open **Today** and tap **Refresh now** to run your first live fetch and scoring cycle, then tap **Run log** to view per-source counts and status.

---

## Building & Testing Locally

```bash
# Run all debug and release JVM/Robolectric unit + Compose UI smoke tests
./gradlew test

# Build the debug APK (output: app/build/outputs/apk/debug/app-debug.apk)
./gradlew assembleDebug
```
