package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.FieldCondition
import com.example.data.model.ProjectEntity
import com.example.data.model.ProjectStatus
import com.example.data.model.ReportEntity
import com.example.data.model.ReportPeriodType
import com.example.data.model.ReportStatus
import com.example.data.network.NetworkMonitor
import com.example.data.repository.AutoSummaryDraft
import com.example.data.repository.ProjectReportRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

data class MainUiState(
    val projects: List<ProjectEntity> = emptyList(),
    val reports: List<ReportEntity> = emptyList(),
    val selectedProjectId: String? = null,
    val selectedPeriodFilter: ReportPeriodType? = null,
    val searchQuery: String = "",
    val isOnline: Boolean = false,
    val unsyncedCount: Int = 0,
) {
    val activeProject: ProjectEntity?
        get() = projects.firstOrNull { it.id == selectedProjectId } ?: projects.firstOrNull()

    val filteredReports: List<ReportEntity>
        get() = reports.filter { report ->
            val matchProject = selectedProjectId == null || report.projectId == selectedProjectId
            val matchPeriod = selectedPeriodFilter == null || report.periodTypeEnum == selectedPeriodFilter
            val q = searchQuery.trim().lowercase()
            val matchSearch = q.isEmpty() ||
                report.title.lowercase().contains(q) ||
                report.summaryWork.lowercase().contains(q) ||
                report.periodLabel.lowercase().contains(q) ||
                report.blockers.lowercase().contains(q)
            matchProject && matchPeriod && matchSearch
        }
}

