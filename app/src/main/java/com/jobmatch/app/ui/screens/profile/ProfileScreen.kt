package com.jobmatch.app.ui.screens.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jobmatch.app.ui.components.EmptyStateView

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onBack: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val profile = state.profile

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Profile & Resume") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        if (profile == null) {
            EmptyStateView(
                title = "No profile yet",
                subtitle = "Complete onboarding or launch Demo Mode from Today.",
                modifier = Modifier.padding(padding)
            )
            return@Scaffold
        }

        var fullName by remember(profile.updatedAtEpochMs) { mutableStateOf(profile.fullName) }
        var email by remember(profile.updatedAtEpochMs) { mutableStateOf(profile.email) }
        var phone by remember(profile.updatedAtEpochMs) { mutableStateOf(profile.phone) }
        var location by remember(profile.updatedAtEpochMs) { mutableStateOf(profile.location) }
        var summary by remember(profile.updatedAtEpochMs) { mutableStateOf(profile.summary) }
        var skillsCsv by remember(profile.updatedAtEpochMs) { mutableStateOf(profile.skills.joinToString(", ")) }
        var targetRolesCsv by remember(profile.updatedAtEpochMs) { mutableStateOf(profile.targetRoles.joinToString(", ")) }
        var titlesCsv by remember(profile.updatedAtEpochMs) { mutableStateOf(profile.titles.joinToString(", ")) }
        var yearsStr by remember(profile.updatedAtEpochMs) { mutableStateOf(profile.yearsOfExperience.toString()) }
        var minScoreStr by remember(profile.updatedAtEpochMs) { mutableStateOf(profile.minMatchScore.toString()) }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Contact info stays on your phone and is removed before any Gemini AI call.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Full Name") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Location") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = summary, onValueChange = { summary = it }, label = { Text("Summary") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = targetRolesCsv, onValueChange = { targetRolesCsv = it }, label = { Text("Target Roles (comma-separated)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = titlesCsv, onValueChange = { titlesCsv = it }, label = { Text("Past Job Titles (comma-separated)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = skillsCsv, onValueChange = { skillsCsv = it }, label = { Text("Skills (comma-separated)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = yearsStr, onValueChange = { yearsStr = it.filter(Char::isDigit) }, label = { Text("Years of Experience") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = minScoreStr, onValueChange = { minScoreStr = it.filter(Char::isDigit) }, label = { Text("Min Match Score") }, modifier = Modifier.fillMaxWidth())

            Button(
                onClick = {
                    viewModel.saveEdits(
                        fullName = fullName,
                        email = email,
                        phone = phone,
                        location = location,
                        summary = summary,
                        skillsCsv = skillsCsv,
                        targetRolesCsv = targetRolesCsv,
                        titlesCsv = titlesCsv,
                        years = yearsStr.toIntOrNull() ?: profile.yearsOfExperience,
                        minScore = minScoreStr.toIntOrNull() ?: profile.minMatchScore
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Profile")
            }

            state.statusMessage?.let { msg ->
                Text(msg, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
            }

            if (profile.experiences.isNotEmpty()) {
                Card {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Experience", style = MaterialTheme.typography.titleMedium)
                        profile.experiences.forEach { exp ->
                            Text("${exp.title} • ${exp.company} (${exp.duration})", style = MaterialTheme.typography.bodyMedium)
                            exp.bullets.forEach { b ->
                                Text("  • $b", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            if (profile.education.isNotEmpty()) {
                Card {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Education", style = MaterialTheme.typography.titleMedium)
                        profile.education.forEach { edu ->
                            Text("${edu.degree} — ${edu.institution} (${edu.year})", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}
