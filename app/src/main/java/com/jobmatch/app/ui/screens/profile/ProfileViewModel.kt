package com.jobmatch.app.ui.screens.profile

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jobmatch.app.core.util.TextSanitizer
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
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject

data class ProfileUiState(
    val profile: UserProfile? = null,
    val sanitizedPreview: String = "",
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val isParsing: Boolean = false
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val jobRepository: JobRepository,
    private val resumeParser: ResumeParser
) : ViewModel() {

    private val statusMessage = MutableStateFlow<String?>(null)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val isParsing = MutableStateFlow(false)

    val uiState: StateFlow<ProfileUiState> = combine(
        profileRepository.observeProfile(),
        statusMessage,
        errorMessage,
        isParsing
    ) { profile, msg, err, parsing ->
        val preview = if (profile != null && profile.rawResumeText.isNotBlank()) {
            TextSanitizer.stripPiiForAi(profile.rawResumeText, profile.fullName, profile.links)
        } else {
            ""
        }
        ProfileUiState(
            profile = profile,
            sanitizedPreview = preview,
            statusMessage = msg,
            errorMessage = err,
            isParsing = parsing
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ProfileUiState()
    )

    fun saveAndRescore(
        fullName: String,
        email: String,
        phone: String,
        location: String,
        linksCsv: String,
        summary: String,
        skillsCsv: String,
        targetRolesCsv: String,
        titlesCsv: String,
        preferredLocationsCsv: String,
        preferredWorkModes: Set<WorkMode>,
        years: Int,
        minScore: Int,
        experiences: List<ExperienceItem>,
        education: List<EducationItem>,
        rawResumeText: String
    ) {
        viewModelScope.launch {
            val base = uiState.value.profile ?: UserProfile()
            val updated = base.copy(
                fullName = fullName.trim(),
                email = email.trim(),
                phone = phone.trim(),
                location = location.trim(),
                links = linksCsv.split(",").map { it.trim() }.filter { it.isNotBlank() },
                summary = summary.trim(),
                skills = skillsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() },
                targetRoles = targetRolesCsv.split(",").map { it.trim() }.filter { it.isNotBlank() },
                titles = titlesCsv.split(",").map { it.trim() }.filter { it.isNotBlank() },
                preferredLocations = preferredLocationsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
                    .ifEmpty { listOf("India") },
                preferredWorkModes = preferredWorkModes.ifEmpty { setOf(WorkMode.REMOTE, WorkMode.HYBRID, WorkMode.ONSITE) },
                yearsOfExperience = years.coerceIn(0, 40),
                minMatchScore = minScore.coerceIn(0, 100),
                experiences = experiences,
                education = education,
                rawResumeText = rawResumeText
            )
            profileRepository.saveProfile(updated)
            val rescored = jobRepository.rescoreJobsForProfile(updated)
            errorMessage.value = null
            statusMessage.value = "Profile saved • $rescored job(s) rescored"
        }
    }

    fun importResumeFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            isParsing.value = true
            errorMessage.value = null
            val res = withContext(Dispatchers.IO) {
                resumeParser.extractTextFromUri(context, uri)
            }
            res.onSuccess { text ->
                val parsed = withContext(Dispatchers.Default) {
                    resumeParser.parseResumeText(text, uiState.value.profile)
                }
                profileRepository.saveProfile(parsed)
                val rescored = jobRepository.rescoreJobsForProfile(parsed)
                statusMessage.value = "Resume parsed (${parsed.skills.size} skills) • $rescored job(s) rescored"
            }.onFailure { err ->
                errorMessage.value = "Failed to parse resume: ${err.message}"
            }
            isParsing.value = false
        }
    }

    fun addExperience(title: String, company: String, duration: String, bulletsText: String) {
        val current = uiState.value.profile ?: return
        val newItem = ExperienceItem(
            id = UUID.randomUUID().toString().take(8),
            title = title.trim(),
            company = company.trim(),
            duration = duration.trim(),
            bullets = bulletsText.lines().map { it.trim() }.filter { it.isNotBlank() }
        )
        viewModelScope.launch {
            val updated = current.copy(experiences = current.experiences + newItem)
            profileRepository.saveProfile(updated)
            jobRepository.rescoreJobsForProfile(updated)
            statusMessage.value = "Experience added"
        }
    }

    fun removeExperience(id: String) {
        val current = uiState.value.profile ?: return
        viewModelScope.launch {
            val updated = current.copy(experiences = current.experiences.filterNot { it.id == id })
            profileRepository.saveProfile(updated)
            jobRepository.rescoreJobsForProfile(updated)
        }
    }

    fun addEducation(degree: String, institution: String, year: String) {
        val current = uiState.value.profile ?: return
        val newItem = EducationItem(
            id = UUID.randomUUID().toString().take(8),
            degree = degree.trim(),
            institution = institution.trim(),
            year = year.trim()
        )
        viewModelScope.launch {
            val updated = current.copy(education = current.education + newItem)
            profileRepository.saveProfile(updated)
            statusMessage.value = "Education added"
        }
    }

    fun removeEducation(id: String) {
        val current = uiState.value.profile ?: return
        viewModelScope.launch {
            val updated = current.copy(education = current.education.filterNot { it.id == id })
            profileRepository.saveProfile(updated)
        }
    }
}
