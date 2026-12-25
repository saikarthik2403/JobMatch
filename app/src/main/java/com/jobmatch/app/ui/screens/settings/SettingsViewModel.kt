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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

sealed interface KeyTestState {
    data object Idle : KeyTestState
    data object Testing : KeyTestState
    data class Success(val message: String) : KeyTestState
    data class Error(val message: String) : KeyTestState
}

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val availableModels: List<GeminiModelOption> = emptyList(),
    val geminiKeyState: KeyTestState = KeyTestState.Idle,
    val adzunaKeyState: KeyTestState = KeyTestState.Idle,
    val jsearchKeyState: KeyTestState = KeyTestState.Idle,
    val modelsLoading: Boolean = false,
    val modelsError: String? = null,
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
    private val geminiKeyState = MutableStateFlow<KeyTestState>(KeyTestState.Idle)
    private val adzunaKeyState = MutableStateFlow<KeyTestState>(KeyTestState.Idle)
    private val jsearchKeyState = MutableStateFlow<KeyTestState>(KeyTestState.Idle)
    private val modelsLoading = MutableStateFlow(false)
    private val modelsError = MutableStateFlow<String?>(null)
    private val statusMessage = MutableStateFlow<String?>(null)
    private val dataCleared = MutableStateFlow(false)

    private val keyStatesFlow = combine(
        geminiKeyState,
        adzunaKeyState,
        jsearchKeyState,
        modelsLoading,
        modelsError
    ) { gem, adz, js, loading, modErr ->
        KeyStatesBundle(gem, adz, js, loading, modErr)
    }

    private data class KeyStatesBundle(
        val gemini: KeyTestState,
        val adzuna: KeyTestState,
        val jsearch: KeyTestState,
        val modelsLoading: Boolean,
        val modelsError: String?
    )

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesRepository.settingsFlow,
        availableModels,
        keyStatesFlow,
        statusMessage,
        dataCleared
    ) { settings, models, keys, msg, cleared ->
        val anyTesting = keys.gemini == KeyTestState.Testing ||
            keys.adzuna == KeyTestState.Testing ||
            keys.jsearch == KeyTestState.Testing ||
            keys.modelsLoading
        SettingsUiState(
            settings = settings,
            availableModels = models,
            geminiKeyState = keys.gemini,
            adzunaKeyState = keys.adzuna,
            jsearchKeyState = keys.jsearch,
            modelsLoading = keys.modelsLoading,
            modelsError = keys.modelsError,
            statusMessage = msg,
            isTesting = anyTesting,
            dataCleared = cleared
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SettingsUiState()
    )

    fun saveGeminiKey(key: String) {
        if (key.isBlank()) return
        viewModelScope.launch {
            preferencesRepository.saveGeminiApiKey(key)
            geminiKeyState.value = KeyTestState.Success("Saved securely (••••${key.trim().takeLast(4)})")
        }
    }

    fun removeGeminiKey() {
        viewModelScope.launch {
            preferencesRepository.saveGeminiApiKey("")
            geminiKeyState.value = KeyTestState.Idle
        }
    }

    fun testGeminiConnection(inputKey: String) {
        viewModelScope.launch {
            geminiKeyState.value = KeyTestState.Testing
            val key = inputKey.trim().ifBlank { preferencesRepository.getGeminiApiKey() }
            if (key.isBlank()) {
                geminiKeyState.value = KeyTestState.Error("Enter or save your Gemini API key first")
                return@launch
            }
            val model = uiState.value.settings.selectedGeminiModel
            geminiService.testConnection(key, model)
                .onSuccess { msg -> geminiKeyState.value = KeyTestState.Success(msg) }
                .onFailure { err ->
                    geminiKeyState.value = KeyTestState.Error(err.message ?: "Gemini connection failed")
                }
        }
    }

    fun loadFreeTierGeminiModels(inputKey: String) {
        viewModelScope.launch {
            modelsLoading.value = true
            modelsError.value = null
            val key = inputKey.trim().ifBlank { preferencesRepository.getGeminiApiKey() }
            if (key.isBlank()) {
                modelsError.value = "Enter or save your Gemini API key to load models"
                modelsLoading.value = false
                return@launch
            }
            geminiService.listFreeTierModels(key)
                .onSuccess { list ->
                    availableModels.value = list
                    statusMessage.value = "Loaded ${list.size} free-tier Gemini models"
                }
                .onFailure { err ->
                    modelsError.value = err.message ?: "Failed to load models"
                }
            modelsLoading.value = false
        }
    }

    fun selectGeminiModel(modelId: String) {
        viewModelScope.launch {
            preferencesRepository.setSelectedGeminiModel(modelId)
            statusMessage.value = "Selected model: $modelId"
        }
    }

    fun saveAdzunaKeys(appId: String, appKey: String) {
        if (appId.isBlank() || appKey.isBlank()) return
        viewModelScope.launch {
            preferencesRepository.saveAdzunaCredentials(appId, appKey)
            adzunaKeyState.value = KeyTestState.Success("Saved securely (ID ••••${appId.trim().takeLast(4)})")
        }
    }

    fun removeAdzunaKeys() {
        viewModelScope.launch {
            preferencesRepository.saveAdzunaCredentials("", "")
            adzunaKeyState.value = KeyTestState.Idle
        }
    }

    fun testAdzunaConnection(inputAppId: String, inputAppKey: String) {
        viewModelScope.launch {
            adzunaKeyState.value = KeyTestState.Testing
            val (id, key) = if (inputAppId.isNotBlank() && inputAppKey.isNotBlank()) {
                inputAppId.trim() to inputAppKey.trim()
            } else {
                preferencesRepository.getAdzunaCredentials()
            }
            if (id.isBlank() || key.isBlank()) {
                adzunaKeyState.value = KeyTestState.Error("Enter or save Adzuna App ID & App Key first")
                return@launch
            }
            adzunaSource.testCredentials(id, key)
                .onSuccess { count ->
                    adzunaKeyState.value = KeyTestState.Success("Connected: $count sample India jobs returned")
                }
                .onFailure { err ->
                    adzunaKeyState.value = KeyTestState.Error(err.message ?: "Adzuna connection failed")
                }
        }
    }

    fun saveJSearchKey(key: String) {
        if (key.isBlank()) return
        viewModelScope.launch {
            preferencesRepository.saveJSearchApiKey(key)
            jsearchKeyState.value = KeyTestState.Success("Saved securely (••••${key.trim().takeLast(4)})")
        }
    }

    fun removeJSearchKey() {
        viewModelScope.launch {
            preferencesRepository.saveJSearchApiKey("")
            jsearchKeyState.value = KeyTestState.Idle
        }
    }

    fun testJSearchConnection(inputKey: String) {
        viewModelScope.launch {
            jsearchKeyState.value = KeyTestState.Testing
            val key = inputKey.trim().ifBlank { preferencesRepository.getJSearchApiKey() }
            if (key.isBlank()) {
                jsearchKeyState.value = KeyTestState.Error("Enter or save JSearch key first")
                return@launch
            }
            jSearchSource.testKey(key)
                .onSuccess { count -> jsearchKeyState.value = KeyTestState.Success("Connected: $count jobs returned") }
                .onFailure { err ->
                    jsearchKeyState.value = KeyTestState.Error(err.message ?: "JSearch connection failed")
                }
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
                val outFile = withContext(Dispatchers.IO) {
                    File(context.cacheDir, "jobmatch_export.json").apply { writeText(jsonText) }
                }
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
