package com.jobmatch.app.ui.screens.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jobmatch.app.ui.components.EmptyStateView
import com.jobmatch.app.ui.components.JobCard
import com.jobmatch.app.ui.components.ScoreDisclaimerBanner
import com.jobmatch.app.ui.components.formatDate

@Composable
fun TodayScreen(
    onJobClick: (String) -> Unit,
    onOpenActionCenter: () -> Unit,
    viewModel: TodayViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showRunLogDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "While You Were Away",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        if (state.demoModeEnabled) {
                            AssistChip(
                                onClick = {},
                                label = { Text("Demo Mode") }
                            )
                        }
                    }
                    Text(
                        text = "${state.aboveMinCount} new matches ≥ ${state.minMatchScore} • ${state.draftsReadyCount} drafts ready • ${state.pendingTasksCount} tasks waiting (top ${state.topScore})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = viewModel::refreshNow,
                            enabled = !state.isRefreshing
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (state.isRefreshing) "Refreshing..." else "Refresh now")
                        }
                        OutlinedButton(onClick = { showRunLogDialog = true }) {
                            Icon(Icons.Outlined.History, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Run log")
                        }
                        if (state.pendingTasksCount > 0) {
                            TextButton(onClick = onOpenActionCenter) {
                                Text("Tasks (${state.pendingTasksCount})")
                            }
                        }
                    }
                    if (state.isRefreshing) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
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

        item {
            ScoreDisclaimerBanner()
        }

        if (state.jobs.isEmpty()) {
            item {
                EmptyStateView(
                    title = "No new jobs today",
                    subtitle = "Load Demo Mode to explore sample matches, or configure API keys in Settings and tap Refresh now.",
                    actionLabel = "Load Demo Mode",
                    onAction = viewModel::loadDemoData
                )
            }
        } else {
            item {
                Text(
                    text = "Today's Matches (${state.jobs.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            items(state.jobs, key = { it.id }) { job ->
                JobCard(job = job, onClick = { onJobClick(job.id) })
            }
        }
    }

    if (showRunLogDialog) {
        AlertDialog(
            onDismissRequest = { showRunLogDialog = false },
            title = { Text("Sync Run Log") },
            text = {
                if (state.runLogs.isEmpty()) {
                    Text("No sync runs recorded yet.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.runLogs.take(10).forEach { log ->
                            Column {
                                Text(
                                    text = "${log.sourceName} — ${log.status}",
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = "${formatDate(log.timestampEpochMs)} • Fetched ${log.fetchedCount}, New ${log.newSavedCount}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                log.errorMessage?.let { err ->
                                    Text(
                                        text = err,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRunLogDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}
