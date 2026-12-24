package com.jobmatch.app.ui.screens.jobs

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jobmatch.app.domain.model.JobSourceType
import com.jobmatch.app.domain.model.WorkMode
import com.jobmatch.app.ui.components.EmptyStateView
import com.jobmatch.app.ui.components.JobCard

@Composable
fun AllJobsScreen(
    onJobClick: (String) -> Unit,
    viewModel: AllJobsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val filter = state.filter

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filter.minScore >= 60,
                    onClick = { viewModel.setMinScore(if (filter.minScore >= 60) 0 else 60) },
                    label = { Text("Score ≥ 60") }
                )
                FilterChip(
                    selected = filter.minScore >= 80,
                    onClick = { viewModel.setMinScore(if (filter.minScore >= 80) 0 else 80) },
                    label = { Text("Score ≥ 80") }
                )
                WorkMode.entries.filter { it != WorkMode.UNSPECIFIED }.forEach { mode ->
                    FilterChip(
                        selected = filter.workMode == mode,
                        onClick = { viewModel.setWorkMode(if (filter.workMode == mode) null else mode) },
                        label = { Text(mode.label) }
                    )
                }
                FilterChip(
                    selected = filter.locationFilter.equals("India", ignoreCase = true),
                    onClick = {
                        viewModel.setLocation(
                            if (filter.locationFilter.equals("India", ignoreCase = true)) "" else "India"
                        )
                    },
                    label = { Text("India") }
                )
                FilterChip(
                    selected = filter.maxDaysOld == 3,
                    onClick = { viewModel.setMaxDaysOld(if (filter.maxDaysOld == 3) null else 3) },
                    label = { Text("Last 3 days") }
                )
                FilterChip(
                    selected = filter.maxExperienceYears == 3,
                    onClick = { viewModel.setMaxExperience(if (filter.maxExperienceYears == 3) null else 3) },
                    label = { Text("≤ 3 yrs exp") }
                )
                JobSourceType.entries.filter { it != JobSourceType.DEMO }.forEach { src ->
                    FilterChip(
                        selected = filter.sourceFilter == src,
                        onClick = { viewModel.setSource(if (filter.sourceFilter == src) null else src) },
                        label = { Text(src.displayName) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${state.jobs.size} of ${state.totalCount} jobs",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    JobSortOption.entries.forEach { sort ->
                        FilterChip(
                            selected = filter.sortOption == sort,
                            onClick = { viewModel.setSort(sort) },
                            label = { Text(sort.label) }
                        )
                    }
                    TextButton(onClick = viewModel::clearFilters) {
                        Text("Reset")
                    }
                }
            }
        }

        if (state.jobs.isEmpty()) {
            EmptyStateView(
                title = "No matching jobs",
                subtitle = "Try clearing your search or filters, or refresh jobs from Today."
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.jobs, key = { it.id }) { job ->
                    JobCard(job = job, onClick = { onJobClick(job.id) })
                }
            }
        }
    }
}
