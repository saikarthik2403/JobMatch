package com.jobmatch.app.ui.screens.action

import android.content.Intent
import android.provider.CalendarContract
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jobmatch.app.domain.model.AnswerBankEntry
import com.jobmatch.app.ui.components.EmptyStateView
import com.jobmatch.app.ui.theme.JobMatchCorners
import com.jobmatch.app.ui.theme.JobMatchSpacing

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActionCenterScreen(
    onJobClick: (String) -> Unit,
    viewModel: ActionCenterViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    var editingAnswer by remember { mutableStateOf<AnswerBankEntry?>(null) }
    var showAddAnswer by remember { mutableStateOf(false) }
    var copiedLabel by remember { mutableStateOf<String?>(null) }

    var recruiterMessage by remember { mutableStateOf("") }
    var replyCompany by remember { mutableStateOf("") }
    var replyRole by remember { mutableStateOf("") }
    var selectedTrackedJobId by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(JobMatchSpacing.md),
        verticalArrangement = Arrangement.spacedBy(JobMatchSpacing.sm)
    ) {
        state.statusMessage?.let { msg ->
            item {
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
        }

        if (state.reviewQueue.isNotEmpty()) {
            item {
                Text(
                    text = "Review Queue (80+ Matches, max 3/day)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            items(state.reviewQueue, key = { "rq_${it.job.id}" }) { item ->
                Card(
                    shape = RoundedCornerShape(JobMatchCorners.card),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(JobMatchSpacing.md),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${item.job.title} • ${item.job.company}",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Score ${item.job.matchScore}/100 • ${if (item.tailored.isApproved) "Approved" else "Draft ready"}",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        Spacer(modifier = Modifier.width(JobMatchSpacing.xs))
                        Button(
                            onClick = { onJobClick(item.job.id) },
                            shape = RoundedCornerShape(JobMatchCorners.button)
                        ) {
                            Text("Review")
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Suggested Tasks (up to 6)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (state.tasks.isEmpty()) {
            item {
                EmptyStateView(
                    title = "No pending tasks",
                    subtitle = "High-scoring matches and follow-ups will generate action items here."
                )
            }
        } else {
            items(state.tasks, key = { it.id }) { task ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(JobMatchCorners.card),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(JobMatchSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = task.isCompleted,
                            onCheckedChange = { viewModel.toggleTask(task) }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = task.title,
                                style = MaterialTheme.typography.bodyLarge,
                                textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                            )
                            Text(
                                text = task.subtitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        task.relatedJobId?.let { jobId ->
                            TextButton(onClick = { onJobClick(jobId) }) {
                                Text("Open")
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(JobMatchCorners.card),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(JobMatchSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs)
                ) {
                    Text(
                        text = "Recruiter Reply Helper",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Paste a recruiter's email or message to draft a reply, update your tracker, or add an interview to your calendar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (state.trackedJobs.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.trackedJobs.take(3).forEach { tracked ->
                                FilterChip(
                                    selected = selectedTrackedJobId == tracked.id,
                                    onClick = {
                                        selectedTrackedJobId = tracked.id
                                        replyCompany = tracked.company
                                        replyRole = tracked.title
                                    },
                                    label = { Text(tracked.company) }
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = replyCompany,
                            onValueChange = { replyCompany = it },
                            label = { Text("Company") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = replyRole,
                            onValueChange = { replyRole = it },
                            label = { Text("Role") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = recruiterMessage,
                        onValueChange = { recruiterMessage = it },
                        label = { Text("Paste recruiter message") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { viewModel.analyzeRecruiterMessage(recruiterMessage, replyRole, replyCompany) },
                        enabled = recruiterMessage.isNotBlank() && !state.isAnalyzingReply,
                        shape = RoundedCornerShape(JobMatchCorners.button)
                    ) {
                        Text(if (state.isAnalyzingReply) "Drafting..." else "Draft Reply & Detect Interview")
                    }
                    if (state.isAnalyzingReply) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    state.replyAnalysis?.let { analysis ->
                        Text("Suggested Reply:", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelMedium)
                        Text(analysis.draftReply, style = MaterialTheme.typography.bodyMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                clipboard.setText(AnnotatedString(analysis.draftReply))
                                copiedLabel = "Recruiter Reply"
                            }) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Copy")
                            }
                            selectedTrackedJobId?.let { jid ->
                                AssistChip(
                                    onClick = {
                                        viewModel.confirmTrackerUpdateFromReply(
                                            jid,
                                            analysis.suggestedStatus,
                                            analysis.interviewNotes
                                        )
                                    },
                                    label = { Text("Mark ${analysis.suggestedStatus.label}") }
                                )
                            }
                            if (analysis.hasInterview) {
                                OutlinedButton(onClick = {
                                    val calIntent = Intent(Intent.ACTION_INSERT).apply {
                                        data = CalendarContract.Events.CONTENT_URI
                                        putExtra(CalendarContract.Events.TITLE, analysis.interviewTitle)
                                        putExtra(CalendarContract.Events.DESCRIPTION, analysis.interviewNotes)
                                    }
                                    runCatching { context.startActivity(calIntent) }
                                }) {
                                    Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Add Interview")
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Answer Bank (On-Device Only)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Never sent to AI. Tap copy to paste into forms.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    copiedLabel?.let { lbl ->
                        Text(
                            text = "Copied $lbl to clipboard",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                TextButton(onClick = { showAddAnswer = true }) {
                    Icon(Icons.Outlined.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add")
                }
            }
        }

        items(state.answerBank, key = { it.id }) { entry ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(JobMatchCorners.card),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(JobMatchSpacing.md),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(entry.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text(entry.answer, style = MaterialTheme.typography.bodyMedium)
                    }
                    IconButton(onClick = { editingAnswer = entry }) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Edit ${entry.label}")
                    }
                    IconButton(onClick = {
                        clipboard.setText(AnnotatedString(entry.answer))
                        copiedLabel = entry.label
                    }) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy ${entry.label}")
                    }
                }
            }
        }
    }

    editingAnswer?.let { entry ->
        var draft by remember(entry.id) { mutableStateOf(entry.answer) }
        AlertDialog(
            onDismissRequest = { editingAnswer = null },
            title = { Text("Edit ${entry.label}") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.updateAnswer(entry, draft)
                    editingAnswer = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingAnswer = null }) { Text("Cancel") }
            }
        )
    }

    if (showAddAnswer) {
        var newLabel by remember { mutableStateOf("") }
        var newAns by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddAnswer = false },
            title = { Text("Add Answer Bank Entry") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = newLabel, onValueChange = { newLabel = it }, label = { Text("Label (e.g. Portfolio URL)") })
                    OutlinedTextField(value = newAns, onValueChange = { newAns = it }, label = { Text("Answer") }, minLines = 2)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.addCustomAnswer(newLabel, newAns)
                        showAddAnswer = false
                    },
                    enabled = newLabel.isNotBlank() && newAns.isNotBlank()
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddAnswer = false }) { Text("Cancel") }
            }
        )
    }
}
