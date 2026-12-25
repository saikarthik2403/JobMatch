package com.jobmatch.app.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.jobmatch.app.core.security.SecretCipher
import com.jobmatch.app.domain.model.CompanyBoardConfig
import com.jobmatch.app.domain.model.JobSourceType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

private val Context.jobMatchDataStore: DataStore<Preferences> by preferencesDataStore(name = "jobmatch_prefs")

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

data class AppSettings(
    val onboardingCompleted: Boolean = false,
    val demoModeEnabled: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dailyRunHour: Int = 8,
    val dailyRunMinute: Int = 0,
    val selectedGeminiModel: String = "gemini-3.1-flash-lite",
    val adzunaEnabled: Boolean = true,
    val remotiveEnabled: Boolean = true,
    val greenhouseEnabled: Boolean = true,
    val leverEnabled: Boolean = true,
    val ashbyEnabled: Boolean = true,
    val arbeitnowEnabled: Boolean = true,
    val jsearchEnabled: Boolean = false,
    val hasGeminiKey: Boolean = false,
    val hasAdzunaKey: Boolean = false,
    val hasJSearchKey: Boolean = false,
    val geminiKeyLast4: String = "",
    val adzunaIdLast4: String = "",
    val adzunaKeyLast4: String = "",
    val jsearchKeyLast4: String = "",
    val companyBoards: List<CompanyBoardConfig> = DefaultVerifiedBoards.list
)

object DefaultVerifiedBoards {
    // Verified live against public endpoints on 2026-12-24
    val list: List<CompanyBoardConfig> = listOf(
        // Greenhouse
        CompanyBoardConfig(JobSourceType.GREENHOUSE, "groww", "Groww"),
        CompanyBoardConfig(JobSourceType.GREENHOUSE, "stripe", "Stripe"),
        CompanyBoardConfig(JobSourceType.GREENHOUSE, "figma", "Figma"),
        CompanyBoardConfig(JobSourceType.GREENHOUSE, "airbnb", "Airbnb"),
        CompanyBoardConfig(JobSourceType.GREENHOUSE, "coinbase", "Coinbase"),
        CompanyBoardConfig(JobSourceType.GREENHOUSE, "databricks", "Databricks"),
        CompanyBoardConfig(JobSourceType.GREENHOUSE, "cloudflare", "Cloudflare"),
        CompanyBoardConfig(JobSourceType.GREENHOUSE, "gitlab", "GitLab"),
        // Lever
        CompanyBoardConfig(JobSourceType.LEVER, "meesho", "Meesho"),
        CompanyBoardConfig(JobSourceType.LEVER, "cred", "CRED"),
        CompanyBoardConfig(JobSourceType.LEVER, "palantir", "Palantir"),
        CompanyBoardConfig(JobSourceType.LEVER, "coupa", "Coupa"),
        // Ashby
        CompanyBoardConfig(JobSourceType.ASHBY, "ashby", "Ashby"),
        CompanyBoardConfig(JobSourceType.ASHBY, "linear", "Linear"),
        CompanyBoardConfig(JobSourceType.ASHBY, "notion", "Notion"),
        CompanyBoardConfig(JobSourceType.ASHBY, "ramp", "Ramp"),
        CompanyBoardConfig(JobSourceType.ASHBY, "posthog", "PostHog"),
        CompanyBoardConfig(JobSourceType.ASHBY, "cohere", "Cohere")
    )
}

