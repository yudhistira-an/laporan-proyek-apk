package com.example.data.repository

import com.example.data.local.ProjectDao
import com.example.data.local.ReportDao
import com.example.data.model.FieldCondition
import com.example.data.model.ProjectEntity
import com.example.data.model.ReportEntity
import com.example.data.model.ReportPeriodType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class AutoSummaryDraft(
    val sourceReportCount: Int,
    val summaryWork: String,
    val targetNextPeriod: String,
    val progressPercent: Int,
    val averageWorkers: Int,
    val totalWorkHours: Double,
    val totalBudgetSpent: Double,
    val combinedBlockers: String,
    val combinedMaterials: String,
    val combinedSafety: String,
)

class ProjectReportRepository(
    private val projectDao: ProjectDao,
    private val reportDao: ReportDao,
) {
    val activeProjects: Flow<List<ProjectEntity>> = projectDao.observeActiveProjects()
    val activeReports: Flow<List<ReportEntity>> = reportDao.observeActiveReports()

    val unsyncedCount: Flow<Int> = combine(
        projectDao.observeUnsyncedProjectCount(),
        reportDao.observeUnsyncedReportCount(),
    ) { projectsCount, reportsCount -> projectsCount + reportsCount }

    suspend fun saveProject(project: ProjectEntity) {
        val now = System.currentTimeMillis()
        projectDao.upsertProject(
            project.copy(
                updatedAtMillis = now,
                synced = false,
                deleted = false,
            )
        )
    }

    suspend fun deleteProject(projectId: String) {
        val now = System.currentTimeMillis()
        projectDao.softDeleteProject(projectId, now)
        reportDao.softDeleteReportsByProject(projectId, now)
    }

    suspend fun getProjectById(projectId: String): ProjectEntity? =
        projectDao.getProjectById(projectId)

    suspend fun saveReport(report: ReportEntity) {
        val now = System.currentTimeMillis()
        reportDao.upsertReport(
            report.copy(
                updatedAtMillis = now,
                synced = false,
                deleted = false,
            )
        )
    }

    suspend fun deleteReport(reportId: String) {
        reportDao.softDeleteReport(reportId, System.currentTimeMillis())
    }

    suspend fun getReportById(reportId: String): ReportEntity? =
        reportDao.getReportById(reportId)

    suspend fun buildAutoSummary(
        projectId: String,
        targetPeriod: ReportPeriodType,
        anchorDateMillis: Long,
    ): AutoSummaryDraft {
        val (startMillis, endMillis) = periodBounds(targetPeriod, anchorDateMillis)
        val dailyReports = reportDao.getReportsForRange(
            projectId = projectId,
            periodType = ReportPeriodType.HARIAN.name,
            startMillis = startMillis,
            endMillis = endMillis,
        )
        val sourceReports = if (targetPeriod == ReportPeriodType.BULANAN && dailyReports.isEmpty()) {
            reportDao.getReportsForRange(
                projectId = projectId,
                periodType = ReportPeriodType.MINGGUAN.name,
                startMillis = startMillis,
                endMillis = endMillis,
            )
        } else {
            dailyReports
        }

        if (sourceReports.isEmpty()) {
            return AutoSummaryDraft(
                sourceReportCount = 0,
                summaryWork = "",
                targetNextPeriod = "",
                progressPercent = 0,
                averageWorkers = 0,
                totalWorkHours = 0.0,
                totalBudgetSpent = 0.0,
                combinedBlockers = "",
                combinedMaterials = "",
                combinedSafety = "",
            )
        }

        val dateFormat = SimpleDateFormat("dd MMM", Locale.forLanguageTag("id-ID"))
        val summaryLines = sourceReports.mapNotNull { report ->
            val clean = report.summaryWork.trim()
            if (clean.isEmpty()) null
            else "• [${dateFormat.format(Date(report.reportDateMillis))}] ${report.title}: $clean"
        }
        val blockerLines = sourceReports.mapNotNull { report ->
            val clean = report.blockers.trim()
            if (clean.isEmpty()) null
            else "• [${dateFormat.format(Date(report.reportDateMillis))}] $clean"
        }
        val materialLines = sourceReports.mapNotNull { report ->
            val clean = report.materialNotes.trim()
            if (clean.isEmpty()) null else "• $clean"
        }.distinct()
        val safetyLines = sourceReports.mapNotNull { report ->
            val clean = report.safetyNotes.trim()
            if (clean.isEmpty()) null else "• $clean"
        }.distinct()

        val latestReport = sourceReports.maxByOrNull { it.reportDateMillis }
        val avgWorkers = (sourceReports.sumOf { it.workerCount }.toDouble() / sourceReports.size).toInt()
        val totalHours = sourceReports.sumOf { it.workHours }
        val totalBudget = sourceReports.sumOf { it.budgetSpentPeriod }

        return AutoSummaryDraft(
            sourceReportCount = sourceReports.size,
            summaryWork = summaryLines.joinToString("\n"),
            targetNextPeriod = latestReport?.targetNextPeriod.orEmpty(),
            progressPercent = latestReport?.progressPercent ?: 0,
            averageWorkers = avgWorkers,
            totalWorkHours = totalHours,
            totalBudgetSpent = totalBudget,
            combinedBlockers = blockerLines.joinToString("\n"),
            combinedMaterials = materialLines.joinToString("\n"),
            combinedSafety = safetyLines.joinToString("\n"),
        )
    }

    companion object {
        fun periodBounds(periodType: ReportPeriodType, anchorMillis: Long): Pair<Long, Long> {
            val cal = Calendar.getInstance().apply { timeInMillis = anchorMillis }
            return when (periodType) {
                ReportPeriodType.HARIAN -> {
                    cal.set(Calendar.HOUR_OF_DAY, 0)
                    cal.set(Calendar.MINUTE, 0)
                    cal.set(Calendar.SECOND, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                    val start = cal.timeInMillis
                    cal.set(Calendar.HOUR_OF_DAY, 23)
                    cal.set(Calendar.MINUTE, 59)
                    cal.set(Calendar.SECOND, 59)
                    cal.set(Calendar.MILLISECOND, 999)
                    start to cal.timeInMillis
                }
                ReportPeriodType.MINGGUAN -> {
                    cal.firstDayOfWeek = Calendar.MONDAY
                    cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                    cal.set(Calendar.HOUR_OF_DAY, 0)
                    cal.set(Calendar.MINUTE, 0)
                    cal.set(Calendar.SECOND, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                    val start = cal.timeInMillis
                    cal.add(Calendar.DAY_OF_YEAR, 6)
                    cal.set(Calendar.HOUR_OF_DAY, 23)
                    cal.set(Calendar.MINUTE, 59)
                    cal.set(Calendar.SECOND, 59)
                    cal.set(Calendar.MILLISECOND, 999)
                    start to cal.timeInMillis
                }
                ReportPeriodType.BULANAN -> {
                    cal.set(Calendar.DAY_OF_MONTH, 1)
                    cal.set(Calendar.HOUR_OF_DAY, 0)
                    cal.set(Calendar.MINUTE, 0)
                    cal.set(Calendar.SECOND, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                    val start = cal.timeInMillis
                    cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
                    cal.set(Calendar.HOUR_OF_DAY, 23)
                    cal.set(Calendar.MINUTE, 59)
                    cal.set(Calendar.SECOND, 59)
                    cal.set(Calendar.MILLISECOND, 999)
                    start to cal.timeInMillis
                }
            }
        }

        fun formatPeriodLabel(periodType: ReportPeriodType, anchorMillis: Long): String {
            val localeId = Locale.forLanguageTag("id-ID")
            val cal = Calendar.getInstance().apply { timeInMillis = anchorMillis }
            return when (periodType) {
                ReportPeriodType.HARIAN ->
                    SimpleDateFormat("dd MMM yyyy", localeId).format(Date(anchorMillis))
                ReportPeriodType.MINGGUAN -> {
                    val (start, end) = periodBounds(ReportPeriodType.MINGGUAN, anchorMillis)
                    val shortFmt = SimpleDateFormat("dd MMM", localeId)
                    val yearFmt = SimpleDateFormat("yyyy", localeId)
                    val week = cal.get(Calendar.WEEK_OF_YEAR)
                    "Minggu $week (${shortFmt.format(Date(start))} - ${shortFmt.format(Date(end))} ${yearFmt.format(Date(anchorMillis))})"
                }
                ReportPeriodType.BULANAN ->
                    SimpleDateFormat("MMMM yyyy", localeId).format(Date(anchorMillis))
            }
        }

        fun defaultReportTitle(periodType: ReportPeriodType, anchorMillis: Long): String {
            val label = formatPeriodLabel(periodType, anchorMillis)
            return "Laporan ${periodType.label} • $label"
        }

        fun defaultCondition(periodType: ReportPeriodType): FieldCondition =
            if (periodType == ReportPeriodType.HARIAN) FieldCondition.CERAH else FieldCondition.NORMAL
    }
}
