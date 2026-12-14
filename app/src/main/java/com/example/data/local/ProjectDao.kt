package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.ProjectEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects WHERE deleted = 0 ORDER BY updatedAtMillis DESC")
    fun observeActiveProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getProjectById(id: String): ProjectEntity?

    @Query("SELECT * FROM projects WHERE synced = 0")
    suspend fun getUnsyncedProjects(): List<ProjectEntity>

    @Query("SELECT COUNT(*) FROM projects WHERE synced = 0")
    fun observeUnsyncedProjectCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(project: ProjectEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProjects(projects: List<ProjectEntity>)

    @Query("UPDATE projects SET deleted = 1, synced = 0, updatedAtMillis = :updatedAtMillis WHERE id = :id")
    suspend fun softDeleteProject(id: String, updatedAtMillis: Long = System.currentTimeMillis())

    @Query("UPDATE projects SET synced = 1 WHERE id = :id")
    suspend fun markSynced(id: String)
}
