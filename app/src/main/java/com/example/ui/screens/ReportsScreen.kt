package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ReportPeriodType
import com.example.ui.MainUiState
import com.example.ui.components.ReportCard

@Composable
fun ReportsScreen(
    uiState: MainUiState,
    onSearchChange: (String) -> Unit,
    onSelectPeriodFilter: (ReportPeriodType?) -> Unit,
    onSelectProjectFilter: (String?) -> Unit,
    onOpenReport: (String) -> Unit,
    onCreateReport: (ReportPeriodType) -> Unit,
    modifier: Modifier = Modifier,
) {
    val projectMap = uiState.projects.associateBy { it.id }
    val reports = uiState.filteredReports

    Column(modifier = modifier.fillMaxSize()) {
        // Search & Filter Header
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Cari judul, pekerjaan, atau kendala...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Cari") },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "Hapus pencarian")
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reports_search_input"),
            )

            // Period filter chips
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            ) {
                FilterChip(
                    selected = uiState.selectedPeriodFilter == null,
                    onClick = { onSelectPeriodFilter(null) },
                    label = { Text("Semua (${uiState.reports.size})") },
                    modifier = Modifier.testTag("filter_period_all"),
                )
                ReportPeriodType.entries.forEach { type ->
                    FilterChip(
                        selected = uiState.selectedPeriodFilter == type,
                        onClick = {
                            onSelectPeriodFilter(if (uiState.selectedPeriodFilter == type) null else type)
                        },
                        label = { Text(type.label) },
                        modifier = Modifier.testTag("filter_period_${type.name.lowercase()}"),
                    )
                }
            }

            // Project filter chips
            if (uiState.projects.size > 1) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    FilterChip(
                        selected = uiState.selectedProjectId == null,
                        onClick = { onSelectProjectFilter(null) },
                        label = { Text("Semua Proyek") },
                    )
                    uiState.projects.forEach { project ->
                        FilterChip(
                            selected = uiState.selectedProjectId == project.id,
                            onClick = {
                                onSelectProjectFilter(
                                    if (uiState.selectedProjectId == project.id) null else project.id
                                )
                            },
                            label = {
                                Text(
                                    text = project.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                        )
                    }
                }
            }
        }

        if (reports.isEmpty()) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_empty_report),
                                contentDescription = "Belum ada laporan",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(150.dp)
                                    .clip(RoundedCornerShape(14.dp)),
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "Belum Ada Laporan Ditemukan",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (uiState.projects.isEmpty()) {
                                    "Tambahkan proyek di tab Proyek terlebih dahulu sebelum mencatat laporan."
                                } else {
                                    "Buat laporan harian, mingguan, atau bulanan baru dengan mudah."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (uiState.projects.isNotEmpty()) {
                                Spacer(Modifier.height(14.dp))
                                Button(
                                    onClick = {
                                        onCreateReport(uiState.selectedPeriodFilter ?: ReportPeriodType.HARIAN)
                                    },
                                    modifier = Modifier.testTag("empty_reports_create_button"),
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null)
                                    Text(" Buat Laporan")
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(reports, key = { it.id }) { report ->
                    ReportCard(
                        report = report,
                        project = projectMap[report.projectId],
                        onClick = { onOpenReport(report.id) },
                    )
                }
            }
        }
    }
}