@Singleton
class PreferencesRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val secretCipher: SecretCipher,
    private val json: Json
) {
    private val dataStore = context.jobMatchDataStore

    val settingsFlow: Flow<AppSettings> = dataStore.data.map { prefs ->
        val boardsJson = prefs[KEY_COMPANY_BOARDS]
        val boards = if (boardsJson.isNullOrBlank()) {
            DefaultVerifiedBoards.list
        } else {
            runCatching { json.decodeFromString<List<CompanyBoardConfig>>(boardsJson) }
                .getOrDefault(DefaultVerifiedBoards.list)
        }
        AppSettings(
            onboardingCompleted = prefs[KEY_ONBOARDING_COMPLETED] ?: false,
            demoModeEnabled = prefs[KEY_DEMO_MODE] ?: false,
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[KEY_THEME_MODE] ?: ThemeMode.SYSTEM.name)
            }.getOrDefault(ThemeMode.SYSTEM),
            dailyRunHour = prefs[KEY_DAILY_HOUR] ?: 8,
            dailyRunMinute = prefs[KEY_DAILY_MINUTE] ?: 0,
            selectedGeminiModel = prefs[KEY_GEMINI_MODEL] ?: "gemini-3.1-flash-lite",
            adzunaEnabled = prefs[KEY_SRC_ADZUNA] ?: true,
            remotiveEnabled = prefs[KEY_SRC_REMOTIVE] ?: true,
            greenhouseEnabled = prefs[KEY_SRC_GREENHOUSE] ?: true,
            leverEnabled = prefs[KEY_SRC_LEVER] ?: true,
            ashbyEnabled = prefs[KEY_SRC_ASHBY] ?: true,
            arbeitnowEnabled = prefs[KEY_SRC_ARBEITNOW] ?: true,
            jsearchEnabled = prefs[KEY_SRC_JSEARCH] ?: false,
            hasGeminiKey = !prefs[KEY_GEMINI_API_KEY].isNullOrBlank(),
            hasAdzunaKey = !prefs[KEY_ADZUNA_APP_ID].isNullOrBlank() && !prefs[KEY_ADZUNA_APP_KEY].isNullOrBlank(),
            hasJSearchKey = !prefs[KEY_JSEARCH_API_KEY].isNullOrBlank(),
            geminiKeyLast4 = prefs[KEY_GEMINI_LAST4].orEmpty(),
            adzunaIdLast4 = prefs[KEY_ADZUNA_ID_LAST4].orEmpty(),
            adzunaKeyLast4 = prefs[KEY_ADZUNA_KEY_LAST4].orEmpty(),
            jsearchKeyLast4 = prefs[KEY_JSEARCH_LAST4].orEmpty(),
            companyBoards = boards
        )
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { it[KEY_ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setDemoMode(enabled: Boolean) {
        dataStore.edit { it[KEY_DEMO_MODE] = enabled }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[KEY_THEME_MODE] = mode.name }
    }

    suspend fun setDailyRunTime(hour: Int, minute: Int) {
        dataStore.edit {
            it[KEY_DAILY_HOUR] = hour.coerceIn(0, 23)
            it[KEY_DAILY_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setSelectedGeminiModel(model: String) {
        dataStore.edit { it[KEY_GEMINI_MODEL] = model }
    }

    suspend fun setSourceEnabled(source: JobSourceType, enabled: Boolean) {
        dataStore.edit { prefs ->
            when (source) {
                JobSourceType.ADZUNA -> prefs[KEY_SRC_ADZUNA] = enabled
                JobSourceType.REMOTIVE -> prefs[KEY_SRC_REMOTIVE] = enabled
                JobSourceType.GREENHOUSE -> prefs[KEY_SRC_GREENHOUSE] = enabled
                JobSourceType.LEVER -> prefs[KEY_SRC_LEVER] = enabled
                JobSourceType.ASHBY -> prefs[KEY_SRC_ASHBY] = enabled
                JobSourceType.ARBEITNOW -> prefs[KEY_SRC_ARBEITNOW] = enabled
                JobSourceType.JSEARCH -> prefs[KEY_SRC_JSEARCH] = enabled
                JobSourceType.DEMO -> Unit
            }
        }
    }

    suspend fun saveCompanyBoards(boards: List<CompanyBoardConfig>) {
        dataStore.edit { it[KEY_COMPANY_BOARDS] = json.encodeToString(boards) }
    }

    suspend fun saveGeminiApiKey(key: String) {
        val clean = key.trim()
        dataStore.edit {
            if (clean.isBlank()) {
                it.remove(KEY_GEMINI_API_KEY)
                it.remove(KEY_GEMINI_LAST4)
            } else {
                it[KEY_GEMINI_API_KEY] = secretCipher.encrypt(clean)
                it[KEY_GEMINI_LAST4] = clean.takeLast(4)
            }
        }
    }

    suspend fun getGeminiApiKey(): String {
        val enc = dataStore.data.first()[KEY_GEMINI_API_KEY].orEmpty()
        return secretCipher.decrypt(enc)
    }

    suspend fun saveAdzunaCredentials(appId: String, appKey: String) {
        val cleanId = appId.trim()
        val cleanKey = appKey.trim()
        dataStore.edit {
            if (cleanId.isBlank() || cleanKey.isBlank()) {
                it.remove(KEY_ADZUNA_APP_ID)
                it.remove(KEY_ADZUNA_APP_KEY)
                it.remove(KEY_ADZUNA_ID_LAST4)
                it.remove(KEY_ADZUNA_KEY_LAST4)
            } else {
                it[KEY_ADZUNA_APP_ID] = secretCipher.encrypt(cleanId)
                it[KEY_ADZUNA_APP_KEY] = secretCipher.encrypt(cleanKey)
                it[KEY_ADZUNA_ID_LAST4] = cleanId.takeLast(4)
                it[KEY_ADZUNA_KEY_LAST4] = cleanKey.takeLast(4)
            }
        }
    }

    suspend fun getAdzunaCredentials(): Pair<String, String> {
        val prefs = dataStore.data.first()
        val id = secretCipher.decrypt(prefs[KEY_ADZUNA_APP_ID].orEmpty())
        val key = secretCipher.decrypt(prefs[KEY_ADZUNA_APP_KEY].orEmpty())
        return id to key
    }

    suspend fun saveJSearchApiKey(key: String) {
        val clean = key.trim()
        dataStore.edit {
            if (clean.isBlank()) {
                it.remove(KEY_JSEARCH_API_KEY)
                it.remove(KEY_JSEARCH_LAST4)
            } else {
                it[KEY_JSEARCH_API_KEY] = secretCipher.encrypt(clean)
                it[KEY_JSEARCH_LAST4] = clean.takeLast(4)
            }
        }
    }

    suspend fun getJSearchApiKey(): String {
        val enc = dataStore.data.first()[KEY_JSEARCH_API_KEY].orEmpty()
        return secretCipher.decrypt(enc)
    }

    suspend fun canConsumeDailyQuota(source: JobSourceType, maxPerDay: Int): Boolean {
        val today = LocalDate.now().toString()
        val keyDate = stringPreferencesKey("quota_date_${source.name}")
        val keyCount = intPreferencesKey("quota_count_${source.name}")
        val prefs = dataStore.data.first()
        val savedDate = prefs[keyDate]
        val current = if (savedDate == today) (prefs[keyCount] ?: 0) else 0
        return current < maxPerDay
    }

    suspend fun incrementDailyQuota(source: JobSourceType, calls: Int = 1) {
        val today = LocalDate.now().toString()
        val keyDate = stringPreferencesKey("quota_date_${source.name}")
        val keyCount = intPreferencesKey("quota_count_${source.name}")
        dataStore.edit { prefs ->
            val savedDate = prefs[keyDate]
            val current = if (savedDate == today) (prefs[keyCount] ?: 0) else 0
            prefs[keyDate] = today
            prefs[keyCount] = current + calls
        }
    }

    suspend fun getDailyQuotaUsed(source: JobSourceType): Int {
        val today = LocalDate.now().toString()
        val keyDate = stringPreferencesKey("quota_date_${source.name}")
        val keyCount = intPreferencesKey("quota_count_${source.name}")
        val prefs = dataStore.data.first()
        return if (prefs[keyDate] == today) (prefs[keyCount] ?: 0) else 0
    }

    suspend fun clearAll() {
        dataStore.edit { it.clear() }
    }

    companion object {
        private val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        private val KEY_DEMO_MODE = booleanPreferencesKey("demo_mode")
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_DAILY_HOUR = intPreferencesKey("daily_run_hour")
        private val KEY_DAILY_MINUTE = intPreferencesKey("daily_run_minute")
        private val KEY_GEMINI_MODEL = stringPreferencesKey("gemini_model")
        private val KEY_SRC_ADZUNA = booleanPreferencesKey("src_adzuna")
        private val KEY_SRC_REMOTIVE = booleanPreferencesKey("src_remotive")
        private val KEY_SRC_GREENHOUSE = booleanPreferencesKey("src_greenhouse")
        private val KEY_SRC_LEVER = booleanPreferencesKey("src_lever")
        private val KEY_SRC_ASHBY = booleanPreferencesKey("src_ashby")
        private val KEY_SRC_ARBEITNOW = booleanPreferencesKey("src_arbeitnow")
        private val KEY_SRC_JSEARCH = booleanPreferencesKey("src_jsearch")
        private val KEY_COMPANY_BOARDS = stringPreferencesKey("company_boards_json")
        private val KEY_GEMINI_API_KEY = stringPreferencesKey("enc_gemini_api_key")
        private val KEY_ADZUNA_APP_ID = stringPreferencesKey("enc_adzuna_app_id")
        private val KEY_ADZUNA_APP_KEY = stringPreferencesKey("enc_adzuna_app_key")
        private val KEY_JSEARCH_API_KEY = stringPreferencesKey("enc_jsearch_api_key")
        private val KEY_GEMINI_LAST4 = stringPreferencesKey("last4_gemini_api_key")
        private val KEY_ADZUNA_ID_LAST4 = stringPreferencesKey("last4_adzuna_app_id")
        private val KEY_ADZUNA_KEY_LAST4 = stringPreferencesKey("last4_adzuna_app_key")
        private val KEY_JSEARCH_LAST4 = stringPreferencesKey("last4_jsearch_api_key")
    }
}
