package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.auth.GoogleSignInButton
import com.example.auth.signOutGoogle
import com.example.export.ReportExporter
import com.example.ui.CloudSyncState
import com.example.ui.MainUiState
import com.example.ui.RemoteStreamState
import com.google.firebase.auth.FirebaseUser

@Composable
fun SyncSettingsScreen(
    uiState: MainUiState,
    currentUser: FirebaseUser?,
    syncState: CloudSyncState?,
    remoteStreamState: RemoteStreamState?,
    onAuthSuccess: () -> Unit,
    onSyncNow: () -> Unit,
    onSignOutComplete: () -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val csvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri != null) {
            try {
                val csv = ReportExporter.buildCsvBackup(uiState.projects, uiState.reports)
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(csv.toByteArray(Charsets.UTF_8))
                }
                onMessage("Rekap CSV berhasil diekspor.")
            } catch (e: Exception) {
                onMessage("Gagal mengekspor CSV: ${e.localizedMessage ?: "Kesalahan"}")
            }
        }
    }

    val jsonExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            try {
                val json = ReportExporter.buildJsonBackup(uiState.projects, uiState.reports)
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
                onMessage("Cadangan JSON berhasil disimpan.")
            } catch (e: Exception) {
                onMessage("Gagal menyimpan JSON: ${e.localizedMessage ?: "Kesalahan"}")
            }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item {
            Text("Sinkronisasi & Ekspor Data", style = MaterialTheme.typography.titleLarge)
        }

        // Network & Local Storage Status Card
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = if (uiState.isOnline) Icons.Default.CloudDone else Icons.Default.CloudOff,
                            contentDescription = null,
                            tint = if (uiState.isOnline) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.secondary
                            },
                        )
                        Column {
                            Text(
                                text = if (uiState.isOnline) "Koneksi Internet Tersedia (Online)" else "Mode Offline Aktif",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = if (uiState.isOnline) {
                                    "Perubahan lokal dapat langsung disinkronkan ke cloud."
                                } else {
                                    "Semua data proyek dan laporan tetap tersimpan aman di perangkat."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Storage,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Penyimpanan Lokal: ${uiState.projects.size} proyek • ${uiState.reports.size} laporan (${uiState.unsyncedCount} menunggu sinkronisasi)",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }

        // Cloud Sync (Google Sign-In + Firestore)
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp),
                ) {
                    Text("Sinkronisasi Cloud (Opsional)", style = MaterialTheme.typography.titleMedium)

                    if (currentUser == null) {
                        Text(
                            text = "Aplikasi tetap berfungsi penuh secara offline. Hubungkan akun Google Anda untuk mencadangkan dan menyinkronkan laporan proyek antar perangkat.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        GoogleSignInButton(
                            onAuthSuccess = {
                                onAuthSuccess()
                                onMessage("Terhubung ke Google. Sinkronisasi cloud aktif.")
                            },
                            onAuthError = { err -> onMessage(err) },
                            label = "Hubungkan Akun Google",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        Text(
                            text = "Terhubung sebagai: ${currentUser.displayName ?: currentUser.email ?: currentUser.uid}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (!currentUser.email.isNullOrBlank()) {
                            Text(
                                text = currentUser.email!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        when (remoteStreamState) {
                            is RemoteStreamState.Active -> {
                                Text(
                                    text = "Cloud Backup: ${remoteStreamState.remoteProjectCount} proyek • ${remoteStreamState.remoteReportCount} laporan",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.tertiary,
                                )
                            }
                            is RemoteStreamState.Error -> {
                                Text(
                                    text = remoteStreamState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                            else -> Unit
                        }

                        when (syncState) {
                            is CloudSyncState.Synced -> {
                                val res = syncState.result
                                Text(
                                    text = "Sinkronisasi selesai (${res.pushedProjects + res.pushedReports} diunggah, ${res.pulledProjects + res.pulledReports} diperbarui).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.tertiary,
                                )
                            }
                            is CloudSyncState.Error -> {
                                Text(
                                    text = syncState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                            else -> Unit
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Button(
                                onClick = onSyncNow,
                                enabled = uiState.isOnline && syncState !is CloudSyncState.Syncing,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sync_now_button"),
                            ) {
                                if (syncState is CloudSyncState.Syncing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("Sinkronkan")
                            }

                            OutlinedButton(
                                onClick = {
                                    signOutGoogle(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        onSignOutComplete = {
                                            onSignOutComplete()
                                            onMessage("Akun Google diputuskan. Data lokal tetap aman.")
                                        },
                                    )
                                },
                                modifier = Modifier.testTag("sign_out_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Keluar")
                            }
                        }
                    }
                }
            }
        }

        // Offline Backup & Export (CSV / JSON)
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp),
                ) {
                    Text("Ekspor & Cadangan Lokal (Offline)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Simpan rekap seluruh laporan proyek ke file Excel/CSV atau cadangan JSON langsung di penyimpanan perangkat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        FilledTonalButton(
                            onClick = { csvExportLauncher.launch("Rekap_Laporan_Proyek.csv") },
                            enabled = uiState.reports.isNotEmpty(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_csv_button"),
                        ) {
                            Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Ekspor CSV")
                        }
                        OutlinedButton(
                            onClick = { jsonExportLauncher.launch("Backup_Laporan_Proyek.json") },
                            enabled = uiState.projects.isNotEmpty() || uiState.reports.isNotEmpty(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_json_button"),
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Backup JSON")
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
