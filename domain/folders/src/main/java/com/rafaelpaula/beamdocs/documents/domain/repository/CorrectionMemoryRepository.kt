package com.rafaelpaula.beamdocs.documents.domain.repository

import com.rafaelpaula.beamdocs.documents.domain.intelligence.CorrectionMemorySignalFingerprint
import com.rafaelpaula.beamdocs.documents.domain.intelligence.CorrectionMemoryTypeBoost
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem

data class CorrectionMemoryFolderSuggestion(
    val folder: FolderItem,
    val sourceRuleId: String? = null
)

data class CorrectionMemoryTitleSignal(
    val ruleId: String,
    val normalizedTitleKey: String,
    val suggestedTitle: String,
    val positiveCount: Int,
    val negativeCount: Int,
    val score: Int,
    val scoreGap: Int
)

interface CorrectionMemoryRepository {
    suspend fun recordCorrection(
        analysisType: String?,
        issuer: String?,
        title: String?,
        targetKind: String,
        targetKey: String?,
        confidence: Float?
    )

    suspend fun recordFolderCorrection(
        analysisType: String?,
        issuer: String?,
        folderId: Long?,
        confidence: Float?
    )

    suspend fun recordTitleCorrection(
        analysisType: String?,
        issuer: String?,
        title: String?,
        confidence: Float?
    )

    suspend fun recordDocumentTypeCorrection(
        analysisType: String?,
        issuer: String?,
        signalFingerprint: CorrectionMemorySignalFingerprint?,
        correctedType: DocumentType?,
        confidence: Float?
    )

    suspend fun getPreferredFolderForAnalysis(
        analysisType: String?,
        issuer: String?,
        confidence: Float?
    ): CorrectionMemoryFolderSuggestion?

    suspend fun getTitleMemorySignal(
        analysisType: String?,
        issuer: String?,
        title: String?,
        confidence: Float?,
        analysisDate: String? = null,
        createdAtMillis: Long? = null
    ): CorrectionMemoryTitleSignal?

    suspend fun getDocumentTypeBoost(
        analysisType: String?,
        issuer: String?,
        signalFingerprint: CorrectionMemorySignalFingerprint?,
        candidateType: DocumentType?,
        confidence: Float?
    ): CorrectionMemoryTypeBoost?

    suspend fun hasCorrectionsForIssuer(
        issuer: String?
    ): Boolean

    suspend fun forgetCorrectionsForIssuer(
        issuer: String?
    )

    suspend fun demoteRule(ruleId: String?, reason: String? = null)

    suspend fun pruneWeakRules(now: Long = System.currentTimeMillis())
}
