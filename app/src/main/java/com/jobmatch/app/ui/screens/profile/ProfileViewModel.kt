package com.jobmatch.app.ui.screens.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jobmatch.app.data.repository.ProfileRepository
import com.jobmatch.app.domain.model.UserProfile
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileUiState(
    val profile: UserProfile? = null,
    val statusMessage: String? = null
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val profileRepository: ProfileRepository
) : ViewModel() {

    private val statusMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<ProfileUiState> = combine(
        profileRepository.observeProfile(),
        statusMessage
    ) { profile, msg ->
        ProfileUiState(profile = profile, statusMessage = msg)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ProfileUiState()
    )

    fun saveEdits(
        fullName: String,
        email: String,
        phone: String,
        location: String,
        summary: String,
        skillsCsv: String,
        targetRolesCsv: String,
        titlesCsv: String,
        years: Int,
        minScore: Int
    ) {
        viewModelScope.launch {
            val base = uiState.value.profile ?: UserProfile()
            val updated = base.copy(
                fullName = fullName.trim(),
                email = email.trim(),
                phone = phone.trim(),
                location = location.trim(),
                summary = summary.trim(),
                skills = skillsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() },
                targetRoles = targetRolesCsv.split(",").map { it.trim() }.filter { it.isNotBlank() },
                titles = titlesCsv.split(",").map { it.trim() }.filter { it.isNotBlank() },
                yearsOfExperience = years.coerceIn(0, 40),
                minMatchScore = minScore.coerceIn(0, 100)
            )
            profileRepository.saveProfile(updated)
            statusMessage.value = "Profile saved"
        }
    }

    fun clearStatus() {
        statusMessage.value = null
    }
}
