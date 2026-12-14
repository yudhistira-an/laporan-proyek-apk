package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.ProjectEntity
import com.example.data.model.ReportEntity
import com.example.export.ReportExporter
import com.example.ui.components.PeriodBadge
import com.example.ui.components.ReportStatusChip

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportDetailScreen(
    report: ReportEntity?,
    project: ProjectEntity?,
    onEdit: (String) -> Unit,
    onDelete: (String) -> Unit,
    onMessage: (String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var showDeleteDialog by remember { mutableStateOf(false) }

    if (showDeleteDialog && report != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Hapus Laporan?") },
            text = { Text("Laporan \"${report.title}\" akan dihapus dari perangkat dan sinkronisasi.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        onDelete(report.id)
                    },
                    modifier = Modifier.testTag("confirm_delete_report_button"),
                ) {
                    Text("Hapus", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Batal")
                }
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Detail Laporan") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("detail_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                },
                actions = {
                    if (report != null) {
                        IconButton(
                            onClick = { onEdit(report.id) },
                            modifier = Modifier.testTag("detail_edit_button"),
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit laporan")
                        }
                        IconButton(
                            onClick = { showDeleteDialog = true },
                            modifier = Modifier.testTag("detail_delete_button"),
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus laporan")
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        if (report == null) {
            Column(
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
            ) {
                Text("Laporan tidak ditemukan", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Button(onClick = onBack) { Text("Kembali") }
            }
            return@Scaffold
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // Header Card
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PeriodBadge(periodType = report.periodTypeEnum)
                                Text(
                                    text = report.periodLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            ReportStatusChip(status = report.statusEnum, synced = report.synced)
                        }

                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = report.title,
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        if (project != null) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${project.name} • ${project.location.ifBlank { project.category }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }

                        Spacer(Modifier.height(14.dp))
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Progres Kumulatif", style = MaterialTheme.typography.labelMedium)
                            Text(
                                text = "${report.progressPercent}%",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { (report.progressPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape),
                            color = MaterialTheme.colorScheme.tertiary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            strokeCap = StrokeCap.Round,
                        )
                    }
                }
            }

            // Export / Share Action Row
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    FilledTonalButton(
                        onClick = {
                            val textBody = ReportExporter.buildFormattedTextReport(project, report)
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, report.title)
                                putExtra(Intent.EXTRA_TEXT, textBody)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Bagikan Laporan"))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("share_text_report_button"),
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Bagikan Teks")
                    }
                    Button(
                        onClick = {
                            try {
                                val pdfUri = ReportExporter.exportReportToPdf(context, project, report)
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/pdf"
                                    putExtra(Intent.EXTRA_STREAM, pdfUri)
                                    putExtra(Intent.EXTRA_SUBJECT, report.title)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Ekspor PDF Laporan"))
                            } catch (e: Exception) {
                                onMessage("Gagal membuat PDF: ${e.localizedMessage ?: "Kesalahan"}")
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_pdf_report_button"),
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ekspor PDF")
                    }
                }
            }

            // Work Summary & Next Plan
            item {
                DetailSectionCard(
                    title = "Pekerjaan Terlaksana",
                    body = report.summaryWork.ifBlank { "Belum ada catatan pekerjaan." },
                )
            }

            item {
                DetailSectionCard(
                    title = "Rencana Periode Berikutnya",
                    body = report.targetNextPeriod.ifBlank { "-" },
                )
            }

            // Resources & Cost
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(16.dp),
                    ) {
                        Text("Sumber Daya & Biaya", style = MaterialTheme.typography.titleSmall)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        InfoRow("Kondisi / Cuaca", report.conditionEnum.label)
                        InfoRow("Tenaga Kerja", "${report.workerCount} orang")
                        InfoRow("Total Jam Kerja", "${report.workHours} jam")
                        InfoRow("Biaya Periode Ini", ReportExporter.formatRupiah(report.budgetSpentPeriod))
                        InfoRow("Pelapor", report.reporterName.ifBlank { "-" })
                        if (report.materialNotes.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text("Material & Peralatan", style = MaterialTheme.typography.labelMedium)
                            Text(report.materialNotes, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            if (report.blockers.isNotBlank()) {
                item {
                    DetailSectionCard(
                        title = "Kendala & Risiko",
                        body = report.blockers,
                        isWarning = true,
                    )
                }
            }

            if (report.safetyNotes.isNotBlank()) {
                item {
                    DetailSectionCard(
                        title = "Catatan K3 & Keamanan",
                        body = report.safetyNotes,
                    )
                }
            }

            if (report.photoUris.isNotEmpty()) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(16.dp),
                        ) {
                            Text(
                                text = "Dokumentasi Foto (${report.photoUris.size})",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                            ) {
                                report.photoUris.forEach { uri ->
                                    AsyncImage(
                                        model = uri,
                                        contentDescription = "Foto dokumentasi proyek",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(140.dp)
                                            .clip(RoundedCornerShape(12.dp)),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun DetailSectionCard(
    title: String,
    body: String,
    isWarning: Boolean = false,
) {
    val bg = if (isWarning) {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val fg = if (isWarning) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = bg),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = fg)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = fg)
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
        )
    }
}
