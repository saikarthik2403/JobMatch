package com.jobmatch.app.ui.screens.settings

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jobmatch.app.core.datastore.AppSettings
import com.jobmatch.app.core.datastore.PreferencesRepository
import com.jobmatch.app.core.datastore.ThemeMode
import com.jobmatch.app.data.remote.adzuna.AdzunaSource
import com.jobmatch.app.data.remote.gemini.GeminiModelOption
import com.jobmatch.app.data.remote.gemini.GeminiService
import com.jobmatch.app.data.remote.jsearch.JSearchSource
import com.jobmatch.app.data.repository.JobRepository
import com.jobmatch.app.domain.model.CompanyBoardConfig
import com.jobmatch.app.domain.model.JobSourceType
import com.jobmatch.app.worker.WorkScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val availableModels: List<GeminiModelOption> = emptyList(),
    val statusMessage: String? = null,
    val isTesting: Boolean = false,
    val dataCleared: Boolean = false
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val jobRepository: JobRepository,
    private val adzunaSource: AdzunaSource,
    private val geminiService: GeminiService,
    private val jSearchSource: JSearchSource,
    private val workScheduler: WorkScheduler
) : ViewModel() {

    private val availableModels = MutableStateFlow<List<GeminiModelOption>>(emptyList())
    private val statusMessage = MutableStateFlow<String?>(null)
    private val isTesting = MutableStateFlow(false)
    private val dataCleared = MutableStateFlow(false)

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesRepository.settingsFlow,
        availableModels,
        statusMessage,
        isTesting,
        dataCleared
    ) { settings, models, msg, testing, cleared ->
        SettingsUiState(
            settings = settings,
            availableModels = models,
            statusMessage = msg,
            isTesting = testing,
            dataCleared = cleared
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SettingsUiState()
    )

    fun saveGeminiKey(key: String) {
        viewModelScope.launch {
            preferencesRepository.saveGeminiApiKey(key)
            statusMessage.value = "Gemini key encrypted & saved in Android Keystore"
        }
    }

    fun testGeminiConnection(inputKey: String) {
        viewModelScope.launch {
            isTesting.value = true
            val key = inputKey.trim().ifBlank { preferencesRepository.getGeminiApiKey() }
            if (key.isBlank()) {
                statusMessage.value = "Enter or save your Gemini API key first"
                isTesting.value = false
                return@launch
            }
            val model = uiState.value.settings.selectedGeminiModel
            geminiService.testConnection(key, model)
                .onSuccess { msg -> statusMessage.value = msg }
                .onFailure { err -> statusMessage.value = "Gemini test failed: ${err.message}" }
            isTesting.value = false
        }
    }

    fun loadFreeTierGeminiModels(inputKey: String) {
        viewModelScope.launch {
            isTesting.value = true
            val key = inputKey.trim().ifBlank { preferencesRepository.getGeminiApiKey() }
            if (key.isBlank()) {
                statusMessage.value = "Enter or save your Gemini API key to load models"
                isTesting.value = false
                return@launch
            }
            geminiService.listFreeTierModels(key)
                .onSuccess { list ->
                    availableModels.value = list
                    statusMessage.value = "Loaded ${list.size} free-tier Gemini models"
                }
                .onFailure { err ->
                    statusMessage.value = "Failed to load models: ${err.message}"
                }
            isTesting.value = false
        }
    }

    fun selectGeminiModel(modelId: String) {
        viewModelScope.launch {
            preferencesRepository.setSelectedGeminiModel(modelId)
            statusMessage.value = "Selected Gemini model: $modelId"
        }
    }

    fun saveAdzunaKeys(appId: String, appKey: String) {
        viewModelScope.launch {
            preferencesRepository.saveAdzunaCredentials(appId, appKey)
            statusMessage.value = "Adzuna credentials encrypted & saved"
        }
    }

    fun testAdzunaConnection(inputAppId: String, inputAppKey: String) {
        viewModelScope.launch {
            isTesting.value = true
            val (id, key) = if (inputAppId.isNotBlank() && inputAppKey.isNotBlank()) {
                inputAppId.trim() to inputAppKey.trim()
            } else {
                preferencesRepository.getAdzunaCredentials()
            }
            if (id.isBlank() || key.isBlank()) {
                statusMessage.value = "Enter or save Adzuna App ID & Key first"
                isTesting.value = false
                return@launch
            }
            adzunaSource.testCredentials(id, key)
                .onSuccess { count ->
                    statusMessage.value = "Adzuna test OK: received $count sample India jobs"
                }
                .onFailure { err ->
                    statusMessage.value = "Adzuna test failed: ${err.message}"
                }
            isTesting.value = false
        }
    }

    fun saveJSearchKey(key: String) {
        viewModelScope.launch {
            preferencesRepository.saveJSearchApiKey(key)
            statusMessage.value = "JSearch key encrypted & saved"
        }
    }

    fun testJSearchConnection(inputKey: String) {
        viewModelScope.launch {
            isTesting.value = true
            val key = inputKey.trim().ifBlank { preferencesRepository.getJSearchApiKey() }
            if (key.isBlank()) {
                statusMessage.value = "Enter or save JSearch key first"
                isTesting.value = false
                return@launch
            }
            jSearchSource.testKey(key)
                .onSuccess { count -> statusMessage.value = "JSearch test OK: received $count jobs" }
                .onFailure { err -> statusMessage.value = "JSearch test failed: ${err.message}" }
            isTesting.value = false
        }
    }

    fun toggleSource(source: JobSourceType, enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setSourceEnabled(source, enabled)
        }
    }

    fun toggleCompanyBoard(board: CompanyBoardConfig) {
        viewModelScope.launch {
            val updated = uiState.value.settings.companyBoards.map {
                if (it.ats == board.ats && it.slug == board.slug) it.copy(enabled = !it.enabled) else it
            }
            preferencesRepository.saveCompanyBoards(updated)
        }
    }

    fun addCompanyBoard(ats: JobSourceType, slug: String, displayName: String) {
        val cleanSlug = slug.trim().lowercase()
        if (cleanSlug.isBlank()) return
        viewModelScope.launch {
            val existing = uiState.value.settings.companyBoards
            if (existing.any { it.ats == ats && it.slug == cleanSlug }) {
                statusMessage.value = "Company board already exists"
                return@launch
            }
            val added = CompanyBoardConfig(
                ats = ats,
                slug = cleanSlug,
                displayName = displayName.trim().ifBlank { cleanSlug.replaceFirstChar { it.uppercase() } },
                enabled = true
            )
            preferencesRepository.saveCompanyBoards(existing + added)
            statusMessage.value = "Added ${added.displayName} (${ats.displayName})"
        }
    }

    fun removeCompanyBoard(board: CompanyBoardConfig) {
        viewModelScope.launch {
            val updated = uiState.value.settings.companyBoards.filterNot {
                it.ats == board.ats && it.slug == board.slug
            }
            preferencesRepository.saveCompanyBoards(updated)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(mode)
        }
    }

    fun setDailyRunTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            preferencesRepository.setDailyRunTime(hour, minute)
            workScheduler.scheduleDailySync(hour, minute)
            statusMessage.value = "Daily sync scheduled for %02d:%02d".format(hour, minute)
        }
    }

    fun toggleDemoMode(enabled: Boolean) {
        viewModelScope.launch {
            if (enabled) {
                jobRepository.enableDemoModeAndSeed()
                statusMessage.value = "Demo Mode enabled"
            } else {
                preferencesRepository.setDemoMode(false)
                statusMessage.value = "Demo Mode disabled"
            }
        }
    }

    fun exportData(context: Context) {
        viewModelScope.launch {
            runCatching {
                val jsonText = jobRepository.exportAllDataJson()
                val outFile = File(context.cacheDir, "jobmatch_export.json")
                outFile.writeText(jsonText)
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "application/json"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(share, "Export JobMatch Data"))
                statusMessage.value = "Export ready: jobmatch_export.json"
            }.onFailure { err ->
                statusMessage.value = "Export failed: ${err.message}"
            }
        }
    }

    fun deleteAllData() {
        viewModelScope.launch {
            jobRepository.deleteAllUserData()
            dataCleared.value = true
        }
    }
}
