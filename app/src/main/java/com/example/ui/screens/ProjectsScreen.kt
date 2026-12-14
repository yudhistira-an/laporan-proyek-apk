package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ProjectEntity
import com.example.data.model.ProjectStatus
import com.example.export.ReportExporter
import com.example.ui.MainUiState
import com.example.ui.components.ProgressTrendChartCard
import com.example.ui.components.ProjectStatusBadge

@Composable
fun ProjectsScreen(
    uiState: MainUiState,
    showEditorModal: Boolean,
    editingProject: ProjectEntity?,
    onOpenCreateModal: () -> Unit,
    onOpenEditModal: (ProjectEntity) -> Unit,
    onDismissModal: () -> Unit,
    onSaveProject: (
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
    ) -> Unit,
    onDeleteProject: (String) -> Unit,
    onSelectActiveProject: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingDeleteProject by remember { mutableStateOf<ProjectEntity?>(null) }

    if (pendingDeleteProject != null) {
        val target = pendingDeleteProject!!
        AlertDialog(
            onDismissRequest = { pendingDeleteProject = null },
            title = { Text("Hapus Proyek?") },
            text = { Text("Proyek \"${target.name}\" dan seluruh laporannya akan dihapus.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteProject(target.id)
                        pendingDeleteProject = null
                    },
                ) {
                    Text("Hapus", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteProject = null }) { Text("Batal") }
            },
        )
    }

    if (showEditorModal) {
        ProjectEditorDialog(
            existing = editingProject,
            nextProjectNumber = uiState.projects.size + 1,
            onDismiss = onDismissModal,
            onSave = onSaveProject,
        )
    }

    val activeProject = uiState.activeProject
    val activeReports = if (activeProject != null) {
        uiState.reports.filter { it.projectId == activeProject.id }
    } else {
        emptyList()
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    Text("Daftar Proyek & Analitik", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "${uiState.projects.size} proyek terdaftar",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Button(
                    onClick = onOpenCreateModal,
                    modifier = Modifier.testTag("projects_add_button"),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Proyek Baru")
                }
            }
        }

        if (activeProject != null) {
            item {
                ProgressTrendChartCard(
                    project = activeProject,
                    reports = activeReports,
                )
            }
        }

        if (uiState.projects.isEmpty()) {
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                    ) {
                        Text("Belum Ada Proyek", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Tambahkan proyek konstruksi, renovasi, IT, atau operasional untuk memantau progresnya.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(uiState.projects, key = { it.id }) { project ->
                val projReports = uiState.reports.filter { it.projectId == project.id }
                val latestProgress = projReports.maxByOrNull { it.reportDateMillis }?.progressPercent ?: 0
                val isSelected = project.id == activeProject?.id

                Card(
                    onClick = { onSelectActiveProject(project.id) },
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("project_item_${project.id}"),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                if (project.code.isNotBlank()) {
                                    Text(
                                        text = "${project.code} • ${project.category}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Text(
                                    text = project.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            ProjectStatusBadge(status = project.statusEnum)
                        }

                        Spacer(Modifier.height(8.dp))

                        if (project.location.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = project.location,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        if (project.managerName.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Person,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "PJ: ${project.managerName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column {
                                Text(
                                    text = "${projReports.size} laporan • Progres $latestProgress%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.tertiary,
                                )
                                if (project.budgetTotal > 0) {
                                    Text(
                                        text = "Anggaran: ${ReportExporter.formatRupiah(project.budgetTotal)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Row {
                                IconButton(
                                    onClick = { onOpenEditModal(project) },
                                    modifier = Modifier.testTag("edit_project_${project.id}"),
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit proyek")
                                }
                                IconButton(
                                    onClick = { pendingDeleteProject = project },
                                    modifier = Modifier.testTag("delete_project_${project.id}"),
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus proyek")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProjectEditorDialog(
    existing: ProjectEntity?,
    nextProjectNumber: Int,
    onDismiss: () -> Unit,
    onSave: (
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
    ) -> Unit,
) {
    val presets = listOf("Konstruksi", "Renovasi", "IT & Software", "Operasional")
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var code by remember {
        mutableStateOf(
            existing?.code ?: "PRJ-${nextProjectNumber.toString().padStart(3, '0')}",
        )
    }
    var category by remember { mutableStateOf(existing?.category?.ifBlank { "Konstruksi" } ?: "Konstruksi") }
    var location by remember { mutableStateOf(existing?.location.orEmpty()) }
    var clientOrOwner by remember { mutableStateOf(existing?.clientOrOwner.orEmpty()) }
    var managerName by remember { mutableStateOf(existing?.managerName.orEmpty()) }
    var budgetText by remember {
        mutableStateOf(existing?.budgetTotal?.takeIf { it > 0.0 }?.toLong()?.toString().orEmpty())
    }
    var status by remember { mutableStateOf(existing?.statusEnum ?: ProjectStatus.AKTIF) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Proyek Baru" else "Edit Proyek") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(120) },
                    label = { Text("Nama Proyek *") },
                    placeholder = { Text("Contoh: Renovasi Gedung Kantor") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("project_name_input"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it.take(32) },
                        label = { Text("Kode") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = budgetText,
                        onValueChange = { budgetText = it.filter { ch -> ch.isDigit() }.take(14) },
                        label = { Text("Anggaran (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1.4f),
                    )
                }

                Text("Kategori", style = MaterialTheme.typography.labelMedium)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    presets.forEach { preset ->
                        FilterChip(
                            selected = category == preset,
                            onClick = { category = preset },
                            label = { Text(preset) },
                        )
                    }
                }

                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it.take(160) },
                    label = { Text("Lokasi Proyek") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = clientOrOwner,
                    onValueChange = { clientOrOwner = it.take(120) },
                    label = { Text("Klien / Pemilik") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = managerName,
                    onValueChange = { managerName = it.take(100) },
                    label = { Text("Penanggung Jawab / PM") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text("Status Proyek", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProjectStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.label) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val now = System.currentTimeMillis()
                    onSave(
                        existing?.id,
                        name,
                        code,
                        location,
                        clientOrOwner,
                        managerName,
                        category,
                        existing?.startDateMillis ?: now,
                        existing?.targetEndDateMillis ?: (now + 30L * 24L * 60L * 60L * 1000L),
                        budgetText.toDoubleOrNull() ?: 0.0,
                        status,
                    )
                },
                modifier = Modifier.testTag("project_save_button"),
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        },
    )
}
