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

    @Query("""
        INSERT INTO document_correction_memory_rules (
            ruleId,
            analysisType,
            normalizedIssuerKey,
            normalizedTitleKey,
            targetKind,
            targetKey,
            positiveCount,
            negativeCount,
            createdAt,
            lastUsedAt
        ) VALUES (
            :ruleId,
            :analysisType,
            :issuerKey,
            :titleKey,
            :targetKind,
            :targetKey,
            1,
            0,
            :now,
            :now
        )
        ON CONFLICT(
            analysisType,
            normalizedIssuerKey,
            normalizedTitleKey,
            targetKind,
            targetKey
        )
        DO UPDATE SET
            positiveCount = positiveCount + 1,
            lastUsedAt = excluded.lastUsedAt
    """)
    suspend fun incrementRule(
        ruleId: String,
        analysisType: String,
        issuerKey: String,
        titleKey: String,
        targetKind: String,
        targetKey: String,
        now: Long
    )

    @Query("""
        SELECT * FROM document_correction_memory_rules
        WHERE analysisType = :analysisType
          AND normalizedIssuerKey = :issuerKey
          AND normalizedTitleKey = :titleKey
          AND targetKind = :targetKind
        ORDER BY positiveCount DESC, lastUsedAt DESC
    """)
    suspend fun getRulesForAnalysis(
        analysisType: String,
        issuerKey: String,
        titleKey: String,
        targetKind: String
    ): List<DocumentCorrectionMemoryRuleEntity>

    @Query("""
        DELETE FROM document_correction_memory_rules
        WHERE analysisType = :analysisType
          AND normalizedIssuerKey = :issuerKey
          AND normalizedTitleKey = :titleKey
          AND targetKind = :targetKind
          AND targetKey != :targetKey
    """)
    suspend fun deleteRulesForAnalysisExceptTarget(
        analysisType: String,
        issuerKey: String,
        titleKey: String,
        targetKind: String,
        targetKey: String
    ): Int

    @Query("""
        SELECT * FROM document_correction_memory_rules
        WHERE analysisType = :analysisType
          AND normalizedIssuerKey = :issuerKey
        ORDER BY positiveCount DESC, lastUsedAt DESC
    """)
    suspend fun getRulesForBucket(
        analysisType: String,
        issuerKey: String
    ): List<DocumentCorrectionMemoryRuleEntity>

    @Query("""
        UPDATE document_correction_memory_rules
        SET negativeCount = negativeCount + 1,
            lastUsedAt = :now
        WHERE ruleId = :ruleId
    """)
    suspend fun incrementRuleNegative(ruleId: String, now: Long)

    @Query("""
        DELETE FROM document_correction_memory_rules
        WHERE positiveCount = 1
          AND negativeCount > 0
          AND lastUsedAt < :lastUsedBefore
    """)
    suspend fun pruneWeakRules(lastUsedBefore: Long): Int

    @Query("DELETE FROM document_correction_memory_rules WHERE ruleId IN (:ruleIds)")
    suspend fun deleteRules(ruleIds: List<String>): Int

    @Query("SELECT COUNT(*) FROM document_correction_memory_rules WHERE normalizedIssuerKey = :issuerKey")
    suspend fun countRulesForIssuer(issuerKey: String): Int

    @Query("SELECT COUNT(*) FROM document_correction_preferences WHERE normalizedIssuerKey = :issuerKey")
    suspend fun countPreferencesForIssuer(issuerKey: String): Int

    @Query("DELETE FROM document_correction_memory_rules WHERE normalizedIssuerKey = :issuerKey")
    suspend fun deleteRulesForIssuer(issuerKey: String): Int

    @Query("DELETE FROM document_correction_preferences WHERE normalizedIssuerKey = :issuerKey")
    suspend fun deletePreferencesForIssuer(issuerKey: String): Int
}
