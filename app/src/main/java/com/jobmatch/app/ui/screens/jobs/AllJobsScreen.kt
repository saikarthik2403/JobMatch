package com.jobmatch.app.ui.screens.jobs

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jobmatch.app.domain.model.JobSourceType
import com.jobmatch.app.domain.model.WorkMode
import com.jobmatch.app.ui.components.EmptyStateView
import com.jobmatch.app.ui.components.JobCard
import com.jobmatch.app.ui.theme.JobMatchCorners
import com.jobmatch.app.ui.theme.JobMatchSpacing

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AllJobsScreen(
    onJobClick: (String) -> Unit,
    viewModel: AllJobsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val filter = state.filter
    var showSortMenu by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = JobMatchSpacing.md, vertical = JobMatchSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs)
        ) {
            OutlinedTextField(
                value = filter.query,
                onValueChange = viewModel::setQuery,
                placeholder = { Text("Search role, company, or skill...") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (filter.query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setQuery("") }) {
                            Icon(Icons.Outlined.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(JobMatchCorners.inner),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(JobMatchSpacing.xs)
            ) {
                FilterChip(
                    selected = filter.minScore >= 60,
                    onClick = { viewModel.setMinScore(if (filter.minScore >= 60) 0 else 60) },
                    label = { Text("Score ≥ 60", maxLines = 1) }
                )
                FilterChip(
                    selected = filter.minScore >= 80,
                    onClick = { viewModel.setMinScore(if (filter.minScore >= 80) 0 else 80) },
                    label = { Text("Score ≥ 80", maxLines = 1) }
                )
                WorkMode.entries.filter { it != WorkMode.UNSPECIFIED }.forEach { mode ->
                    FilterChip(
                        selected = filter.workMode == mode,
                        onClick = { viewModel.setWorkMode(if (filter.workMode == mode) null else mode) },
                        label = { Text(mode.label, maxLines = 1) }
                    )
                }
                FilterChip(
                    selected = filter.locationFilter.equals("India", ignoreCase = true),
                    onClick = {
                        viewModel.setLocation(
                            if (filter.locationFilter.equals("India", ignoreCase = true)) "" else "India"
                        )
                    },
                    label = { Text("India", maxLines = 1) }
                )
                FilterChip(
                    selected = filter.maxDaysOld == 3,
                    onClick = { viewModel.setMaxDaysOld(if (filter.maxDaysOld == 3) null else 3) },
                    label = { Text("Last 3 days", maxLines = 1) }
                )
                FilterChip(
                    selected = filter.maxExperienceYears == 3,
                    onClick = { viewModel.setMaxExperience(if (filter.maxExperienceYears == 3) null else 3) },
                    label = { Text("≤ 3 yrs exp", maxLines = 1) }
                )
                JobSourceType.entries.filter { it != JobSourceType.DEMO }.forEach { src ->
                    FilterChip(
                        selected = filter.sourceFilter == src,
                        onClick = { viewModel.setSource(if (filter.sourceFilter == src) null else src) },
                        label = { Text(src.displayName, maxLines = 1) }
                    )
                }
            }

            // Responsive Sort & Count Bar (replaces cramped FilterChips that squashed "Company A-Z")
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "${state.jobs.size} of ${state.totalCount} jobs",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 10.dp)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(JobMatchSpacing.xxs)
                ) {
                    Box {
                        OutlinedButton(
                            onClick = { showSortMenu = true },
                            shape = RoundedCornerShape(JobMatchCorners.button),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Sort,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = filter.sortOption.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                imageVector = Icons.Outlined.ArrowDropDown,
                                contentDescription = "Change sort",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            JobSortOption.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.label) },
                                    onClick = {
                                        viewModel.setSort(option)
                                        showSortMenu = false
                                    }
                                )
                            }
                        }
                    }

                    TextButton(onClick = viewModel::clearFilters) {
                        Text("Reset", maxLines = 1)
                    }
                }
            }
        }

        if (state.jobs.isEmpty()) {
            EmptyStateView(
                title = "No matching jobs",
                subtitle = if (state.totalCount > 0) {
                    "Your current search or filters hid ${state.totalCount} stored jobs."
                } else {
                    "Refresh jobs from Home or load Demo Mode in Settings."
                },
                actionLabel = if (state.totalCount > 0) "Clear Filters" else null,
                onAction = if (state.totalCount > 0) viewModel::clearFilters else null
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = JobMatchSpacing.md, vertical = JobMatchSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(JobMatchSpacing.sm)
            ) {
                items(state.jobs, key = { it.id }) { job ->
                    JobCard(
                        job = job,
                        onClick = { onJobClick(job.id) },
                        onToggleSave = { viewModel.toggleSave(job) }
                    )
                }
            }
        }
    }
}
