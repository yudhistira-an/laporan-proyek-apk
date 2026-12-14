package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val code: String,
    val location: String,
    val clientOrOwner: String,
    val managerName: String,
    val category: String,
    val startDateMillis: Long,
    val targetEndDateMillis: Long,
    val budgetTotal: Double,
    val status: String = ProjectStatus.AKTIF.name,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val synced: Boolean = false,
    val deleted: Boolean = false,
) {
    val statusEnum: ProjectStatus get() = ProjectStatus.fromString(status)
}
