package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ProjectEntity
import com.example.data.model.ReportEntity
import com.example.data.model.ReportPeriodType
import com.example.export.ReportExporter
import com.example.ui.MainUiState
import com.example.ui.components.KpiBentoCard
import com.example.ui.components.ReportCard

@Composable
fun DashboardScreen(
    uiState: MainUiState,
    onSelectProject: (String?) -> Unit,
    onCreateProject: () -> Unit,
    onCreateReport: (ReportPeriodType) -> Unit,
    onOpenReport: (String) -> Unit,
    onOpenAllReports: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeProject = uiState.activeProject
    val projectMap = uiState.projects.associateBy { it.id }
    val scopedReports = if (activeProject != null) {
        uiState.reports.filter { it.projectId == activeProject.id }
    } else {
        uiState.reports
    }

    val latestProgress = scopedReports.maxByOrNull { it.reportDateMillis }?.progressPercent ?: 0
    val latestWorkers = scopedReports.maxByOrNull { it.reportDateMillis }?.workerCount ?: 0
    val totalSpent = scopedReports.sumOf { it.budgetSpentPeriod }
    val recentReports = scopedReports.take(5)
    val latestBlocker = scopedReports.firstOrNull { it.blockers.isNotBlank() }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        // Hero Banner Card
        item {
            DashboardHeroBanner(
                activeProject = activeProject,
                latestProgress = latestProgress,
                totalReports = scopedReports.size,
                isOnline = uiState.isOnline,
                onCreateProject = onCreateProject,
            )
        }

        // Project Selector Strip (if multiple projects exist)
        if (uiState.projects.isNotEmpty()) {
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    uiState.projects.forEach { project ->
                        val selected = project.id == activeProject?.id
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectProject(project.id) },
                            label = {
                                Text(
                                    text = if (project.code.isNotBlank()) "${project.code} • ${project.name}" else project.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            modifier = Modifier.testTag("project_chip_${project.id}"),
                        )
                    }
                    OutlinedButton(
                        onClick = onCreateProject,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("quick_add_project_button"),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Proyek Baru")
                    }
                }
            }
        }

        // Quick Report Creation Bar (1-Tap Daily / Weekly / Monthly)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Buat Laporan Cepat",
                    style = MaterialTheme.typography.titleMedium,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    QuickReportButton(
                        label = "Harian",
                        icon = Icons.Default.Today,
                        enabled = activeProject != null,
                        onClick = { onCreateReport(ReportPeriodType.HARIAN) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_report_daily_button"),
                    )
                    QuickReportButton(
                        label = "Mingguan",
                        icon = Icons.Default.DateRange,
                        enabled = activeProject != null,
                        onClick = { onCreateReport(ReportPeriodType.MINGGUAN) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_report_weekly_button"),
                    )
                    QuickReportButton(
                        label = "Bulanan",
                        icon = Icons.Default.CalendarMonth,
                        enabled = activeProject != null,
                        onClick = { onCreateReport(ReportPeriodType.BULANAN) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_report_monthly_button"),
                    )
                }
            }
        }

        if (activeProject == null) {
            item {
                EmptyWorkspaceCard(onCreateProject = onCreateProject)
            }
        } else {
            // KPI Bento Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        KpiBentoCard(
                            title = "Progres Proyek",
                            value = "$latestProgress%",
                            subtitle = activeProject.statusEnum.label,
                            icon = Icons.AutoMirrored.Filled.TrendingUp,
                            accentContainer = true,
                            modifier = Modifier.weight(1f),
                        )
                        KpiBentoCard(
                            title = "Total Laporan",
                            value = "${scopedReports.size}",
                            subtitle = "${scopedReports.count { it.periodTypeEnum == ReportPeriodType.HARIAN }} har • ${scopedReports.count { it.periodTypeEnum == ReportPeriodType.MINGGUAN }} mgg",
                            icon = Icons.Default.Assessment,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        KpiBentoCard(
                            title = "Tenaga Kerja",
                            value = "$latestWorkers org",
                            subtitle = "Laporan terbaru",
                            icon = Icons.Default.Group,
                            modifier = Modifier.weight(1f),
                        )
                        KpiBentoCard(
                            title = "Realisasi Biaya",
                            value = ReportExporter.formatRupiah(totalSpent),
                            subtitle = if (activeProject.budgetTotal > 0) {
                                "Dari ${ReportExporter.formatRupiah(activeProject.budgetTotal)}"
                            } else {
                                "Total tercatat"
                            },
                            icon = Icons.Default.Payments,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            if (latestBlocker != null) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                        ),
                        onClick = { onOpenReport(latestBlocker.id) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(14.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = "Kendala aktif",
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Kendala Terakhir (${latestBlocker.periodLabel})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                                Text(
                                    text = latestBlocker.blockers,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // Recent Reports Header
            item {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Laporan Terbaru",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (scopedReports.isNotEmpty()) {
                        TextButton(onClick = onOpenAllReports) {
                            Text("Lihat Semua")
                        }
                    }
                }
            }

            if (recentReports.isEmpty()) {
                item {
                    EmptyReportsCard(onCreateDaily = { onCreateReport(ReportPeriodType.HARIAN) })
                }
            } else {
                items(recentReports, key = { it.id }) { report ->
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

@Composable
private fun DashboardHeroBanner(
    activeProject: ProjectEntity?,
    latestProgress: Int,
    totalReports: Int,
    isOnline: Boolean,
    onCreateProject: () -> Unit,
) {
    Card(
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp),
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_project_banner),
                contentDescription = "Ilustrasi proyek",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xEE0F2342),
                                Color(0xCC1B365D),
                                Color(0x881B365D),
                            ),
                        ),
                    ),
            )
            Column(
                verticalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (isOnline) "SIAP OFFLINE & ONLINE" else "MODE OFFLINE AKTIF",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFFBBF24),
                        fontWeight = FontWeight.Bold,
                    )
                    if (activeProject != null && activeProject.code.isNotBlank()) {
                        Text(
                            text = activeProject.code,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                    }
                }

                Column {
                    Text(
                        text = activeProject?.name ?: "Mulai Catat Proyek Anda",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (activeProject != null) {
                            val loc = activeProject.location.ifBlank { activeProject.category }
                            "$loc • $totalReports laporan • Progres $latestProgress%"
                        } else {
                            "Buat proyek pertama untuk mencatat laporan harian, mingguan, dan bulanan."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.86f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (activeProject == null) {
                    Button(
                        onClick = onCreateProject,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFF59E0B),
                            contentColor = Color(0xFF1F1600),
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("hero_create_project_button"),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Buat Proyek Pertama", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickReportButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
        modifier = modifier,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(4.dp))
            Text(
                text = "+ $label",
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun EmptyWorkspaceCard(onCreateProject: () -> Unit) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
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
                contentDescription = "Ilustrasi belum ada proyek",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(14.dp)),
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Belum Ada Proyek Terdaftar",
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Aplikasi siap langsung digunakan tanpa perlu login. Data tersimpan aman di perangkat dan bisa disinkronkan ke cloud kapan saja.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onCreateProject,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("empty_create_project_button"),
            ) {
                Icon(Icons.Default.FolderOpen, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Tambah Proyek Sekarang")
            }
        }
    }
}

@Composable
private fun EmptyReportsCard(onCreateDaily: () -> Unit) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
        ) {
            Text(
                text = "Belum ada laporan untuk proyek ini",
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Mulai dengan mencatat laporan harian hari ini agar rekap mingguan dan bulanan dapat ditarik otomatis.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            FilledTonalButton(onClick = onCreateDaily) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Buat Laporan Harian")
            }
        }
    }
}
