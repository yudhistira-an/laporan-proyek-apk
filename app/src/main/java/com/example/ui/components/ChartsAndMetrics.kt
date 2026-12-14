package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.data.model.ProjectEntity
import com.example.data.model.ReportEntity
import com.example.data.model.ReportPeriodType
import com.example.export.ReportExporter

@Composable
fun ProgressTrendChartCard(
    project: ProjectEntity?,
    reports: List<ReportEntity>,
    modifier: Modifier = Modifier,
) {
    val sortedReports = reports
        .sortedBy { it.reportDateMillis }
        .takeLast(10)

    val lineColor = MaterialTheme.colorScheme.tertiary
    val fillTop = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.28f)
    val fillBottom = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.02f)
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val dotOuterColor = MaterialTheme.colorScheme.surface

    val totalBudgetSpent = reports.sumOf { it.budgetSpentPeriod }
    val budgetTotal = project?.budgetTotal ?: 0.0
    val budgetRatio = if (budgetTotal > 0.0) (totalBudgetSpent / budgetTotal).toFloat().coerceIn(0f, 1f) else 0f

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    Text(
                        text = "Tren Progres Proyek",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = if (sortedReports.isEmpty()) "Belum ada data progres" else "${sortedReports.size} laporan terakhir",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val latestPercent = sortedReports.lastOrNull()?.progressPercent ?: 0
                Text(
                    text = "$latestPercent%",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }

            Spacer(Modifier.height(14.dp))

            if (sortedReports.isNotEmpty()) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp),
                ) {
                    val w = size.width
                    val h = size.height
                    val padH = 10.dp.toPx()
                    val padV = 12.dp.toPx()
                    val chartW = (w - padH * 2).coerceAtLeast(1f)
                    val chartH = (h - padV * 2).coerceAtLeast(1f)

                    // Horizontal reference lines (0%, 50%, 100%)
                    listOf(0f, 0.5f, 1f).forEach { ratio ->
                        val y = padV + chartH * (1f - ratio)
                        drawLine(
                            color = gridColor,
                            start = Offset(padH, y),
                            end = Offset(w - padH, y),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }

                    val points = if (sortedReports.size == 1) {
                        val y = padV + chartH * (1f - (sortedReports.first().progressPercent / 100f))
                        listOf(Offset(padH + chartW / 2f, y))
                    } else {
                        sortedReports.mapIndexed { idx, rep ->
                            val x = padH + chartW * (idx.toFloat() / (sortedReports.size - 1))
                            val y = padV + chartH * (1f - (rep.progressPercent / 100f).coerceIn(0f, 1f))
                            Offset(x, y)
                        }
                    }

                    if (points.size >= 2) {
                        val linePath = Path().apply {
                            moveTo(points.first().x, points.first().y)
                            points.drop(1).forEach { lineTo(it.x, it.y) }
                        }
                        val fillPath = Path().apply {
                            moveTo(points.first().x, padV + chartH)
                            points.forEach { lineTo(it.x, it.y) }
                            lineTo(points.last().x, padV + chartH)
                            close()
                        }
                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(listOf(fillTop, fillBottom)),
                        )
                        drawPath(
                            path = linePath,
                            color = lineColor,
                            style = Stroke(
                                width = 3.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                            ),
                        )
                    }

                    points.forEach { pt ->
                        drawCircle(
                            color = dotOuterColor,
                            radius = 6.dp.toPx(),
                            center = pt,
                        )
                        drawCircle(
                            color = lineColor,
                            radius = 4.dp.toPx(),
                            center = pt,
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = sortedReports.first().periodLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = sortedReports.last().periodLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Breakdown counts
            val harianCount = reports.count { it.periodTypeEnum == ReportPeriodType.HARIAN }
            val mingguanCount = reports.count { it.periodTypeEnum == ReportPeriodType.MINGGUAN }
            val bulananCount = reports.count { it.periodTypeEnum == ReportPeriodType.BULANAN }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                BreakdownChip("Harian", harianCount, Modifier.weight(1f))
                BreakdownChip("Mingguan", mingguanCount, Modifier.weight(1f))
                BreakdownChip("Bulanan", bulananCount, Modifier.weight(1f))
            }

            if (budgetTotal > 0.0 || totalBudgetSpent > 0.0) {
                Spacer(Modifier.height(16.dp))
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Serapan Biaya",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = if (budgetTotal > 0.0) {
                            "${ReportExporter.formatRupiah(totalBudgetSpent)} / ${ReportExporter.formatRupiah(budgetTotal)}"
                        } else {
                            ReportExporter.formatRupiah(totalBudgetSpent)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                if (budgetTotal > 0.0) {
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { budgetRatio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(CircleShape),
                        color = if (budgetRatio > 0.9f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        strokeCap = StrokeCap.Round,
                    )
                }
            }
        }
    }
}

@Composable
private fun BreakdownChip(
    label: String,
    count: Int,
    modifier: Modifier = Modifier,
) {
    Card(
        shape = MaterialTheme.shapes.small,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
        modifier = modifier,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
