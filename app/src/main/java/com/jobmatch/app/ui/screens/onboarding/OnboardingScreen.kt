package com.jobmatch.app.ui.screens.onboarding

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jobmatch.app.domain.model.WorkMode
import com.jobmatch.app.ui.components.JobMatchLogo

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            var displayName: String? = null
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIdx >= 0 && cursor.moveToFirst()) {
                    displayName = cursor.getString(nameIdx)
                }
            }
            viewModel.importResumeUri(context, uri, displayName)
        }
    }

    LaunchedEffect(state.completed) {
        if (state.completed) onFinished()
    }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                JobMatchLogo(size = 48.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Welcome to JobMatch",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "Private, on-device job matching & application prep",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Try Demo Mode Instantly",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "Explore JobMatch with sample India & remote Android jobs, deterministic scoring, tracker, and answer bank — no API keys needed.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Button(
                        onClick = viewModel::startDemoMode,
                        enabled = !state.isLoading,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (state.isLoading) "Loading..." else "Launch Demo Mode")
                    }
                }
            }

            Text(
                text = "Or import your resume",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = {
                        filePicker.launch(
                            arrayOf(
                                "application/pdf",
                                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                "text/plain"
                            )
                        )
                    },
                    enabled = !state.isLoading
                ) {
                    Icon(Icons.Outlined.UploadFile, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Upload PDF / DOCX")
                }
                OutlinedButton(
                    onClick = viewModel::parseCurrentResumeText,
                    enabled = !state.isLoading && state.resumeText.isNotBlank()
                ) {
                    Text("Parse Pasted Text")
                }
            }

            state.uploadedFileName?.let { file ->
                Text("Loaded file: $file", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            state.statusMessage?.let { msg ->
                Text(msg, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            }
            state.errorMessage?.let { err ->
                Text(err, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
            }

            OutlinedTextField(
                value = state.resumeText,
                onValueChange = viewModel::updateResumeText,
                label = { Text("Resume text (paste or extracted from PDF/DOCX)") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 4,
                maxLines = 8
            )

            OutlinedTextField(
                value = state.fullName,
                onValueChange = viewModel::updateFullName,
                label = { Text("Full name (kept on phone, stripped before AI)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = state.targetRolesInput,
                onValueChange = viewModel::updateTargetRoles,
                label = { Text("Target roles (comma-separated)") },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = state.skillsInput,
                onValueChange = viewModel::updateSkills,
                label = { Text("Key skills (comma-separated)") },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = state.locationsInput,
                onValueChange = viewModel::updateLocations,
                label = { Text("Preferred locations (default India)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Text(
                text = "Years of experience: ${state.yearsOfExperience} yrs",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Slider(
                value = state.yearsOfExperience.toFloat(),
                onValueChange = { viewModel.updateYears(it.toInt()) },
                valueRange = 0f..20f
            )

            Text(
                text = "Work mode preferences",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(WorkMode.REMOTE, WorkMode.HYBRID, WorkMode.ONSITE).forEach { mode ->
                    FilterChip(
                        selected = state.selectedWorkModes.contains(mode),
                        onClick = { viewModel.toggleWorkMode(mode) },
                        label = { Text(mode.label) }
                    )
                }
            }

            Text(
                text = "Minimum match score alert threshold: ${state.minMatchScore}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Slider(
                value = state.minMatchScore.toFloat(),
                onValueChange = { viewModel.updateMinScore(it.toInt()) },
                valueRange = 0f..95f
            )

            Button(
                onClick = viewModel::saveAndContinue,
                enabled = !state.isLoading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Profile & Continue")
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
