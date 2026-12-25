package com.jobmatch.app.ui.screens.today

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jobmatch.app.domain.model.SyncPhase
import com.jobmatch.app.ui.components.EmptyStateView
import com.jobmatch.app.ui.components.JobCard
import com.jobmatch.app.ui.components.JobCardSkeleton
import com.jobmatch.app.ui.components.MetaChip
import com.jobmatch.app.ui.components.ScoreDisclaimerBanner
import com.jobmatch.app.ui.components.formatDate
import com.jobmatch.app.ui.theme.GoodAmber
import com.jobmatch.app.ui.theme.JobMatchCorners
import com.jobmatch.app.ui.theme.JobMatchSpacing
import com.jobmatch.app.ui.theme.StrongGreen
import com.jobmatch.app.ui.theme.WeakSlate
import java.time.LocalTime

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodayScreen(
    onJobClick: (String) -> Unit,
    onOpenActionCenter: () -> Unit,
    onOpenProfile: () -> Unit = {},
    onOpenAllJobs: () -> Unit = {},
    viewModel: TodayViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showRunLogDialog by remember { mutableStateOf(false) }

    val greeting = remember(state.userName) {
        val hour = LocalTime.now().hour
        val part = when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }
        val firstName = state.userName.trim().split(Regex("\\s+")).firstOrNull().orEmpty()
        if (firstName.isNotBlank()) "$part, $firstName" else "$part!"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(JobMatchSpacing.md),
        verticalArrangement = Arrangement.spacedBy(JobMatchSpacing.md)
    ) {
        // Greeting + Match Summary Hero Card
        item {
            Card(
                shape = RoundedCornerShape(JobMatchCorners.card),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(
                    modifier = Modifier.padding(JobMatchSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(JobMatchSpacing.sm)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = greeting,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Your daily curated job brief",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                        if (state.demoModeEnabled) {
                            AssistChip(
                                onClick = {},
                                label = { Text("Demo Mode", maxLines = 1) }
                            )
                        }
                    }

                    // Summary metrics strip
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs),
                        verticalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs)
                    ) {
                        SummaryStatBadge(label = "Matches ≥ ${state.minMatchScore}", value = "${state.aboveMinCount}")
                        SummaryStatBadge(label = "Top Score", value = "${state.topScore}")
                        SummaryStatBadge(label = "Drafts Ready", value = "${state.draftsReadyCount}")
                        SummaryStatBadge(label = "Tasks", value = "${state.pendingTasksCount}")
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs),
                        verticalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs)
                    ) {
                        if (!state.isRefreshing) {
                            Button(
                                onClick = viewModel::refreshNow,
                                shape = RoundedCornerShape(JobMatchCorners.button)
                            ) {
                                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Refresh now")
                            }
                        } else {
                            OutlinedButton(
                                onClick = viewModel::cancelRefresh,
                                shape = RoundedCornerShape(JobMatchCorners.button)
                            ) {
                                Icon(Icons.Outlined.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Cancel")
                            }
                        }

                        OutlinedButton(
                            onClick = { showRunLogDialog = true },
                            shape = RoundedCornerShape(JobMatchCorners.button)
                        ) {
                            Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Run log")
                        }
                    }

                    if (state.isRefreshing) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(JobMatchCorners.pill))
                        )
                    }

                    state.refreshMessage?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        // Background AI Indicator
        if (state.refreshProgress.isAiScoringInBackground && !state.refreshProgress.aiStatusMessage.isNullOrBlank()) {
            item {
                Surface(
                    shape = RoundedCornerShape(JobMatchCorners.inner),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(JobMatchSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = state.refreshProgress.aiStatusMessage.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Per-source live sync progress card
        item {
            AnimatedVisibility(
                visible = state.isRefreshing && state.refreshProgress.sourceProgress.isNotEmpty()
            ) {
                Card(
                    shape = RoundedCornerShape(JobMatchCorners.card),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(JobMatchSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs)
                    ) {
                        Text(
                            text = "Syncing Sources in Parallel",
                            style = MaterialTheme.typography.titleSmall
                        )
                        state.refreshProgress.sourceProgress.forEach { sp ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs)
                                ) {
                                    when (sp.phase) {
                                        SyncPhase.FETCHING, SyncPhase.PENDING -> CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            strokeWidth = 2.dp
                                        )
                                        SyncPhase.DONE -> Icon(
                                            Icons.Outlined.CheckCircle,
                                            contentDescription = null,
                                            tint = StrongGreen,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        SyncPhase.TIMED_OUT -> Icon(
                                            Icons.Outlined.Schedule,
                                            contentDescription = null,
                                            tint = GoodAmber,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        SyncPhase.ERROR -> Icon(
                                            Icons.Outlined.ErrorOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        SyncPhase.SKIPPED, SyncPhase.CANCELLED -> Icon(
                                            Icons.Outlined.Cancel,
                                            contentDescription = null,
                                            tint = WeakSlate,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Text(
                                        text = sp.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                Text(
                                    text = sp.message ?: sp.phase.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (sp.phase == SyncPhase.ERROR) MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Missing resume / target role prompt
        if (!state.hasResumeOrRoles) {
            item {
                Card(
                    shape = RoundedCornerShape(JobMatchCorners.card),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                ) {
                    Column(
                        modifier = Modifier.padding(JobMatchSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs)
                    ) {
                        Text(
                            text = "Add your resume or target roles",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Text(
                            text = "Scores cannot be personalized until you upload a resume or add skills and target roles in Profile.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Button(
                            onClick = onOpenProfile,
                            shape = RoundedCornerShape(JobMatchCorners.button)
                        ) {
                            Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Upload resume")
                        }
                    }
                }
            }
        }

        item { ScoreDisclaimerBanner() }

        // Skeleton loading while waiting for first source
        if (state.isRefreshing && state.jobs.isEmpty()) {
            items(3) {
                JobCardSkeleton()
            }
        } else if (state.jobs.isEmpty()) {
            item {
                if (state.totalAllJobsCount > 0 && state.belowMinCount > 0) {
                    EmptyStateView(
                        title = "All ${state.totalAllJobsCount} jobs are below ${state.minMatchScore}",
                        subtitle = "${state.belowMinCount} fetched job(s) didn't reach your minimum match score of ${state.minMatchScore}. You can still browse every listing on the Jobs tab.",
                        actionLabel = "View ${state.totalAllJobsCount} Jobs",
                        onAction = onOpenAllJobs,
                        secondaryActionLabel = "Refresh now",
                        onSecondaryAction = viewModel::refreshNow
                    )
                } else {
                    EmptyStateView(
                        title = "No jobs synced yet",
                        subtitle = "Tap Refresh now to fetch free public job boards, or load Demo Mode to explore sample matches immediately.",
                        actionLabel = "Refresh now",
                        onAction = viewModel::refreshNow,
                        secondaryActionLabel = "Load Demo Mode",
                        onSecondaryAction = viewModel::loadDemoData
                    )
                }
            }
        } else {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Top Matches (${state.jobs.size})",
                        style = MaterialTheme.typography.titleLarge
                    )
                    if (state.totalAllJobsCount > state.jobs.size) {
                        TextButton(onClick = onOpenAllJobs) {
                            Text("See all ${state.totalAllJobsCount}")
                        }
                    }
                }
            }

            if (state.belowMinCount > 0 && state.aboveMinCount == 0 && state.totalAllJobsCount > 0) {
                item {
                    Surface(
                        shape = RoundedCornerShape(JobMatchCorners.inner),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(JobMatchSpacing.sm),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${state.belowMinCount} job(s) fetched below min score ${state.minMatchScore}",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onOpenAllJobs) { Text("View all") }
                        }
                    }
                }
            }

            items(state.jobs.take(25), key = { it.id }) { job ->
                JobCard(
                    job = job,
                    onClick = { onJobClick(job.id) },
                    onToggleSave = { viewModel.toggleSave(job) }
                )
            }
        }

        // Insights embedded inside Home (per Problem 4: max 4 bottom tabs)
        if (state.insights.totalJobs > 0) {
            item {
                HomeInsightsSection(insights = state.insights)
            }
        }

        item { Spacer(modifier = Modifier.height(JobMatchSpacing.md)) }
    }

    if (showRunLogDialog) {
        AlertDialog(
            onDismissRequest = { showRunLogDialog = false },
            title = { Text("Sync Run Log") },
            text = {
                if (state.runLogs.isEmpty()) {
                    Text("No sync runs recorded yet.")
                } else {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        state.runLogs.take(15).forEachIndexed { idx, log ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${log.sourceName} — ${log.status}",
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = "${formatDate(log.timestampEpochMs)} • Fetched: ${log.fetchedCount} • Saved: ${log.newSavedCount} • Filtered: ${log.filteredOutCount}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                log.errorMessage?.takeIf { it.isNotBlank() }?.let { err ->
                                    Text(
                                        text = "Error: $err",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            if (idx < minOf(14, state.runLogs.lastIndex)) {
                                HorizontalDivider()
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRunLogDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun SummaryStatBadge(label: String, value: String) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        shape = RoundedCornerShape(JobMatchCorners.inner)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeInsightsSection(insights: HomeInsightsSummary) {
    Card(
        shape = RoundedCornerShape(JobMatchCorners.card),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(JobMatchSpacing.md),
            verticalArrangement = Arrangement.spacedBy(JobMatchSpacing.sm)
        ) {
            Text(
                text = "Insights (${insights.totalJobs} jobs analyzed)",
                style = MaterialTheme.typography.titleLarge
            )

            DistributionBar("Strong (80+)", insights.strongCount, insights.totalJobs, StrongGreen)
            DistributionBar("Good (60–79)", insights.goodCount, insights.totalJobs, GoodAmber)
            DistributionBar("Weak (<60)", insights.weakCount, insights.totalJobs, WeakSlate)

            if (insights.jobsPerDay.isNotEmpty()) {
                HorizontalDivider()
                Text("Jobs Posted Per Day", style = MaterialTheme.typography.titleSmall)
                val maxPerDay = (insights.jobsPerDay.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
                insights.jobsPerDay.forEach { (day, count) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(day, style = MaterialTheme.typography.bodySmall, modifier = Modifier.widthIn(min = 56.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        LinearProgressIndicator(
                            progress = { count.toFloat() / maxPerDay.toFloat() },
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(JobMatchCorners.pill)),
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            gapSize = 0.dp,
                            drawStopIndicator = {}
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("$count", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (insights.topMissingSkills.isNotEmpty()) {
                HorizontalDivider()
                Text("Most Frequently Missing Skills", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    insights.topMissingSkills.forEach { (skill, count) ->
                        MetaChip(text = "$skill ($count)")
                    }
                }
            }
        }
    }
}

@Composable
private fun DistributionBar(
    label: String,
    count: Int,
    total: Int,
    color: Color
) {
    val fraction = if (total > 0) count.toFloat() / total.toFloat() else 0f
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = "$count (${(fraction * 100).toInt()}%)",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(JobMatchCorners.pill)),
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            gapSize = 0.dp,
            drawStopIndicator = {}
        )
    }
}
