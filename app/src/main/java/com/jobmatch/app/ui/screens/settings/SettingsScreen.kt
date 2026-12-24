package com.jobmatch.app.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jobmatch.app.core.datastore.ThemeMode
import com.jobmatch.app.domain.model.JobSourceType

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onDataDeleted: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val settings = state.settings
    val context = LocalContext.current

    LaunchedEffect(state.dataCleared) {
        if (state.dataCleared) onDataDeleted()
    }

    var geminiInput by remember { mutableStateOf("") }
    var adzunaIdInput by remember { mutableStateOf("") }
    var adzunaKeyInput by remember { mutableStateOf("") }
    var jsearchInput by remember { mutableStateOf("") }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showBoardsDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            state.statusMessage?.let { msg ->
                Text(msg, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
            }

            Card {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Mode & Theme", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Demo Mode", style = MaterialTheme.typography.bodyLarge)
                            Text("Use bundled sample jobs & profile without keys", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = settings.demoModeEnabled, onCheckedChange = viewModel::toggleDemoMode)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { viewModel.setThemeMode(mode) },
                                label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                }
            }

            Card {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("API Keys (Encrypted via Android Keystore)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Gemini: ${if (settings.hasGeminiKey) "Saved" else "Not set"} • Adzuna: ${if (settings.hasAdzunaKey) "Saved" else "Not set"} • JSearch: ${if (settings.hasJSearchKey) "Saved" else "Not set"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = geminiInput,
                        onValueChange = { geminiInput = it },
                        label = { Text("Gemini API Key (aistudio.google.com)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                viewModel.saveGeminiKey(geminiInput)
                                geminiInput = ""
                            },
                            enabled = geminiInput.isNotBlank()
                        ) { Text("Save Gemini") }
                        OutlinedButton(
                            onClick = { viewModel.testGeminiConnection(geminiInput) },
                            enabled = !state.isTesting
                        ) { Text("Test Gemini") }
                    }

                    OutlinedTextField(
                        value = adzunaIdInput,
                        onValueChange = { adzunaIdInput = it },
                        label = { Text("Adzuna App ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = adzunaKeyInput,
                        onValueChange = { adzunaKeyInput = it },
                        label = { Text("Adzuna App Key") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                viewModel.saveAdzunaKeys(adzunaIdInput, adzunaKeyInput)
                                adzunaIdInput = ""
                                adzunaKeyInput = ""
                            },
                            enabled = adzunaIdInput.isNotBlank() && adzunaKeyInput.isNotBlank()
                        ) { Text("Save Adzuna") }
                        OutlinedButton(
                            onClick = { viewModel.testAdzunaConnection(adzunaIdInput, adzunaKeyInput) },
                            enabled = !state.isTesting
                        ) { Text("Test Adzuna") }
                    }

                    OutlinedTextField(
                        value = jsearchInput,
                        onValueChange = { jsearchInput = it },
                        label = { Text("JSearch RapidAPI Key (optional)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                viewModel.saveJSearchKey(jsearchInput)
                                jsearchInput = ""
                            },
                            enabled = jsearchInput.isNotBlank()
                        ) { Text("Save JSearch") }
                        OutlinedButton(
                            onClick = { viewModel.testJSearchConnection(jsearchInput) },
                            enabled = !state.isTesting
                        ) { Text("Test JSearch") }
                    }
                }
            }

            Card {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Job Sources", style = MaterialTheme.typography.titleMedium)
                    SourceToggleRow("Adzuna (India)", settings.adzunaEnabled) {
                        viewModel.toggleSource(JobSourceType.ADZUNA, it)
                    }
                    SourceToggleRow("Remotive (Remote)", settings.remotiveEnabled) {
                        viewModel.toggleSource(JobSourceType.REMOTIVE, it)
                    }
                    SourceToggleRow("Greenhouse Public Boards", settings.greenhouseEnabled) {
                        viewModel.toggleSource(JobSourceType.GREENHOUSE, it)
                    }
                    SourceToggleRow("Lever Public Boards", settings.leverEnabled) {
                        viewModel.toggleSource(JobSourceType.LEVER, it)
                    }
                    SourceToggleRow("Ashby Public Boards", settings.ashbyEnabled) {
                        viewModel.toggleSource(JobSourceType.ASHBY, it)
                    }
                    SourceToggleRow("Arbeitnow", settings.arbeitnowEnabled) {
                        viewModel.toggleSource(JobSourceType.ARBEITNOW, it)
                    }
                    SourceToggleRow("JSearch (off by default, 6/day cap)", settings.jsearchEnabled) {
                        viewModel.toggleSource(JobSourceType.JSEARCH, it)
                    }
                    OutlinedButton(
                        onClick = { showBoardsDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Edit Verified Company Boards (${settings.companyBoards.count { it.enabled }}/${settings.companyBoards.size})")
                    }
                }
            }

            Card {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Daily Automation & AI Model", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Daily run time: %02d:%02d • Model: ${settings.selectedGeminiModel}".format(
                            settings.dailyRunHour,
                            settings.dailyRunMinute
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(7, 8, 9, 20).forEach { hr ->
                            FilterChip(
                                selected = settings.dailyRunHour == hr,
                                onClick = { viewModel.setDailyRunTime(hr, 0) },
                                label = { Text("%02d:00".format(hr)) }
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { viewModel.loadFreeTierGeminiModels(geminiInput) },
                        enabled = !state.isTesting
                    ) {
                        Text("Load Free-Tier Gemini Models")
                    }
                    if (state.availableModels.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.availableModels.take(8).forEach { option ->
                                FilterChip(
                                    selected = settings.selectedGeminiModel == option.modelId,
                                    onClick = { viewModel.selectGeminiModel(option.modelId) },
                                    label = { Text(option.modelId) }
                                )
                            }
                        }
                    }
                }
            }

            Card {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Privacy & Data", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(
                        onClick = { viewModel.exportData(context) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Export Data (JSON)")
                    }
                    OutlinedButton(
                        onClick = { showDeleteConfirm = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Delete All Data")
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showBoardsDialog) {
        var newSlug by remember { mutableStateOf("") }
        var newName by remember { mutableStateOf("") }
        var selectedAts by remember { mutableStateOf(JobSourceType.GREENHOUSE) }
        AlertDialog(
            onDismissRequest = { showBoardsDialog = false },
            title = { Text("Company Boards (Verified)") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(JobSourceType.GREENHOUSE, JobSourceType.LEVER, JobSourceType.ASHBY).forEach { ats ->
                            FilterChip(
                                selected = selectedAts == ats,
                                onClick = { selectedAts = ats },
                                label = { Text(ats.displayName) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = newSlug,
                        onValueChange = { newSlug = it },
                        label = { Text("Board slug (e.g. stripe, cred, linear)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("Display name") },
                        singleLine = true
                    )
                    Button(
                        onClick = {
                            viewModel.addCompanyBoard(selectedAts, newSlug, newName)
                            newSlug = ""
                            newName = ""
                        },
                        enabled = newSlug.isNotBlank()
                    ) { Text("Add Board") }

                    settings.companyBoards.forEach { board ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${board.displayName} (${board.ats.displayName})",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(checked = board.enabled, onCheckedChange = { viewModel.toggleCompanyBoard(board) })
                            IconButton(onClick = { viewModel.removeCompanyBoard(board) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove ${board.displayName}")
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBoardsDialog = false }) { Text("Done") }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete all local data?") },
            text = { Text("This permanently deletes your saved profile, jobs, tracker notes, answer bank, and encrypted API keys.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteAllData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete Everything") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SourceToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
