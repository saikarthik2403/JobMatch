package com.jobmatch.app.ui.screens.tracker

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jobmatch.app.domain.model.JobPosting
import com.jobmatch.app.domain.model.TrackerStatus
import com.jobmatch.app.ui.components.EmptyStateView
import com.jobmatch.app.ui.components.JobCard
import com.jobmatch.app.ui.theme.JobMatchCorners
import com.jobmatch.app.ui.theme.JobMatchSpacing

@Composable
fun TrackerScreen(
    onJobClick: (String) -> Unit,
    viewModel: TrackerViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var editingJob by remember { mutableStateOf<JobPosting?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = JobMatchSpacing.md, vertical = JobMatchSpacing.xs),
            horizontalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs)
        ) {
            TrackerStatus.entries.forEach { status ->
                val count = state.jobsByStatus[status]?.size ?: 0
                FilterChip(
                    selected = state.selectedStatus == status,
                    onClick = { viewModel.selectStatus(status) },
                    label = { Text("${status.label} ($count)", maxLines = 1) }
                )
            }
        }

        val currentJobs = state.jobsByStatus[state.selectedStatus].orEmpty()
        if (currentJobs.isEmpty()) {
            EmptyStateView(
                title = "No ${state.selectedStatus.label.lowercase()} jobs",
                subtitle = "Save jobs or confirm applications from Job Details to track your pipeline here."
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(JobMatchSpacing.md),
                verticalArrangement = Arrangement.spacedBy(JobMatchSpacing.sm)
            ) {
                items(currentJobs, key = { it.id }) { job ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        JobCard(job = job, onClick = { onJobClick(job.id) })
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(JobMatchCorners.inner),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = JobMatchSpacing.sm, vertical = JobMatchSpacing.xs),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = job.trackerNotes.ifBlank { "No notes yet" },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { editingJob = job }) {
                                    Text("Edit / Move", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingJob?.let { job ->
        var notes by remember(job.id) { mutableStateOf(job.trackerNotes) }
        var status by remember(job.id) { mutableStateOf(job.trackerStatus ?: TrackerStatus.SAVED) }
        AlertDialog(
            onDismissRequest = { editingJob = null },
            title = { Text("Update ${job.company}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TrackerStatus.entries.forEach { st ->
                            FilterChip(
                                selected = status == st,
                                onClick = { status = st },
                                label = { Text(st.label) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.updateStatusAndNotes(job.id, status, notes)
                    editingJob = null
                }) { Text("Save") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = {
                        viewModel.updateStatusAndNotes(job.id, null, "")
                        editingJob = null
                    }) { Text("Remove") }
                    TextButton(onClick = { editingJob = null }) { Text("Cancel") }
                }
            }
        )
    }
}
