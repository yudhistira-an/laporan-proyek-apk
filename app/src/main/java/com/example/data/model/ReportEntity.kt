package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "reports",
    indices = [Index(value = ["projectId"]), Index(value = ["reportDateMillis"])],
)
data class ReportEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val projectId: String,
    val periodType: String = ReportPeriodType.HARIAN.name,
    val reportDateMillis: Long,
    val periodLabel: String,
    val title: String,
    val summaryWork: String,
    val progressPercent: Int,
    val targetNextPeriod: String,
    val weatherOrCondition: String = FieldCondition.CERAH.name,
    val workerCount: Int = 0,
    val workHours: Double = 0.0,
    val materialNotes: String = "",
    val budgetSpentPeriod: Double = 0.0,
    val blockers: String = "",
    val safetyNotes: String = "",
    val photoUrisCsv: String = "",
    val reporterName: String = "",
    val status: String = ReportStatus.FINAL.name,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val synced: Boolean = false,
    val deleted: Boolean = false,
) {
    val periodTypeEnum: ReportPeriodType get() = ReportPeriodType.fromString(periodType)
    val conditionEnum: FieldCondition get() = FieldCondition.fromString(weatherOrCondition)
    val statusEnum: ReportStatus get() = ReportStatus.fromString(status)
    val photoUris: List<String>
        get() = photoUrisCsv.split("|").map { it.trim() }.filter { it.isNotEmpty() }
}
