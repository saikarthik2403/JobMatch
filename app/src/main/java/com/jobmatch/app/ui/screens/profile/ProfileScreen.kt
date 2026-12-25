package com.jobmatch.app.ui.screens.profile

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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jobmatch.app.domain.model.WorkMode
import com.jobmatch.app.ui.components.EmptyStateView

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    onBack: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val profile = state.profile
    val context = LocalContext.current

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importResumeFromUri(context, uri)
    }

    var showAddExperience by remember { mutableStateOf(false) }
    var showAddEducation by remember { mutableStateOf(false) }
    var showSanitizedDialog by remember { mutableStateOf(false) }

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
                subtitle = "Upload a resume or launch Demo Mode from Today.",
                modifier = Modifier.padding(padding)
            )
            return@Scaffold
        }

        var fullName by remember(profile.updatedAtEpochMs) { mutableStateOf(profile.fullName) }
        var email by remember(profile.updatedAtEpochMs) { mutableStateOf(profile.email) }
        var phone by remember(profile.updatedAtEpochMs) { mutableStateOf(profile.phone) }
        var location by remember(profile.updatedAtEpochMs) { mutableStateOf(profile.location) }
        var linksCsv by remember(profile.updatedAtEpochMs) { mutableStateOf(profile.links.joinToString(", ")) }
        var summary by remember(profile.updatedAtEpochMs) { mutableStateOf(profile.summary) }
        var skillsCsv by remember(profile.updatedAtEpochMs) { mutableStateOf(profile.skills.joinToString(", ")) }
        var targetRolesCsv by remember(profile.updatedAtEpochMs) { mutableStateOf(profile.targetRoles.joinToString(", ")) }
        var titlesCsv by remember(profile.updatedAtEpochMs) { mutableStateOf(profile.titles.joinToString(", ")) }
        var prefLocsCsv by remember(profile.updatedAtEpochMs) { mutableStateOf(profile.preferredLocations.joinToString(", ")) }
        var workModes by remember(profile.updatedAtEpochMs) { mutableStateOf(profile.preferredWorkModes) }
        var yearsStr by remember(profile.updatedAtEpochMs) { mutableStateOf(profile.yearsOfExperience.toString()) }
        var minScoreStr by remember(profile.updatedAtEpochMs) { mutableStateOf(profile.minMatchScore.toString()) }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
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
                    enabled = !state.isParsing
                ) {
                    Icon(Icons.Outlined.UploadFile, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (state.isParsing) "Parsing..." else "Re-import PDF/DOCX")
                }
                if (state.sanitizedPreview.isNotBlank()) {
                    OutlinedButton(onClick = { showSanitizedDialog = true }) {
                        Text("AI Privacy Preview")
                    }
                }
            }

            Text(
                text = "Contact details stay on your device and are stripped before any Gemini AI call. Saving edits triggers rescoring.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            state.statusMessage?.let { msg ->
                Text(msg, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
            }
            state.errorMessage?.let { err ->
                Text(err, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }

            OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Full Name") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Current Location") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = linksCsv, onValueChange = { linksCsv = it }, label = { Text("Links (comma-separated)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = summary, onValueChange = { summary = it }, label = { Text("Summary") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = targetRolesCsv, onValueChange = { targetRolesCsv = it }, label = { Text("Target Roles (comma-separated)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = titlesCsv, onValueChange = { titlesCsv = it }, label = { Text("Past Titles (comma-separated)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = skillsCsv, onValueChange = { skillsCsv = it }, label = { Text("Skills (comma-separated)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = prefLocsCsv, onValueChange = { prefLocsCsv = it }, label = { Text("Preferred Locations (comma-separated)") }, modifier = Modifier.fillMaxWidth())

            Text("Preferred Work Modes", style = MaterialTheme.typography.labelMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(WorkMode.REMOTE, WorkMode.HYBRID, WorkMode.ONSITE).forEach { mode ->
                    FilterChip(
                        selected = workModes.contains(mode),
                        onClick = {
                            val next = workModes.toMutableSet()
                            if (next.contains(mode) && next.size > 1) next.remove(mode) else next.add(mode)
                            workModes = next
                        },
                        label = { Text(mode.label) }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = yearsStr,
                    onValueChange = { yearsStr = it.filter(Char::isDigit) },
                    label = { Text("Experience (yrs)") },
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = minScoreStr,
                    onValueChange = { minScoreStr = it.filter(Char::isDigit) },
                    label = { Text("Min Score") },
                    modifier = Modifier.weight(1f)
                )
            }

            Button(
                onClick = {
                    viewModel.saveAndRescore(
                        fullName = fullName,
                        email = email,
                        phone = phone,
                        location = location,
                        linksCsv = linksCsv,
                        summary = summary,
                        skillsCsv = skillsCsv,
                        targetRolesCsv = targetRolesCsv,
                        titlesCsv = titlesCsv,
                        preferredLocationsCsv = prefLocsCsv,
                        preferredWorkModes = workModes,
                        years = yearsStr.toIntOrNull() ?: profile.yearsOfExperience,
                        minScore = minScoreStr.toIntOrNull() ?: profile.minMatchScore,
                        experiences = profile.experiences,
                        education = profile.education,
                        rawResumeText = profile.rawResumeText
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Profile & Rescore Jobs")
            }

            Card {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Experience (${profile.experiences.size})", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { showAddExperience = true }) {
                            Icon(Icons.Outlined.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add")
                        }
                    }
                    if (profile.experiences.isEmpty()) {
                        Text("No experience entries parsed yet.", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        profile.experiences.forEach { exp ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${exp.title} • ${exp.company}", style = MaterialTheme.typography.bodyMedium)
                                    if (exp.duration.isNotBlank()) {
                                        Text(exp.duration, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    exp.bullets.forEach { b ->
                                        Text("  • $b", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                IconButton(onClick = { viewModel.removeExperience(exp.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete experience")
                                }
                            }
                        }
                    }
                }
            }

            Card {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Education (${profile.education.size})", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { showAddEducation = true }) {
                            Icon(Icons.Outlined.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add")
                        }
                    }
                    if (profile.education.isEmpty()) {
                        Text("No education entries parsed yet.", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        profile.education.forEach { edu ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = listOf(edu.degree, edu.institution, edu.year).filter { it.isNotBlank() }.joinToString(" • "),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { viewModel.removeEducation(edu.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete education")
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showAddExperience) {
        var title by remember { mutableStateOf("") }
        var company by remember { mutableStateOf("") }
        var duration by remember { mutableStateOf("") }
        var bullets by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddExperience = false },
            title = { Text("Add Experience") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") })
                    OutlinedTextField(value = company, onValueChange = { company = it }, label = { Text("Company") })
                    OutlinedTextField(value = duration, onValueChange = { duration = it }, label = { Text("Duration") })
                    OutlinedTextField(value = bullets, onValueChange = { bullets = it }, label = { Text("Bullets (1 per line)") }, minLines = 3)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.addExperience(title, company, duration, bullets)
                        showAddExperience = false
                    },
                    enabled = title.isNotBlank()
                ) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAddExperience = false }) { Text("Cancel") } }
        )
    }

    if (showAddEducation) {
        var degree by remember { mutableStateOf("") }
        var institution by remember { mutableStateOf("") }
        var year by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddEducation = false },
            title = { Text("Add Education") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = degree, onValueChange = { degree = it }, label = { Text("Degree") })
                    OutlinedTextField(value = institution, onValueChange = { institution = it }, label = { Text("Institution") })
                    OutlinedTextField(value = year, onValueChange = { year = it }, label = { Text("Year") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.addEducation(degree, institution, year)
                        showAddEducation = false
                    },
                    enabled = degree.isNotBlank()
                ) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAddEducation = false }) { Text("Cancel") } }
        )
    }

    if (showSanitizedDialog) {
        AlertDialog(
            onDismissRequest = { showSanitizedDialog = false },
            title = { Text("PII-Stripped Resume Text Sent to AI") },
            text = {
                Text(
                    text = state.sanitizedPreview.take(1600),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = { TextButton(onClick = { showSanitizedDialog = false }) { Text("Close") } }
        )
    }
}
