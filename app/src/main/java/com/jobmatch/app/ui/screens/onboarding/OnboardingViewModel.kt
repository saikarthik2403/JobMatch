package com.jobmatch.app.ui.screens.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jobmatch.app.core.datastore.PreferencesRepository
import com.jobmatch.app.data.repository.JobRepository
import com.jobmatch.app.data.repository.ProfileRepository
import com.jobmatch.app.domain.model.UserProfile
import com.jobmatch.app.domain.model.WorkMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class OnboardingUiState(
    val resumeText: String = "",
    val fullName: String = "",
    val targetRolesInput: String = "Android Engineer, Kotlin Developer",
    val skillsInput: String = "Kotlin, Jetpack Compose, Android, Coroutines, Room",
    val yearsOfExperience: Int = 3,
    val locationsInput: String = "India, Remote",
    val selectedWorkModes: Set<WorkMode> = setOf(WorkMode.REMOTE, WorkMode.HYBRID, WorkMode.ONSITE),
    val minMatchScore: Int = 60,
    val isLoading: Boolean = false,
    val statusMessage: String? = null,
    val completed: Boolean = false
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val jobRepository: JobRepository,
    private val preferencesRepository: PreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    fun updateResumeText(text: String) = _uiState.update { it.copy(resumeText = text) }
    fun updateFullName(name: String) = _uiState.update { it.copy(fullName = name) }
    fun updateTargetRoles(roles: String) = _uiState.update { it.copy(targetRolesInput = roles) }
    fun updateSkills(skills: String) = _uiState.update { it.copy(skillsInput = skills) }
    fun updateYears(years: Int) = _uiState.update { it.copy(yearsOfExperience = years.coerceIn(0, 40)) }
    fun updateLocations(locations: String) = _uiState.update { it.copy(locationsInput = locations) }
    fun updateMinScore(score: Int) = _uiState.update { it.copy(minMatchScore = score.coerceIn(0, 100)) }

    fun toggleWorkMode(mode: WorkMode) {
        _uiState.update { state ->
            val next = state.selectedWorkModes.toMutableSet()
            if (next.contains(mode) && next.size > 1) next.remove(mode) else next.add(mode)
            state.copy(selectedWorkModes = next)
        }
    }

    fun startDemoMode() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, statusMessage = null) }
            jobRepository.enableDemoModeAndSeed()
            _uiState.update { it.copy(isLoading = false, completed = true) }
        }
    }

    fun saveAndContinue() {
        val s = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val profile = UserProfile(
                fullName = s.fullName.trim(),
                targetRoles = s.targetRolesInput.split(",").map { it.trim() }.filter { it.isNotBlank() },
                skills = s.skillsInput.split(",").map { it.trim() }.filter { it.isNotBlank() },
                yearsOfExperience = s.yearsOfExperience,
                preferredLocations = s.locationsInput.split(",").map { it.trim() }.filter { it.isNotBlank() }
                    .ifEmpty { listOf("India") },
                preferredWorkModes = s.selectedWorkModes,
                minMatchScore = s.minMatchScore,
                rawResumeText = s.resumeText.trim()
            )
            profileRepository.saveProfile(profile)
            preferencesRepository.setDemoMode(false)
            preferencesRepository.setOnboardingCompleted(true)
            _uiState.update { it.copy(isLoading = false, completed = true) }
        }
    }
}
