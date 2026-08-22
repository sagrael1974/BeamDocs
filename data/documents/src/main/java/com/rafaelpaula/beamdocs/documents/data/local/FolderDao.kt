package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders ORDER BY createdAt ASC, name COLLATE NOCASE ASC")
    fun getAllFolders(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders ORDER BY createdAt ASC, name COLLATE NOCASE ASC")
    suspend fun getAllFoldersSnapshot(): List<FolderEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertFolder(folder: FolderEntity): Long

    @Query("DELETE FROM folders WHERE id = :id")
    suspend fun deleteFolder(id: Long)

    @Update
    suspend fun updateFolder(folder: FolderEntity)

    @Query("UPDATE folders SET isPinned = :pinned WHERE id = :id")
    suspend fun updatePinned(id: Long, pinned: Boolean)
    
    @Query("SELECT * FROM folders WHERE id = :id")
    suspend fun findFolderById(id: Long): FolderEntity?

    @Query("SELECT COUNT(*) FROM folders WHERE LOWER(name) = LOWER(:name)")
    suspend fun countByNameIgnoreCase(name: String): Int

    @Query("SELECT COUNT(*) FROM folders WHERE LOWER(name) = LOWER(:name) AND id != :excludeId")
    suspend fun countByNameIgnoreCaseExcludingId(name: String, excludeId: Long): Int
}
