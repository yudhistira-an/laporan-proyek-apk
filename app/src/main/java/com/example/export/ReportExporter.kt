package com.example.export

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.data.model.ProjectEntity
import com.example.data.model.ReportEntity
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReportExporter {
    private val idLocale = Locale.forLanguageTag("id-ID")

    fun formatRupiah(amount: Double): String {
        val formatter = NumberFormat.getCurrencyInstance(idLocale).apply {
            maximumFractionDigits = 0
        }
        return formatter.format(amount)
    }

    fun formatDate(millis: Long): String =
        SimpleDateFormat("dd MMM yyyy", idLocale).format(Date(millis))

    fun buildFormattedTextReport(project: ProjectEntity?, report: ReportEntity): String {
        val projectName = project?.name ?: "Proyek"
        val projectCode = project?.code?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
        return buildString {
            appendLine("*LAPORAN ${report.periodTypeEnum.label.uppercase(idLocale)} PROYEK*")
            appendLine("Proyek: $projectName$projectCode")
            if (!project?.location.isNullOrBlank()) {
                appendLine("Lokasi: ${project.location}")
            }
            appendLine("Periode: ${report.periodLabel}")
            appendLine("Judul: ${report.title}")
            appendLine("Status: ${report.statusEnum.label} | Kondisi: ${report.conditionEnum.label}")
            appendLine("Progres Kumulatif: ${report.progressPercent}%")
            appendLine()
            appendLine("*Pekerjaan Terlaksana:*")
            appendLine(report.summaryWork.ifBlank { "-" })
            appendLine()
            appendLine("*Rencana Periode Berikutnya:*")
            appendLine(report.targetNextPeriod.ifBlank { "-" })
            appendLine()
            appendLine("*Sumber Daya & Biaya:*")
            appendLine("- Tenaga Kerja: ${report.workerCount} orang")
            appendLine("- Jam Kerja: ${report.workHours} jam")
            appendLine("- Biaya Periode Ini: ${formatRupiah(report.budgetSpentPeriod)}")
            if (report.materialNotes.isNotBlank()) {
                appendLine("- Material & Alat: ${report.materialNotes}")
            }
            if (report.blockers.isNotBlank()) {
                appendLine()
                appendLine("*Kendala / Risiko:*")
                appendLine(report.blockers)
            }
            if (report.safetyNotes.isNotBlank()) {
                appendLine()
                appendLine("*Catatan K3 / Keamanan:*")
                appendLine(report.safetyNotes)
            }
            if (report.reporterName.isNotBlank()) {
                appendLine()
                appendLine("Pelapor: ${report.reporterName}")
            }
        }.trim()
    }

    fun exportReportToPdf(
        context: Context,
        project: ProjectEntity?,
        report: ReportEntity,
    ): Uri {
        val pdfDocument = PdfDocument()
        val pageWidth = 595 // A4 width in points (72 dpi)
        val pageHeight = 842 // A4 height in points
        val margin = 40f
        val contentWidth = (pageWidth - margin * 2).toInt()

        val headerBgPaint = Paint().apply { color = Color.parseColor("#1B365D") }
        val accentPaint = Paint().apply { color = Color.parseColor("#D97706") }
        val dividerPaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E2E8F0")
            textSize = 11f
        }
        val sectionTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1B365D")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 10.5f
        }
        val metaLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 9.5f
        }

        var pageNumber = 1
        var page = pdfDocument.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas

        // Top Header Band
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 106f, headerBgPaint)
        canvas.drawRect(0f, 102f, pageWidth.toFloat(), 106f, accentPaint)
        canvas.drawText(
            "LAPORAN ${report.periodTypeEnum.label.uppercase(idLocale)} PROYEK",
            margin,
            40f,
            titlePaint,
        )
        canvas.drawText(
            "${project?.name ?: "Proyek"} • ${report.periodLabel}",
            margin,
            64f,
            subTitlePaint,
        )
        canvas.drawText(
            "Dicetak: ${formatDate(System.currentTimeMillis())} • Status: ${report.statusEnum.label}",
            margin,
            84f,
            subTitlePaint,
        )

        var y = 130f

        fun ensureSpace(neededHeight: Float) {
            if (y + neededHeight > pageHeight - margin) {
                pdfDocument.finishPage(page)
                pageNumber += 1
                page = pdfDocument.startPage(
                    PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                )
                canvas = page.canvas
                y = margin
            }
        }

        fun drawWrappedSection(heading: String, content: String) {
            val text = content.ifBlank { "-" }
            val layout = StaticLayout.Builder
                .obtain(text, 0, text.length, bodyPaint, contentWidth)
                .setLineSpacing(3f, 1f)
                .build()
            ensureSpace(26f + layout.height + 14f)
            canvas.drawText(heading, margin, y, sectionTitlePaint)
            y += 14f
            canvas.save()
            canvas.translate(margin, y)
            layout.draw(canvas)
            canvas.restore()
            y += layout.height + 16f
        }

        // Metadata Grid
        drawWrappedSection(
            "Informasi Umum",
            buildString {
                appendLine("Judul Laporan: ${report.title}")
                appendLine("Progres Kumulatif: ${report.progressPercent}%")
                appendLine("Kondisi / Cuaca: ${report.conditionEnum.label}")
                appendLine("Lokasi: ${project?.location?.ifBlank { "-" } ?: "-"}")
                append("Pelapor: ${report.reporterName.ifBlank { "-" }}")
            },
        )
        canvas.drawLine(margin, y - 8f, pageWidth - margin, y - 8f, dividerPaint)

        drawWrappedSection("Pekerjaan Terlaksana", report.summaryWork)
        drawWrappedSection("Rencana Periode Berikutnya", report.targetNextPeriod)
        drawWrappedSection(
            "Sumber Daya, Material & Anggaran",
            buildString {
                appendLine("Tenaga Kerja: ${report.workerCount} orang  |  Total Jam Kerja: ${report.workHours} jam")
                appendLine("Biaya Periode Ini: ${formatRupiah(report.budgetSpentPeriod)}")
                append("Material & Peralatan: ${report.materialNotes.ifBlank { "-" }}")
            },
        )
        drawWrappedSection("Kendala & Risiko", report.blockers)
        drawWrappedSection("Catatan K3 & Keamanan", report.safetyNotes)

        ensureSpace(24f)
        canvas.drawText(
            "Dibuat melalui aplikasi Laporan Proyek (Halaman $pageNumber)",
            margin,
            pageHeight - 24f,
            metaLabelPaint,
        )

        pdfDocument.finishPage(page)

        val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val safeTitle = report.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32)
        val outFile = File(reportsDir, "Laporan_${report.periodType}_${safeTitle}.pdf")
        FileOutputStream(outFile).use { stream ->
            pdfDocument.writeTo(stream)
        }
        pdfDocument.close()

        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile,
        )
    }

    fun buildCsvBackup(projects: List<ProjectEntity>, reports: List<ReportEntity>): String {
        val projectMap = projects.associateBy { it.id }
        fun esc(value: String): String = "\"${value.replace("\"", "\"\"").replace("\n", " ")}\""
        return buildString {
            appendLine("JenisLaporan,KodeProyek,NamaProyek,Periode,Tanggal,Judul,ProgresPersen,Pekerja,JamKerja,Biaya,Kondisi,Status,PekerjaanTerlaksana,RencanaBerikutnya,Kendala,Material,K3,Pelapor")
            reports.forEach { report ->
                val proj = projectMap[report.projectId]
                appendLine(
                    listOf(
                        esc(report.periodTypeEnum.label),
                        esc(proj?.code.orEmpty()),
                        esc(proj?.name ?: "Proyek"),
                        esc(report.periodLabel),
                        esc(formatDate(report.reportDateMillis)),
                        esc(report.title),
                        report.progressPercent.toString(),
                        report.workerCount.toString(),
                        report.workHours.toString(),
                        report.budgetSpentPeriod.toLong().toString(),
                        esc(report.conditionEnum.label),
                        esc(report.statusEnum.label),
                        esc(report.summaryWork),
                        esc(report.targetNextPeriod),
                        esc(report.blockers),
                        esc(report.materialNotes),
                        esc(report.safetyNotes),
                        esc(report.reporterName),
                    ).joinToString(",")
                )
            }
        }
    }

    fun buildJsonBackup(projects: List<ProjectEntity>, reports: List<ReportEntity>): String {
        val root = JSONObject()
        root.put("exportedAtMillis", System.currentTimeMillis())
        val projectsArr = JSONArray()
        projects.forEach { p ->
            projectsArr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("code", p.code)
                    put("location", p.location)
                    put("clientOrOwner", p.clientOrOwner)
                    put("managerName", p.managerName)
                    put("category", p.category)
                    put("budgetTotal", p.budgetTotal)
                    put("status", p.status)
                }
            )
        }
        val reportsArr = JSONArray()
        reports.forEach { r ->
            reportsArr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("projectId", r.projectId)
                    put("periodType", r.periodType)
                    put("reportDateMillis", r.reportDateMillis)
                    put("periodLabel", r.periodLabel)
                    put("title", r.title)
                    put("summaryWork", r.summaryWork)
                    put("progressPercent", r.progressPercent)
                    put("targetNextPeriod", r.targetNextPeriod)
                    put("weatherOrCondition", r.weatherOrCondition)
                    put("workerCount", r.workerCount)
                    put("workHours", r.workHours)
                    put("materialNotes", r.materialNotes)
                    put("budgetSpentPeriod", r.budgetSpentPeriod)
                    put("blockers", r.blockers)
                    put("safetyNotes", r.safetyNotes)
                    put("reporterName", r.reporterName)
                    put("status", r.status)
                }
            )
        }
        root.put("projects", projectsArr)
        root.put("reports", reportsArr)
        return root.toString(2)
    }
}
