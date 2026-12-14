package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.remote.CloudSyncRepository
import com.example.data.remote.SyncResult
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CloudSyncState {
    data object Idle : CloudSyncState
    data object Syncing : CloudSyncState
    data class Synced(val result: SyncResult) : CloudSyncState
    data class Error(val message: String) : CloudSyncState
}

sealed interface RemoteStreamState {
    data object Loading : RemoteStreamState
    data class Active(val remoteProjectCount: Int, val remoteReportCount: Int) : RemoteStreamState
    data class Error(val message: String) : RemoteStreamState
}

class CloudSyncViewModel(
    private val cloudSyncRepository: CloudSyncRepository,
    private val currentUserId: String,
) : ViewModel() {

    private val _syncState = MutableStateFlow<CloudSyncState>(CloudSyncState.Idle)
    val syncState: StateFlow<CloudSyncState> = _syncState.asStateFlow()

    val remoteStreamState: StateFlow<RemoteStreamState> = combine(
        cloudSyncRepository.observeRemoteProjects(currentUserId),
        cloudSyncRepository.observeRemoteReports(currentUserId),
    ) { remoteProjects, remoteReports ->
        cloudSyncRepository.mergeRemoteSnapshot(remoteProjects, remoteReports)
        remoteProjects.count { !it.deleted } to remoteReports.count { !it.deleted }
    }
        .map<Pair<Int, Int>, RemoteStreamState> { (projCount, repCount) ->
            RemoteStreamState.Active(projCount, repCount)
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing cloud backup", rootError)
            emit(RemoteStreamState.Error(rootError.localizedMessage ?: "Gagal memantau sinkronisasi cloud"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = RemoteStreamState.Loading,
        )

    fun syncNow() {
        if (_syncState.value is CloudSyncState.Syncing) return
        _syncState.value = CloudSyncState.Syncing
        viewModelScope.launch {
            val result = cloudSyncRepository.syncNow(currentUserId)
            _syncState.value = result.fold(
                onSuccess = { CloudSyncState.Synced(it) },
                onFailure = { CloudSyncState.Error(it.localizedMessage ?: "Sinkronisasi cloud gagal") },
            )
        }
    }

    private companion object {
        const val TAG = "CloudSyncVM"
    }
}
