package com.jobmatch.app.ui.screens.settings

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jobmatch.app.core.datastore.ThemeMode
import com.jobmatch.app.domain.model.JobSourceType
import com.jobmatch.app.ui.theme.JobMatchCorners
import com.jobmatch.app.ui.theme.JobMatchSpacing
import com.jobmatch.app.ui.theme.StrongGreen
import kotlinx.coroutines.launch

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
    val scope = rememberCoroutineScope()

    LaunchedEffect(state.dataCleared) {
        if (state.dataCleared) onDataDeleted()
    }

    var geminiInput by remember { mutableStateOf("") }
    var replacingGemini by remember { mutableStateOf(false) }

    var adzunaIdInput by remember { mutableStateOf("") }
    var adzunaKeyInput by remember { mutableStateOf("") }
    var replacingAdzuna by remember { mutableStateOf(false) }

    var jsearchInput by remember { mutableStateOf("") }
    var replacingJSearch by remember { mutableStateOf(false) }

    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showBoardsDialog by remember { mutableStateOf(false) }

    val geminiBringIntoView = remember { BringIntoViewRequester() }
    val adzunaBringIntoView = remember { BringIntoViewRequester() }
    val jsearchBringIntoView = remember { BringIntoViewRequester() }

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
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(JobMatchSpacing.md),
            verticalArrangement = Arrangement.spacedBy(JobMatchSpacing.md)
        ) {
            state.statusMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(JobMatchCorners.inner),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(JobMatchSpacing.sm)
                    )
                }
            }

            // Mode & Theme
            Card(
                shape = RoundedCornerShape(JobMatchCorners.card),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(JobMatchSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(JobMatchSpacing.sm)
                ) {
                    Text("Mode & Theme", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Demo Mode", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "Use bundled sample jobs & profile without keys",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(JobMatchSpacing.xs))
                        Switch(checked = settings.demoModeEnabled, onCheckedChange = viewModel::toggleDemoMode)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs)) {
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

            // API Keys Card (inline Testing / Success / Error + Saved ••••1234 + Replace + Remove + Test)
            Card(
                shape = RoundedCornerShape(JobMatchCorners.card),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(JobMatchSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(JobMatchSpacing.md)
                ) {
                    Text("API Keys (Encrypted on Device)", style = MaterialTheme.typography.titleMedium)

                    // 1. Gemini API Key
                    Column(
                        modifier = Modifier.bringIntoViewRequester(geminiBringIntoView),
                        verticalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs)
                    ) {
                        Text(
                            text = "Gemini API Key (aistudio.google.com)",
                            style = MaterialTheme.typography.titleSmall
                        )
                        if (settings.hasGeminiKey && !replacingGemini) {
                            SavedKeyBadge(
                                maskedText = "Saved ••••${settings.geminiKeyLast4.ifBlank { "****" }}"
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs),
                                verticalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs)
                            ) {
                                Button(
                                    onClick = { viewModel.testGeminiConnection("") },
                                    enabled = state.geminiKeyState != KeyTestState.Testing
                                ) { Text("Test") }
                                OutlinedButton(onClick = { replacingGemini = true }) { Text("Replace") }
                                TextButton(
                                    onClick = { viewModel.removeGeminiKey() },
                                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                ) { Text("Remove") }
                            }
                        } else {
                            OutlinedTextField(
                                value = geminiInput,
                                onValueChange = { geminiInput = it },
                                label = { Text("Paste Gemini API key") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusEvent { if (it.isFocused) scope.launch { geminiBringIntoView.bringIntoView() } }
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs),
                                verticalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs)
                            ) {
                                Button(
                                    onClick = {
                                        viewModel.saveGeminiKey(geminiInput)
                                        geminiInput = ""
                                        replacingGemini = false
                                    },
                                    enabled = geminiInput.isNotBlank()
                                ) { Text("Save") }
                                OutlinedButton(
                                    onClick = { viewModel.testGeminiConnection(geminiInput) },
                                    enabled = state.geminiKeyState != KeyTestState.Testing
                                ) { Text("Test") }
                                if (settings.hasGeminiKey) {
                                    TextButton(onClick = {
                                        replacingGemini = false
                                        geminiInput = ""
                                    }) { Text("Cancel") }
                                }
                            }
                        }
                        KeyTestStatusRow(state.geminiKeyState)
                    }

                    HorizontalDivider()

                    // 2. Adzuna App ID + App Key
                    Column(
                        modifier = Modifier.bringIntoViewRequester(adzunaBringIntoView),
                        verticalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs)
                    ) {
                        Text(
                            text = "Adzuna India (developer.adzuna.com)",
                            style = MaterialTheme.typography.titleSmall
                        )
                        if (settings.hasAdzunaKey && !replacingAdzuna) {
                            SavedKeyBadge(
                                maskedText = "Saved ID ••••${settings.adzunaIdLast4.ifBlank { "****" }} • Key ••••${settings.adzunaKeyLast4.ifBlank { "****" }}"
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs),
                                verticalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs)
                            ) {
                                Button(
                                    onClick = { viewModel.testAdzunaConnection("", "") },
                                    enabled = state.adzunaKeyState != KeyTestState.Testing
                                ) { Text("Test") }
                                OutlinedButton(onClick = { replacingAdzuna = true }) { Text("Replace") }
                                TextButton(
                                    onClick = { viewModel.removeAdzunaKeys() },
                                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                ) { Text("Remove") }
                            }
                        } else {
                            OutlinedTextField(
                                value = adzunaIdInput,
                                onValueChange = { adzunaIdInput = it },
                                label = { Text("Adzuna App ID") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusEvent { if (it.isFocused) scope.launch { adzunaBringIntoView.bringIntoView() } }
                            )
                            OutlinedTextField(
                                value = adzunaKeyInput,
                                onValueChange = { adzunaKeyInput = it },
                                label = { Text("Adzuna App Key") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusEvent { if (it.isFocused) scope.launch { adzunaBringIntoView.bringIntoView() } }
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs),
                                verticalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs)
                            ) {
                                Button(
                                    onClick = {
                                        viewModel.saveAdzunaKeys(adzunaIdInput, adzunaKeyInput)
                                        adzunaIdInput = ""
                                        adzunaKeyInput = ""
                                        replacingAdzuna = false
                                    },
                                    enabled = adzunaIdInput.isNotBlank() && adzunaKeyInput.isNotBlank()
                                ) { Text("Save") }
                                OutlinedButton(
                                    onClick = { viewModel.testAdzunaConnection(adzunaIdInput, adzunaKeyInput) },
                                    enabled = state.adzunaKeyState != KeyTestState.Testing
                                ) { Text("Test") }
                                if (settings.hasAdzunaKey) {
                                    TextButton(onClick = {
                                        replacingAdzuna = false
                                        adzunaIdInput = ""
                                        adzunaKeyInput = ""
                                    }) { Text("Cancel") }
                                }
                            }
                        }
                        KeyTestStatusRow(state.adzunaKeyState)
                    }

                    HorizontalDivider()

                    // 3. JSearch RapidAPI Key
                    Column(
                        modifier = Modifier.bringIntoViewRequester(jsearchBringIntoView),
                        verticalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs)
                    ) {
                        Text(
                            text = "JSearch RapidAPI Key (optional)",
                            style = MaterialTheme.typography.titleSmall
                        )
                        if (settings.hasJSearchKey && !replacingJSearch) {
                            SavedKeyBadge(
                                maskedText = "Saved ••••${settings.jsearchKeyLast4.ifBlank { "****" }}"
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs),
                                verticalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs)
                            ) {
                                Button(
                                    onClick = { viewModel.testJSearchConnection("") },
                                    enabled = state.jsearchKeyState != KeyTestState.Testing
                                ) { Text("Test") }
                                OutlinedButton(onClick = { replacingJSearch = true }) { Text("Replace") }
                                TextButton(
                                    onClick = { viewModel.removeJSearchKey() },
                                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                ) { Text("Remove") }
                            }
                        } else {
                            OutlinedTextField(
                                value = jsearchInput,
                                onValueChange = { jsearchInput = it },
                                label = { Text("Paste JSearch key") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusEvent { if (it.isFocused) scope.launch { jsearchBringIntoView.bringIntoView() } }
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs),
                                verticalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs)
                            ) {
                                Button(
                                    onClick = {
                                        viewModel.saveJSearchKey(jsearchInput)
                                        jsearchInput = ""
                                        replacingJSearch = false
                                    },
                                    enabled = jsearchInput.isNotBlank()
                                ) { Text("Save") }
                                OutlinedButton(
                                    onClick = { viewModel.testJSearchConnection(jsearchInput) },
                                    enabled = state.jsearchKeyState != KeyTestState.Testing
                                ) { Text("Test") }
                                if (settings.hasJSearchKey) {
                                    TextButton(onClick = {
                                        replacingJSearch = false
                                        jsearchInput = ""
                                    }) { Text("Cancel") }
                                }
                            }
                        }
                        KeyTestStatusRow(state.jsearchKeyState)
                    }
                }
            }

            // Job Sources
            Card(
                shape = RoundedCornerShape(JobMatchCorners.card),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(JobMatchSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs)
                ) {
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
                        Text("Company Boards (${settings.companyBoards.count { it.enabled }}/${settings.companyBoards.size})")
                    }
                }
            }

            // Daily Automation & AI Model
            Card(
                shape = RoundedCornerShape(JobMatchCorners.card),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(JobMatchSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs)
                ) {
                    Text("Daily Automation & AI Model", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Daily run time: %02d:%02d • Model: ${settings.selectedGeminiModel}".format(
                            settings.dailyRunHour,
                            settings.dailyRunMinute
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs)) {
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
                        enabled = !state.modelsLoading
                    ) {
                        if (state.modelsLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text("Load Free-Tier Gemini Models")
                    }
                    state.modelsError?.let { err ->
                        Text(err, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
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

            // Privacy & Data
            Card(
                shape = RoundedCornerShape(JobMatchCorners.card),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(JobMatchSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs)
                ) {
                    Text("Privacy & Data", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(
                        onClick = { viewModel.exportData(context) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Export Data (JSON)") }
                    OutlinedButton(
                        onClick = { showDeleteConfirm = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Delete All Data") }
                }
            }
            Spacer(modifier = Modifier.height(JobMatchSpacing.md))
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
                    verticalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs)
                ) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
private fun SavedKeyBadge(maskedText: String) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(JobMatchCorners.inner)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Key,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = maskedText,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

@Composable
private fun KeyTestStatusRow(state: KeyTestState) {
    when (state) {
        KeyTestState.Idle -> Unit
        KeyTestState.Testing -> Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            Text(
                text = "Testing connection...",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        is KeyTestState.Success -> Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.CheckCircle,
                contentDescription = null,
                tint = StrongGreen,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = state.message,
                style = MaterialTheme.typography.bodySmall,
                color = StrongGreen
            )
        }
        is KeyTestState.Error -> Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = state.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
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
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(JobMatchSpacing.xs))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
