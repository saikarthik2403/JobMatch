package com.jobmatch.app.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jobmatch.app.core.datastore.AppSettings
import com.jobmatch.app.core.datastore.PreferencesRepository
import com.jobmatch.app.core.datastore.ThemeMode
import com.jobmatch.app.data.repository.JobRepository
import com.jobmatch.app.domain.model.JobSourceType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val statusMessage: String? = null,
    val dataCleared: Boolean = false
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val jobRepository: JobRepository
) : ViewModel() {

    private val statusMessage = MutableStateFlow<String?>(null)
    private val dataCleared = MutableStateFlow(false)

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesRepository.settingsFlow,
        statusMessage,
        dataCleared
    ) { settings, msg, cleared ->
        SettingsUiState(settings = settings, statusMessage = msg, dataCleared = cleared)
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

    fun saveAdzunaKeys(appId: String, appKey: String) {
        viewModelScope.launch {
            preferencesRepository.saveAdzunaCredentials(appId, appKey)
            statusMessage.value = "Adzuna credentials encrypted & saved"
        }
    }

    fun saveJSearchKey(key: String) {
        viewModelScope.launch {
            preferencesRepository.saveJSearchApiKey(key)
            statusMessage.value = "JSearch key encrypted & saved"
        }
    }

    fun toggleSource(source: JobSourceType, enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setSourceEnabled(source, enabled)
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
            statusMessage.value = "Daily sync time updated to %02d:%02d".format(hour, minute)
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

    fun deleteAllData() {
        viewModelScope.launch {
            jobRepository.deleteAllUserData()
            dataCleared.value = true
        }
    }
}
