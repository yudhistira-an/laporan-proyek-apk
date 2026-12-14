package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.local.ProjectDao
import com.example.data.local.ReportDao
import com.example.data.model.FirestoreProject
import com.example.data.model.FirestoreReport
import com.example.data.model.ProjectEntity
import com.example.data.model.toFirestoreCreateMap
import com.example.data.model.toFirestoreUpdateMap
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

data class SyncResult(
    val pushedProjects: Int,
    val pushedReports: Int,
    val pulledProjects: Int,
    val pulledReports: Int,
    val syncedAtMillis: Long = System.currentTimeMillis(),
)

class CloudSyncRepository(
    private val db: FirebaseFirestore,
    private val projectDao: ProjectDao,
    private val reportDao: ReportDao,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(
        context: Context,
        projectDao: ProjectDao,
        reportDao: ReportDao,
    ) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        projectDao = projectDao,
        reportDao = reportDao,
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google sebelum sinkronisasi cloud.")
    }

    fun observeRemoteProjects(userId: String): Flow<List<FirestoreProject>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "UID mismatch during remote project observation." }
        val path = "users/$uid/projects"
        emitAll(
            db.collection("users").document(uid).collection("projects")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FirestoreProject::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeRemoteReports(userId: String): Flow<List<FirestoreReport>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "UID mismatch during remote report observation." }
        val path = "users/$uid/reports"
        emitAll(
            db.collection("users").document(uid).collection("reports")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FirestoreReport::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun mergeRemoteSnapshot(
        remoteProjects: List<FirestoreProject>,
        remoteReports: List<FirestoreReport>,
    ): Pair<Int, Int> {
        var pulledProjects = 0
        var pulledReports = 0

        for (remote in remoteProjects) {
            if (remote.id.isBlank()) continue
            val local = projectDao.getProjectById(remote.id)
            if (local == null || remote.clientUpdatedAtMillis > local.updatedAtMillis) {
                projectDao.upsertProject(remote.toEntity(synced = true))
                pulledProjects += 1
            }
        }

        for (remote in remoteReports) {
            if (remote.id.isBlank()) continue
            val local = reportDao.getReportById(remote.id)
            if (local == null || remote.clientUpdatedAtMillis > local.updatedAtMillis) {
                reportDao.upsertReport(
                    remote.toEntity(
                        existingLocalPhotoCsv = local?.photoUrisCsv.orEmpty(),
                        synced = true,
                    )
                )
                pulledReports += 1
            }
        }
        return pulledProjects to pulledReports
    }

    suspend fun syncNow(userId: String): Result<SyncResult> {
        var currentPath = "users/$userId"
        var currentOp = OperationType.WRITE
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Pengguna aktif berubah saat sinkronisasi." }

            val projectsCol = db.collection("users").document(uid).collection("projects")
            val reportsCol = db.collection("users").document(uid).collection("reports")

            // 1. Push unsynced projects first (parents before child reports)
            val unsyncedProjects = projectDao.getUnsyncedProjects()
            var pushedProjects = 0
            for (project in unsyncedProjects) {
                if (project.id.isBlank()) continue
                val docRef = projectsCol.document(project.id)
                currentPath = docRef.path
                currentOp = OperationType.GET
                val exists = docRef.get().await().exists()
                if (exists) {
                    currentOp = OperationType.UPDATE
                    docRef.update(project.toFirestoreUpdateMap()).await()
                } else {
                    currentOp = OperationType.CREATE
                    docRef.set(project.toFirestoreCreateMap(uid)).await()
                }
                projectDao.markSynced(project.id)
                pushedProjects += 1
            }

            // 2. Push unsynced reports (ensure parent project exists in Firestore first)
            val unsyncedReports = reportDao.getUnsyncedReports()
            var pushedReports = 0
            for (report in unsyncedReports) {
                if (report.id.isBlank() || report.projectId.isBlank()) continue
                val parentRef = projectsCol.document(report.projectId)
                currentPath = parentRef.path
                currentOp = OperationType.GET
                if (!parentRef.get().await().exists()) {
                    val localParent: ProjectEntity? = projectDao.getProjectById(report.projectId)
                    if (localParent != null) {
                        currentOp = OperationType.CREATE
                        parentRef.set(localParent.toFirestoreCreateMap(uid)).await()
                        projectDao.markSynced(localParent.id)
                    } else {
                        continue
                    }
                }

                val reportRef = reportsCol.document(report.id)
                currentPath = reportRef.path
                currentOp = OperationType.GET
                val exists = reportRef.get().await().exists()
                if (exists) {
                    currentOp = OperationType.UPDATE
                    reportRef.update(report.toFirestoreUpdateMap()).await()
                } else {
                    currentOp = OperationType.CREATE
                    reportRef.set(report.toFirestoreCreateMap(uid)).await()
                }
                reportDao.markSynced(report.id)
                pushedReports += 1
            }

            // 3. Pull remote changes and merge newer timestamps into local Room
            currentPath = projectsCol.path
            currentOp = OperationType.LIST
            val remoteProjects = projectsCol.get().await().toObjects(
                FirestoreProject::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )

            currentPath = reportsCol.path
            currentOp = OperationType.LIST
            val remoteReports = reportsCol.get().await().toObjects(
                FirestoreReport::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )

            val (pulledProjects, pulledReports) = mergeRemoteSnapshot(remoteProjects, remoteReports)

            Result.success(
                SyncResult(
                    pushedProjects = pushedProjects,
                    pushedReports = pushedReports,
                    pulledProjects = pulledProjects,
                    pulledReports = pulledReports,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, currentOp, currentPath)
            Result.failure(e)
        }
    }
}
