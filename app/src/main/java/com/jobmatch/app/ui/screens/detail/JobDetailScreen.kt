package com.jobmatch.app.ui.screens.detail

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jobmatch.app.domain.model.TrackerStatus
import com.jobmatch.app.ui.components.LoadingStateView
import com.jobmatch.app.ui.components.MetaChip
import com.jobmatch.app.ui.components.MetricBarRow
import com.jobmatch.app.ui.components.ScoreBandBadge
import com.jobmatch.app.ui.components.ScoreDisclaimerBanner
import com.jobmatch.app.ui.components.ScoreRing

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun JobDetailScreen(
    onBack: () -> Unit,
    onOpenActionCenter: () -> Unit,
    viewModel: JobDetailViewModel = hiltViewModel()
) {
    val job by viewModel.job.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showApplyConfirmDialog by remember { mutableStateOf(false) }
    var infoDialogMessage by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Job Details") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    job?.let { current ->
                        IconButton(onClick = viewModel::markSaved) {
                            Icon(
                                imageVector = if (current.trackerStatus == TrackerStatus.SAVED) {
                                    Icons.Outlined.Bookmark
                                } else {
                                    Icons.Outlined.BookmarkBorder
                                },
                                contentDescription = "Save job"
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        val current = job
        if (current == null) {
            LoadingStateView(modifier = Modifier.padding(padding))
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = current.title, style = MaterialTheme.typography.headlineMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${current.company} • ${current.location} • ${current.workMode.label}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (current.salaryText.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = current.salaryText,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                ScoreRing(score = current.matchScore, band = current.scoreBand, size = 68.dp)
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ScoreBandBadge(current.scoreBand)
                MetaChip(current.sourceAttribution)
                if (current.isBasicScore) MetaChip("Basic score")
                if (current.isLowConfidence) MetaChip("Low confidence (snippet)")
                current.trackerStatus?.let { MetaChip("Tracker: ${it.label}") }
            }

            ScoreDisclaimerBanner()

            Card {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Score Breakdown", style = MaterialTheme.typography.titleMedium)
                    current.metricScores.forEach { metric ->
                        MetricBarRow(metric)
                    }
                }
            }

            if (current.explanation.isNotBlank()) {
                Card {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Why this score", style = MaterialTheme.typography.titleMedium)
                        Text(current.explanation, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            Card {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Matched Skills (${current.matchedSkills.size})", style = MaterialTheme.typography.titleMedium)
                    if (current.matchedSkills.isEmpty()) {
                        Text("No direct skill overlap detected yet.", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            current.matchedSkills.forEach { skill ->
                                AssistChip(onClick = {}, label = { Text(skill) })
                            }
                        }
                    }

                    Text("Missing Skills (${current.missingSkills.size})", style = MaterialTheme.typography.titleMedium)
                    if (current.missingSkills.isEmpty()) {
                        Text("No missing skills identified.", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            current.missingSkills.forEach { skill ->
                                SuggestionChip(onClick = {}, label = { Text(skill) })
                            }
                        }
                    }
                }
            }

            if (current.improvementTips.isNotEmpty()) {
                Card {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Resume Improvement Tips", style = MaterialTheme.typography.titleMedium)
                        current.improvementTips.forEach { tip ->
                            Text("• $tip", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        infoDialogMessage = "Tailored resume drafting and PDF export will be unlocked in Milestone 8. You can manage your Answer Bank in Action Center now."
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Tailor resume")
                }
                OutlinedButton(
                    onClick = onOpenActionCenter,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Write messages")
                }
            }

            Button(
                onClick = {
                    val url = current.applyUrl.ifBlank { current.sourceUrl }
                    if (url.isNotBlank()) {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            showApplyConfirmDialog = true
                        }.onFailure {
                            infoDialogMessage = "Could not open URL: $url"
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Apply on ${current.source.displayName}")
            }

            Card {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Job Description", style = MaterialTheme.typography.titleMedium)
                    Text(current.description, style = MaterialTheme.typography.bodyMedium)
                    if (current.sourceUrl.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Source: ${current.sourceAttribution} (${current.sourceUrl})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showApplyConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showApplyConfirmDialog = false },
            title = { Text("Did you submit your application?") },
            text = { Text("JobMatch never auto-applies. Confirm if you want to mark this job as Applied in your tracker.") },
            confirmButton = {
                Button(onClick = {
                    viewModel.markApplied()
                    showApplyConfirmDialog = false
                }) {
                    Text("Mark as Applied")
                }
            },
            dismissButton = {
                TextButton(onClick = { showApplyConfirmDialog = false }) {
                    Text("Not yet")
                }
            }
        )
    }

    infoDialogMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { infoDialogMessage = null },
            title = { Text("Application Help") },
            text = { Text(msg) },
            confirmButton = {
                TextButton(onClick = { infoDialogMessage = null }) {
                    Text("OK")
                }
            }
        )
    }
}
