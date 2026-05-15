package com.rafaelpaula.beamdocs.documents.domain.repository

import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem

interface CorrectionMemoryRepository {
    suspend fun recordFolderCorrection(
        analysisType: String?,
        issuer: String?,
        folderId: Long?,
        confidence: Float?
    )

    suspend fun getPreferredFolderForAnalysis(
        analysisType: String?,
        issuer: String?,
        confidence: Float?
    ): FolderItem?
}