class MainViewModel(
    private val repository: ProjectReportRepository,
    networkMonitor: NetworkMonitor,
) : ViewModel() {

    private val _selectedProjectId = MutableStateFlow<String?>(null)
    private val _selectedPeriodFilter = MutableStateFlow<ReportPeriodType?>(null)
    private val _searchQuery = MutableStateFlow("")

    private val _autoSummaryDraft = MutableStateFlow<AutoSummaryDraft?>(null)
    val autoSummaryDraft: StateFlow<AutoSummaryDraft?> = _autoSummaryDraft.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val filterFlow = combine(
        _selectedProjectId,
        _selectedPeriodFilter,
        _searchQuery,
    ) { projectId, periodFilter, query ->
        Triple(projectId, periodFilter, query)
    }

    private val dataFlow = combine(
        repository.activeProjects,
        repository.activeReports,
        networkMonitor.isOnline,
        repository.unsyncedCount,
    ) { projects, reports, isOnline, unsynced ->
        DataBundle(projects, reports, isOnline, unsynced)
    }

    val uiState: StateFlow<MainUiState> = combine(dataFlow, filterFlow) { data, filter ->
        val validProjectId = filter.first?.takeIf { id -> data.projects.any { it.id == id } }
        MainUiState(
            projects = data.projects,
            reports = data.reports,
            selectedProjectId = validProjectId,
            selectedPeriodFilter = filter.second,
            searchQuery = filter.third,
            isOnline = data.isOnline,
            unsyncedCount = data.unsynced,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = MainUiState(),
    )

    fun selectProjectFilter(projectId: String?) {
        _selectedProjectId.value = projectId
    }

    fun selectPeriodFilter(periodType: ReportPeriodType?) {
        _selectedPeriodFilter.value = periodType
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun postMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun clearAutoSummaryDraft() {
        _autoSummaryDraft.value = null
    }

    fun generateAutoSummary(
        projectId: String,
        periodType: ReportPeriodType,
        anchorDateMillis: Long,
    ) {
        viewModelScope.launch {
            val draft = repository.buildAutoSummary(projectId, periodType, anchorDateMillis)
            _autoSummaryDraft.value = draft
            if (draft.sourceReportCount == 0) {
                _snackbarMessage.value = "Belum ada laporan sumber pada periode ini untuk direkap."
            } else {
                _snackbarMessage.value = "Berhasil menarik rekap dari ${draft.sourceReportCount} laporan."
            }
        }
    }

    fun saveProject(
        existingId: String?,
        name: String,
        code: String,
        location: String,
        clientOrOwner: String,
        managerName: String,
        category: String,
        startDateMillis: Long,
        targetEndDateMillis: Long,
        budgetTotal: Double,
        status: ProjectStatus,
        onSaved: (String) -> Unit = {},
    ) {
        val cleanName = name.trim().take(120)
        if (cleanName.isEmpty()) {
            _snackbarMessage.value = "Nama proyek wajib diisi."
            return
        }
        viewModelScope.launch {
            val existing = existingId?.let { repository.getProjectById(it) }
            val projectId = existing?.id ?: UUID.randomUUID().toString()
            val entity = ProjectEntity(
                id = projectId,
                name = cleanName,
                code = code.trim().take(32),
                location = location.trim().take(160),
                clientOrOwner = clientOrOwner.trim().take(120),
                managerName = managerName.trim().take(100),
                category = category.trim().take(60),
                startDateMillis = startDateMillis.coerceAtLeast(0L),
                targetEndDateMillis = targetEndDateMillis.coerceAtLeast(startDateMillis.coerceAtLeast(0L)),
                budgetTotal = budgetTotal.coerceAtLeast(0.0),
                status = status.name,
                createdAtMillis = existing?.createdAtMillis ?: System.currentTimeMillis(),
                updatedAtMillis = System.currentTimeMillis(),
                synced = false,
                deleted = false,
            )
            repository.saveProject(entity)
            if (_selectedProjectId.value == null) {
                _selectedProjectId.value = projectId
            }
            _snackbarMessage.value = if (existing == null) "Proyek \"$cleanName\" disimpan." else "Proyek diperbarui."
            onSaved(projectId)
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            repository.deleteProject(projectId)
            if (_selectedProjectId.value == projectId) {
                _selectedProjectId.value = null
            }
            _snackbarMessage.value = "Proyek dihapus."
        }
    }

    fun saveReport(
        existingId: String?,
        projectId: String,
        periodType: ReportPeriodType,
        reportDateMillis: Long,
        periodLabel: String,
        title: String,
        summaryWork: String,
        progressPercent: Int,
        targetNextPeriod: String,
        condition: FieldCondition,
        workerCount: Int,
        workHours: Double,
        materialNotes: String,
        budgetSpentPeriod: Double,
        blockers: String,
        safetyNotes: String,
        photoUris: List<String>,
        reporterName: String,
        status: ReportStatus,
        onSaved: (String) -> Unit = {},
    ) {
        val cleanTitle = title.trim().take(160)
        if (cleanTitle.isEmpty()) {
            _snackbarMessage.value = "Judul laporan wajib diisi."
            return
        }
        if (projectId.isBlank()) {
            _snackbarMessage.value = "Pilih proyek terlebih dahulu."
            return
        }
        viewModelScope.launch {
            val existing = existingId?.let { repository.getReportById(it) }
            val reportId = existing?.id ?: UUID.randomUUID().toString()
            val cleanLabel = periodLabel.trim().ifBlank {
                ProjectReportRepository.formatPeriodLabel(periodType, reportDateMillis)
            }.take(80)

            val entity = ReportEntity(
                id = reportId,
                projectId = projectId,
                periodType = periodType.name,
                reportDateMillis = reportDateMillis.coerceAtLeast(0L),
                periodLabel = cleanLabel,
                title = cleanTitle,
                summaryWork = summaryWork.trim().take(5000),
                progressPercent = progressPercent.coerceIn(0, 100),
                targetNextPeriod = targetNextPeriod.trim().take(3000),
                weatherOrCondition = condition.name,
                workerCount = workerCount.coerceIn(0, 100000),
                workHours = workHours.coerceIn(0.0, 100000.0),
                materialNotes = materialNotes.trim().take(3000),
                budgetSpentPeriod = budgetSpentPeriod.coerceAtLeast(0.0),
                blockers = blockers.trim().take(3000),
                safetyNotes = safetyNotes.trim().take(2000),
                photoUrisCsv = photoUris.take(50).joinToString("|"),
                reporterName = reporterName.trim().take(100),
                status = status.name,
                createdAtMillis = existing?.createdAtMillis ?: System.currentTimeMillis(),
                updatedAtMillis = System.currentTimeMillis(),
                synced = false,
                deleted = false,
            )
            repository.saveReport(entity)
            _snackbarMessage.value = "Laporan ${periodType.label.lowercase()} tersimpan."
            onSaved(reportId)
        }
    }

    fun deleteReport(reportId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteReport(reportId)
            _snackbarMessage.value = "Laporan dihapus."
            onDeleted()
        }
    }

    private data class DataBundle(
        val projects: List<ProjectEntity>,
        val reports: List<ReportEntity>,
        val isOnline: Boolean,
        val unsynced: Int,
    )
}
