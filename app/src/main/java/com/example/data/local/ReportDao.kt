package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.ReportEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReportDao {
    @Query("SELECT * FROM reports WHERE deleted = 0 ORDER BY reportDateMillis DESC, updatedAtMillis DESC")
    fun observeActiveReports(): Flow<List<ReportEntity>>

    @Query("SELECT * FROM reports WHERE id = :id LIMIT 1")
    suspend fun getReportById(id: String): ReportEntity?

    @Query(
        "SELECT * FROM reports WHERE deleted = 0 AND projectId = :projectId " +
            "AND periodType = :periodType AND reportDateMillis BETWEEN :startMillis AND :endMillis " +
            "ORDER BY reportDateMillis ASC"
    )
    suspend fun getReportsForRange(
        projectId: String,
        periodType: String,
        startMillis: Long,
        endMillis: Long,
    ): List<ReportEntity>

    @Query("SELECT * FROM reports WHERE synced = 0")
    suspend fun getUnsyncedReports(): List<ReportEntity>

    @Query("SELECT COUNT(*) FROM reports WHERE synced = 0")
    fun observeUnsyncedReportCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReport(report: ReportEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReports(reports: List<ReportEntity>)

    @Query("UPDATE reports SET deleted = 1, synced = 0, updatedAtMillis = :updatedAtMillis WHERE id = :id")
    suspend fun softDeleteReport(id: String, updatedAtMillis: Long = System.currentTimeMillis())

    @Query("UPDATE reports SET deleted = 1, synced = 0, updatedAtMillis = :updatedAtMillis WHERE projectId = :projectId")
    suspend fun softDeleteReportsByProject(projectId: String, updatedAtMillis: Long = System.currentTimeMillis())

    @Query("UPDATE reports SET synced = 1 WHERE id = :id")
    suspend fun markSynced(id: String)
}
