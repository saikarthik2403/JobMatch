package com.jobmatch.app.ui.screens.detail

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jobmatch.app.domain.model.TrackerStatus
import com.jobmatch.app.ui.components.CompanyAvatar
import com.jobmatch.app.ui.components.LoadingStateView
import com.jobmatch.app.ui.components.MetaChip
import com.jobmatch.app.ui.components.MetricBarRow
import com.jobmatch.app.ui.components.ScoreBandBadge
import com.jobmatch.app.ui.components.ScoreDisclaimerBanner
import com.jobmatch.app.ui.components.ScoreRing
import com.jobmatch.app.ui.theme.JobMatchCorners
import com.jobmatch.app.ui.theme.JobMatchSpacing

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun JobDetailScreen(
    onBack: () -> Unit,
    onOpenActionCenter: () -> Unit,
    viewModel: JobDetailViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var showApplyConfirmDialog by remember { mutableStateOf(false) }
    var showTailorDialog by remember { mutableStateOf(false) }
    var showMessagesDialog by remember { mutableStateOf(false) }

    val current = state.job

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
                    current?.let { job ->
                        IconButton(onClick = viewModel::markSaved) {
                            Icon(
                                imageVector = if (job.trackerStatus == TrackerStatus.SAVED) {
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
        },
        bottomBar = {
            if (current != null) {
                val applyUrl = current.applyUrl.ifBlank { current.sourceUrl }
                val isSaved = current.trackerStatus == TrackerStatus.SAVED
                Surface(
                    tonalElevation = 4.dp,
                    shadowElevation = 6.dp,
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = JobMatchSpacing.md, vertical = JobMatchSpacing.sm),
                        horizontalArrangement = Arrangement.spacedBy(JobMatchSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = viewModel::markSaved,
                            shape = RoundedCornerShape(JobMatchCorners.button)
                        ) {
                            Icon(
                                imageVector = if (isSaved) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isSaved) "Saved" else "Save")
                        }
                        Button(
                            onClick = {
                                if (applyUrl.isNotBlank()) {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(applyUrl)))
                                        showApplyConfirmDialog = true
                                    }
                                }
                            },
                            enabled = applyUrl.isNotBlank(),
                            shape = RoundedCornerShape(JobMatchCorners.button),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Apply Now")
                        }
                    }
                }
            }
        }
    ) { padding ->
        if (current == null) {
            LoadingStateView(modifier = Modifier.padding(padding))
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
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
            if (state.isPreparing) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            // Large Hero Score Header
            Card(
                shape = RoundedCornerShape(JobMatchCorners.card),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(JobMatchSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(JobMatchSpacing.sm)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs)
                            ) {
                                CompanyAvatar(companyName = current.company, size = 40.dp)
                                Text(
                                    text = current.company,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = current.title,
                                style = MaterialTheme.typography.headlineMedium
                            )
                            Text(
                                text = "${current.location} • ${current.workMode.label}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (current.salaryText.isNotBlank()) {
                                Text(
                                    text = current.salaryText,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(JobMatchSpacing.sm))
                        ScoreRing(score = current.matchScore, band = current.scoreBand, size = 84.dp)
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ScoreBandBadge(current.scoreBand)
                        MetaChip(current.sourceAttribution)
                        if (current.isBasicScore) MetaChip("Basic score")
                        if (current.isLowConfidence) MetaChip("Low confidence (snippet)")
                        current.trackerStatus?.let { MetaChip("Tracker: ${it.label}") }
                    }
                }
            }

            ScoreDisclaimerBanner()

            // Metric Breakdown Card
            Card(
                shape = RoundedCornerShape(JobMatchCorners.card),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(JobMatchSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(JobMatchSpacing.sm)
                ) {
                    Text("Score Breakdown", style = MaterialTheme.typography.titleLarge)
                    current.metricScores.forEach { metric ->
                        MetricBarRow(metric)
                    }
                }
            }

            if (current.explanation.isNotBlank()) {
                Card(
                    shape = RoundedCornerShape(JobMatchCorners.card),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(JobMatchSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs)
                    ) {
                        Text("Why this score", style = MaterialTheme.typography.titleMedium)
                        Text(current.explanation, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            // Skills Card
            Card(
                shape = RoundedCornerShape(JobMatchCorners.card),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(JobMatchSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(JobMatchSpacing.sm)
                ) {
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
                Card(
                    shape = RoundedCornerShape(JobMatchCorners.card),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(JobMatchSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Resume Improvement Tips", style = MaterialTheme.typography.titleMedium)
                        current.improvementTips.forEach { tip ->
                            Text("• $tip", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            // Application Prep Actions
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs)
            ) {
                OutlinedButton(
                    onClick = {
                        if (state.tailored == null) viewModel.prepareTailoredAndMessages()
                        showTailorDialog = true
                    },
                    shape = RoundedCornerShape(JobMatchCorners.button)
                ) {
                    Text("Tailor resume")
                }
                OutlinedButton(
                    onClick = {
                        if (state.tailored == null) viewModel.prepareTailoredAndMessages()
                        showMessagesDialog = true
                    },
                    shape = RoundedCornerShape(JobMatchCorners.button)
                ) {
                    Text("Write messages")
                }
                OutlinedButton(
                    onClick = {
                        val searchUrl = "https://www.linkedin.com/search/results/people/?keywords=${Uri.encode(current.company)}"
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(searchUrl))) }
                    },
                    shape = RoundedCornerShape(JobMatchCorners.button)
                ) {
                    Icon(Icons.Outlined.PeopleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Find Referrals")
                }
            }

            // Full Description Card
            Card(
                shape = RoundedCornerShape(JobMatchCorners.card),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(JobMatchSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Job Description", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = current.description.ifBlank { "No full description provided by source." },
                        style = MaterialTheme.typography.bodyMedium
                    )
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
            Spacer(modifier = Modifier.height(JobMatchSpacing.md))
        }
    }

    if (showTailorDialog) {
        val tailored = state.tailored
        AlertDialog(
            onDismissRequest = { showTailorDialog = false },
            title = { Text("Tailored Resume Preview") },
            text = {
                if (tailored == null || state.isPreparing) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Reordering & rewording your existing facts...")
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                } else {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Changes Made (Zero Fabricated Facts):", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelMedium)
                        tailored.changeLog.forEach { ch ->
                            Text("• $ch", style = MaterialTheme.typography.labelMedium)
                        }
                        Text("Summary:", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelMedium)
                        Text(tailored.tailoredSummary, style = MaterialTheme.typography.bodyMedium)
                        Text("Reordered Skills:", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelMedium)
                        Text(tailored.reorderedSkills.joinToString(", "), style = MaterialTheme.typography.bodyMedium)
                        if (tailored.tailoredBullets.isNotEmpty()) {
                            Text("Top Bullets:", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelMedium)
                            tailored.tailoredBullets.forEach { b ->
                                Text("• $b", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (tailored != null) {
                    if (!tailored.isApproved) {
                        Button(onClick = viewModel::approveTailored) {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Approve")
                        }
                    } else {
                        Button(onClick = { viewModel.exportTailoredPdf(context) }) {
                            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Export PDF")
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showTailorDialog = false }) { Text("Close") }
            }
        )
    }

    if (showMessagesDialog) {
        val tailored = state.tailored
        var tab by remember { mutableIntStateOf(0) }
        val labels = listOf("Cover Letter", "Referral", "Hiring Manager")
        AlertDialog(
            onDismissRequest = { showMessagesDialog = false },
            title = { Text("Application Messages") },
            text = {
                if (tailored == null || state.isPreparing) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Drafting messages from your profile...")
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                } else {
                    val activeText = when (tab) {
                        0 -> tailored.coverLetter
                        1 -> tailored.referralMessage
                        else -> tailored.hiringManagerEmail
                    }
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            labels.forEachIndexed { i, lbl ->
                                FilterChip(
                                    selected = tab == i,
                                    onClick = { tab = i },
                                    label = { Text(lbl) }
                                )
                            }
                        }
                        Text(activeText, style = MaterialTheme.typography.bodyMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                clipboard.setText(AnnotatedString(activeText))
                            }) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Copy")
                            }
                            Button(onClick = {
                                val jobTitle = state.job?.title ?: "Application"
                                val company = state.job?.company ?: ""
                                val mailIntent = Intent(Intent.ACTION_SENDTO).apply {
                                    data = Uri.parse("mailto:")
                                    putExtra(Intent.EXTRA_SUBJECT, "$jobTitle at $company")
                                    putExtra(Intent.EXTRA_TEXT, activeText)
                                }
                                runCatching { context.startActivity(mailIntent) }
                            }) {
                                Icon(Icons.Outlined.Email, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Open Email App")
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMessagesDialog = false }) { Text("Close") }
            }
        )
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
}
