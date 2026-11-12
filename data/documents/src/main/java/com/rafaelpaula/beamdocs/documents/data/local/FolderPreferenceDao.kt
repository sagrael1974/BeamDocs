package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert

@Dao
interface FolderPreferenceDao {
    @Query("SELECT * FROM folder_preferences WHERE category = :category AND folderId = :folderId LIMIT 1")
    suspend fun getPreference(category: String, folderId: Long): FolderPreferenceEntity?

    @Upsert
    suspend fun upsertPreference(preference: FolderPreferenceEntity)

    @Query(
        """
        SELECT * FROM folder_preferences
        WHERE category = :category
          AND count >= :minCount
          AND lastUsedAt >= :minLastUsedAt
        ORDER BY count DESC, lastUsedAt DESC
        LIMIT 1
        """
    )
    suspend fun getBestPreference(
        category: String,
        minCount: Int,
        minLastUsedAt: Long
    ): FolderPreferenceEntity?

    @Query("DELETE FROM folder_preferences WHERE folderId = :folderId")
    suspend fun deletePreferencesForFolder(folderId: Long)

    /** Backup snapshot (BK2b); called inside the snapshot transaction. */
    @Query("SELECT * FROM folder_preferences ORDER BY id")
    suspend fun getAllSnapshot(): List<FolderPreferenceEntity>
}
