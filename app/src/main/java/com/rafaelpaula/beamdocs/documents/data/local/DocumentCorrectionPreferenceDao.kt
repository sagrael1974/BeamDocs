package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.Dao
import androidx.room.Query

@Dao
interface DocumentCorrectionPreferenceDao {

    @Query("""
        INSERT INTO document_correction_preferences (
            analysisType,
            normalizedIssuerKey,
            normalizedTitleKey,
            folderId,
            count,
            createdAt,
            lastUsedAt
        ) VALUES (
            :analysisType,
            :issuerKey,
            :titleKey,
            :folderId,
            1,
            :now,
            :now
        )
        ON CONFLICT(
            analysisType,
            normalizedIssuerKey,
            normalizedTitleKey,
            folderId
        )
        DO UPDATE SET
            count = count + 1,
            lastUsedAt = excluded.lastUsedAt
    """)
    suspend fun incrementPreference(
        analysisType: String,
        issuerKey: String,
        titleKey: String,
        folderId: Long,
        now: Long
    )

    @Query("""
        SELECT * FROM document_correction_preferences
        WHERE analysisType = :analysisType
          AND normalizedIssuerKey = :issuerKey
          AND normalizedTitleKey = :titleKey
          AND count >= :minCount
        ORDER BY count DESC, lastUsedAt DESC
        LIMIT 1
    """)
    suspend fun getBestPreference(
        analysisType: String,
        issuerKey: String,
        titleKey: String,
        minCount: Int
    ): DocumentCorrectionPreferenceEntity?

    @Query("DELETE FROM document_correction_preferences WHERE folderId = :folderId")
    suspend fun deletePreferencesForFolder(folderId: Long)
}
