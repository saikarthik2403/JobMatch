package com.jobmatch.app.ui.screens.onboarding

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jobmatch.app.core.datastore.PreferencesRepository
import com.jobmatch.app.data.repository.JobRepository
import com.jobmatch.app.data.repository.ProfileRepository
import com.jobmatch.app.domain.model.EducationItem
import com.jobmatch.app.domain.model.ExperienceItem
import com.jobmatch.app.domain.model.UserProfile
import com.jobmatch.app.domain.model.WorkMode
import com.jobmatch.app.domain.resume.ResumeParser
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class OnboardingUiState(
    val resumeText: String = "",
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val links: List<String> = emptyList(),
    val summary: String = "",
    val targetRolesInput: String = "Android Engineer, Kotlin Developer",
    val skillsInput: String = "",
    val yearsOfExperience: Int = 2,
    val locationsInput: String = "India",
    val selectedWorkModes: Set<WorkMode> = setOf(WorkMode.REMOTE, WorkMode.HYBRID, WorkMode.ONSITE),
    val minMatchScore: Int = 60,
    val parsedExperiences: List<ExperienceItem> = emptyList(),
    val parsedEducation: List<EducationItem> = emptyList(),
    val parsedTitles: List<String> = emptyList(),
    val uploadedFileName: String? = null,
    val isLoading: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val completed: Boolean = false
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val jobRepository: JobRepository,
    private val preferencesRepository: PreferencesRepository,
    private val resumeParser: ResumeParser
) : ViewModel() {

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    fun updateResumeText(text: String) = _uiState.update { it.copy(resumeText = text, errorMessage = null) }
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

    fun importResumeUri(context: Context, uri: Uri, displayName: String?) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = "Reading resume file...") }
            val result = withContext(Dispatchers.IO) {
                resumeParser.extractTextFromUri(context, uri)
            }
            result.onSuccess { text ->
                applyParsedResume(text, displayName)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        statusMessage = null,
                        errorMessage = "Could not parse file: ${err.message ?: "Unknown error"}"
                    )
                }
            }
        }
    }

    fun parseCurrentResumeText() {
        val raw = _uiState.value.resumeText
        if (raw.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Paste your resume text or pick a PDF/DOCX file first.") }
            return
        }
        applyParsedResume(raw, _uiState.value.uploadedFileName)
    }

    private fun applyParsedResume(text: String, fileName: String?) {
        val parsed = resumeParser.parseResumeText(text)
        _uiState.update { state ->
            state.copy(
                resumeText = text,
                uploadedFileName = fileName,
                fullName = parsed.fullName.ifBlank { state.fullName },
                email = parsed.email,
                phone = parsed.phone,
                links = parsed.links,
                summary = parsed.summary,
                skillsInput = parsed.skills.joinToString(", ").ifBlank { state.skillsInput },
                targetRolesInput = parsed.targetRoles.joinToString(", ").ifBlank { state.targetRolesInput },
                yearsOfExperience = if (parsed.yearsOfExperience > 0) parsed.yearsOfExperience else state.yearsOfExperience,
                locationsInput = if (parsed.location.isNotBlank()) "${parsed.location}, India" else state.locationsInput,
                parsedExperiences = parsed.experiences,
                parsedEducation = parsed.education,
                parsedTitles = parsed.titles,
                isLoading = false,
                errorMessage = null,
                statusMessage = "Extracted ${parsed.skills.size} skills, ${parsed.experiences.size} roles, ${parsed.education.size} education entries"
            )
        }
    }

    fun startDemoMode() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, statusMessage = null, errorMessage = null) }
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
                email = s.email.trim(),
                phone = s.phone.trim(),
                location = s.locationsInput.split(",").firstOrNull()?.trim().orEmpty().ifBlank { "India" },
                links = s.links,
                summary = s.summary,
                targetRoles = s.targetRolesInput.split(",").map { it.trim() }.filter { it.isNotBlank() },
                skills = s.skillsInput.split(",").map { it.trim() }.filter { it.isNotBlank() },
                titles = s.parsedTitles,
                yearsOfExperience = s.yearsOfExperience,
                preferredLocations = s.locationsInput.split(",").map { it.trim() }.filter { it.isNotBlank() }
                    .ifEmpty { listOf("India") },
                preferredWorkModes = s.selectedWorkModes,
                minMatchScore = s.minMatchScore,
                experiences = s.parsedExperiences,
                education = s.parsedEducation,
                rawResumeText = s.resumeText.trim()
            )
            profileRepository.saveProfile(profile)
            preferencesRepository.setDemoMode(false)
            preferencesRepository.setOnboardingCompleted(true)
            _uiState.update { it.copy(isLoading = false, completed = true) }
        }
    }
}
