package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesomeMotion
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.FieldCondition
import com.example.data.model.ProjectEntity
import com.example.data.model.ReportEntity
import com.example.data.model.ReportPeriodType
import com.example.data.model.ReportStatus
import com.example.data.repository.AutoSummaryDraft
import com.example.data.repository.ProjectReportRepository
import com.example.export.ReportExporter
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportEditorScreen(
    projects: List<ProjectEntity>,
    initialProjectId: String?,
    initialPeriodType: ReportPeriodType,
    existingReport: ReportEntity?,
    autoSummaryDraft: AutoSummaryDraft?,
    onRequestAutoSummary: (projectId: String, periodType: ReportPeriodType, anchorMillis: Long) -> Unit,
    onConsumeAutoSummary: () -> Unit,
    onSave: (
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
    ) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current

    var selectedProjectId by remember {
        mutableStateOf(
            existingReport?.projectId
                ?: initialProjectId
                ?: projects.firstOrNull()?.id.orEmpty(),
        )
    }
    var periodType by remember {
        mutableStateOf(existingReport?.periodTypeEnum ?: initialPeriodType)
    }
    var reportDateMillis by remember {
        mutableLongStateOf(existingReport?.reportDateMillis ?: System.currentTimeMillis())
    }
    var periodLabel by remember {
        mutableStateOf(
            existingReport?.periodLabel
                ?: ProjectReportRepository.formatPeriodLabel(periodType, reportDateMillis),
        )
    }
    var title by remember {
        mutableStateOf(
            existingReport?.title
                ?: ProjectReportRepository.defaultReportTitle(periodType, reportDateMillis),
        )
    }
    var titleEditedManually by remember { mutableStateOf(existingReport != null) }

    var summaryWork by remember { mutableStateOf(existingReport?.summaryWork.orEmpty()) }
    var progressPercent by remember { mutableIntStateOf(existingReport?.progressPercent ?: 0) }
    var targetNextPeriod by remember { mutableStateOf(existingReport?.targetNextPeriod.orEmpty()) }
    var condition by remember {
        mutableStateOf(existingReport?.conditionEnum ?: ProjectReportRepository.defaultCondition(periodType))
    }
    var workerCountText by remember {
        mutableStateOf(existingReport?.workerCount?.takeIf { it > 0 }?.toString().orEmpty())
    }
    var workHoursText by remember {
        mutableStateOf(existingReport?.workHours?.takeIf { it > 0.0 }?.toString().orEmpty())
    }
    var budgetSpentText by remember {
        mutableStateOf(
            existingReport?.budgetSpentPeriod?.takeIf { it > 0.0 }?.toLong()?.toString().orEmpty(),
        )
    }
    var materialNotes by remember { mutableStateOf(existingReport?.materialNotes.orEmpty()) }
    var blockers by remember { mutableStateOf(existingReport?.blockers.orEmpty()) }
    var safetyNotes by remember { mutableStateOf(existingReport?.safetyNotes.orEmpty()) }
    var reporterName by remember { mutableStateOf(existingReport?.reporterName.orEmpty()) }
    var reportStatus by remember { mutableStateOf(existingReport?.statusEnum ?: ReportStatus.FINAL) }

    val photoUris = remember {
        mutableStateListOf<String>().apply {
            existingReport?.photoUris?.let { addAll(it) }
        }
    }

    var showDatePicker by remember { mutableStateOf(false) }
    var projectMenuExpanded by remember { mutableStateOf(false) }

    // Apply Auto-Summary draft when pulled from Room
    LaunchedEffect(autoSummaryDraft) {
        if (autoSummaryDraft != null && autoSummaryDraft.sourceReportCount > 0) {
            summaryWork = autoSummaryDraft.summaryWork
            if (autoSummaryDraft.targetNextPeriod.isNotBlank()) {
                targetNextPeriod = autoSummaryDraft.targetNextPeriod
            }
            if (autoSummaryDraft.progressPercent > 0) {
                progressPercent = autoSummaryDraft.progressPercent
            }
            if (autoSummaryDraft.averageWorkers > 0) {
                workerCountText = autoSummaryDraft.averageWorkers.toString()
            }
            if (autoSummaryDraft.totalWorkHours > 0) {
                workHoursText = autoSummaryDraft.totalWorkHours.toString()
            }
            if (autoSummaryDraft.totalBudgetSpent > 0) {
                budgetSpentText = autoSummaryDraft.totalBudgetSpent.toLong().toString()
            }
            if (autoSummaryDraft.combinedMaterials.isNotBlank()) {
                materialNotes = autoSummaryDraft.combinedMaterials
            }
            if (autoSummaryDraft.combinedBlockers.isNotBlank()) {
                blockers = autoSummaryDraft.combinedBlockers
            }
            if (autoSummaryDraft.combinedSafety.isNotBlank()) {
                safetyNotes = autoSummaryDraft.combinedSafety
            }
            onConsumeAutoSummary()
        } else if (autoSummaryDraft != null) {
            onConsumeAutoSummary()
        }
    }

    // Zero-permission Android Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 8),
    ) { uris ->
        uris.forEach { uri ->
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            } catch (_: Exception) {
                // Non-persistable picker URI still works during session
            }
            val uriStr = uri.toString()
            if (!photoUris.contains(uriStr)) {
                photoUris.add(uriStr)
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = reportDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { picked ->
                            reportDateMillis = picked
                            periodLabel = ProjectReportRepository.formatPeriodLabel(periodType, picked)
                            if (!titleEditedManually) {
                                title = ProjectReportRepository.defaultReportTitle(periodType, picked)
                            }
                        }
                        showDatePicker = false
                    },
                ) {
                    Text("Pilih")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Batal")
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(if (existingReport == null) "Buat Laporan Baru" else "Edit Laporan")
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("editor_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            onSave(
                                existingReport?.id,
                                selectedProjectId,
                                periodType,
                                reportDateMillis,
                                periodLabel,
                                title,
                                summaryWork,
                                progressPercent,
                                targetNextPeriod,
                                condition,
                                workerCountText.toIntOrNull() ?: 0,
                                workHoursText.toDoubleOrNull() ?: 0.0,
                                materialNotes,
                                budgetSpentText.toDoubleOrNull() ?: 0.0,
                                blockers,
                                safetyNotes,
                                photoUris.toList(),
                                reporterName,
                                reportStatus,
                            )
                        },
                        modifier = Modifier.testTag("editor_save_top_button"),
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Simpan")
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // 1. Project Picker & Period Type
            item {
                val activeProj = projects.firstOrNull { it.id == selectedProjectId }
                ExposedDropdownMenuBox(
                    expanded = projectMenuExpanded,
                    onExpandedChange = { projectMenuExpanded = it },
                ) {
                    OutlinedTextField(
                        value = activeProj?.let {
                            if (it.code.isNotBlank()) "${it.code} • ${it.name}" else it.name
                        } ?: "Pilih Proyek",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Proyek") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = projectMenuExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .testTag("editor_project_dropdown"),
                    )
                    ExposedDropdownMenu(
                        expanded = projectMenuExpanded,
                        onDismissRequest = { projectMenuExpanded = false },
                    ) {
                        projects.forEach { proj ->
                            DropdownMenuItem(
                                text = { Text(proj.name) },
                                onClick = {
                                    selectedProjectId = proj.id
                                    projectMenuExpanded = false
                                },
                            )
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Jenis Laporan", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReportPeriodType.entries.forEach { type ->
                            FilterChip(
                                selected = periodType == type,
                                onClick = {
                                    periodType = type
                                    periodLabel = ProjectReportRepository.formatPeriodLabel(type, reportDateMillis)
                                    if (!titleEditedManually) {
                                        title = ProjectReportRepository.defaultReportTitle(type, reportDateMillis)
                                    }
                                },
                                label = { Text(type.label) },
                                modifier = Modifier.testTag("editor_period_${type.name.lowercase()}"),
                            )
                        }
                    }
                }
            }

            // Smart Auto-Aggregate Button for Weekly and Monthly reports!
            if (periodType != ReportPeriodType.HARIAN && selectedProjectId.isNotBlank()) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = if (periodType == ReportPeriodType.MINGGUAN) {
                                    "Rekap Otomatis dari Laporan Harian"
                                } else {
                                    "Rekap Otomatis Bulanan"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Gabungkan pekerjaan, jam kerja, biaya, material, dan kendala dari laporan periode berjalan secara instan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Spacer(Modifier.height(10.dp))
                            FilledTonalButton(
                                onClick = {
                                    onRequestAutoSummary(selectedProjectId, periodType, reportDateMillis)
                                },
                                modifier = Modifier.testTag("auto_summary_button"),
                            ) {
                                Icon(Icons.Default.AutoAwesomeMotion, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Tarik Rekap Otomatis")
                            }
                        }
                    }
                }
            }

            // Date & Period Label
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedTextField(
                        value = periodLabel,
                        onValueChange = { periodLabel = it.take(80) },
                        label = { Text("Label Periode") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                        modifier = Modifier.testTag("editor_date_picker_button"),
                    ) {
                        Icon(Icons.Default.CalendarToday, contentDescription = "Pilih tanggal", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(ReportExporter.formatDate(reportDateMillis))
                    }
                }
            }

            // Title & Summary
            item {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it.take(160)
                        titleEditedManually = true
                    },
                    label = { Text("Judul Laporan *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_title_input"),
                )
            }

            item {
                OutlinedTextField(
                    value = summaryWork,
                    onValueChange = { summaryWork = it.take(5000) },
                    label = { Text("Ringkasan Pekerjaan Terlaksana") },
                    placeholder = { Text("Catat aktivitas utama yang selesai dikerjakan...") },
                    minLines = 3,
                    maxLines = 8,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_summary_input"),
                )
            }

            // Progress Slider
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Progres Kumulatif Proyek", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "$progressPercent%",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Slider(
                            value = progressPercent.toFloat(),
                            onValueChange = { progressPercent = it.roundToInt().coerceIn(0, 100) },
                            valueRange = 0f..100f,
                            modifier = Modifier.testTag("editor_progress_slider"),
                        )
                    }
                }
            }

            // Next Period Plan
            item {
                OutlinedTextField(
                    value = targetNextPeriod,
                    onValueChange = { targetNextPeriod = it.take(3000) },
                    label = { Text("Rencana / Target Periode Berikutnya") },
                    minLines = 2,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_next_plan_input"),
                )
            }

            // Field Condition
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Kondisi Lapangan / Cuaca", style = MaterialTheme.typography.labelLarge)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        FieldCondition.entries.forEach { cond ->
                            FilterChip(
                                selected = condition == cond,
                                onClick = { condition = cond },
                                label = { Text(cond.label) },
                            )
                        }
                    }
                }
            }

            // Resources & Budget
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedTextField(
                        value = workerCountText,
                        onValueChange = { workerCountText = it.filter { ch -> ch.isDigit() }.take(6) },
                        label = { Text("Tenaga Kerja") },
                        suffix = { Text("org") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = workHoursText,
                        onValueChange = { text ->
                            workHoursText = text.filter { ch -> ch.isDigit() || ch == '.' }.take(7)
                        },
                        label = { Text("Jam Kerja") },
                        suffix = { Text("jam") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = budgetSpentText,
                    onValueChange = { budgetSpentText = it.filter { ch -> ch.isDigit() }.take(14) },
                    label = { Text("Biaya Terpakai Periode Ini (Rp)") },
                    prefix = { Text("Rp ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item {
                OutlinedTextField(
                    value = materialNotes,
                    onValueChange = { materialNotes = it.take(3000) },
                    label = { Text("Material & Peralatan") },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item {
                OutlinedTextField(
                    value = blockers,
                    onValueChange = { blockers = it.take(3000) },
                    label = { Text("Kendala / Risiko / Isu Lapangan") },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item {
                OutlinedTextField(
                    value = safetyNotes,
                    onValueChange = { safetyNotes = it.take(2000) },
                    label = { Text("Catatan K3 & Keamanan") },
                    singleLine = false,
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Photo Picker Attachments (Zero-Permission Android Photo Picker)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Dokumentasi Foto (${photoUris.size})", style = MaterialTheme.typography.labelLarge)
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.testTag("editor_add_photo_button"),
                        ) {
                            Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Tambah Foto")
                        }
                    }

                    if (photoUris.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                        ) {
                            photoUris.forEach { uriStr ->
                                Box(modifier = Modifier.size(96.dp)) {
                                    AsyncImage(
                                        model = uriStr,
                                        contentDescription = "Foto dokumentasi proyek",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(12.dp)),
                                    )
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                        shape = RoundedCornerShape(50),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(26.dp),
                                    ) {
                                        IconButton(
                                            onClick = { photoUris.remove(uriStr) },
                                            modifier = Modifier.fillMaxSize(),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Hapus foto",
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Reporter & Status
            item {
                OutlinedTextField(
                    value = reporterName,
                    onValueChange = { reporterName = it.take(100) },
                    label = { Text("Nama Pelapor / Penanggung Jawab") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Status Laporan", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReportStatus.entries.forEach { st ->
                            FilterChip(
                                selected = reportStatus == st,
                                onClick = { reportStatus = st },
                                label = { Text(st.label) },
                            )
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = {
                        onSave(
                            existingReport?.id,
                            selectedProjectId,
                            periodType,
                            reportDateMillis,
                            periodLabel,
                            title,
                            summaryWork,
                            progressPercent,
                            targetNextPeriod,
                            condition,
                            workerCountText.toIntOrNull() ?: 0,
                            workHoursText.toDoubleOrNull() ?: 0.0,
                            materialNotes,
                            budgetSpentText.toDoubleOrNull() ?: 0.0,
                            blockers,
                            safetyNotes,
                            photoUris.toList(),
                            reporterName,
                            reportStatus,
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("editor_save_bottom_button"),
                ) {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Simpan Laporan ${periodType.label}")
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
