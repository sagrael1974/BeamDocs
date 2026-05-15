package com.rafaelpaula.beamdocs.documents.data.repository

import com.rafaelpaula.beamdocs.documents.data.local.DocumentCorrectionPreferenceDao
import com.rafaelpaula.beamdocs.documents.data.local.FolderDao
import com.rafaelpaula.beamdocs.documents.data.local.toDomain
import com.rafaelpaula.beamdocs.documents.domain.intelligence.CorrectionMemoryKeyNormalizer
import com.rafaelpaula.beamdocs.documents.domain.intelligence.NO_ISSUER_KEY
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.repository.CorrectionMemoryRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CorrectionMemoryRepositoryImpl @Inject constructor(
    private val dao: DocumentCorrectionPreferenceDao,
    private val folderDao: FolderDao
) : CorrectionMemoryRepository {

    companion object {
        private const val MIN_WRITE_CONFIDENCE = 0.4f
        private const val MIN_SUGGESTION_COUNT = 2
    }

    override suspend fun recordFolderCorrection(
        analysisType: String?,
        issuer: String?,
        folderId: Long?,
        confidence: Float?
    ) {
        val type = CorrectionMemoryKeyNormalizer.normalizeType(analysisType)
        val issuerKey = CorrectionMemoryKeyNormalizer.normalizeIssuer(issuer)
        val titleKey = CorrectionMemoryKeyNormalizer.normalizeTitle(null)

        if (type == null || type == "OTHER" || folderId == null || (confidence ?: 0f) < MIN_WRITE_CONFIDENCE || issuerKey == NO_ISSUER_KEY) {
            return
        }

        dao.incrementPreference(
            analysisType = type,
            issuerKey = issuerKey,
            titleKey = titleKey,
            folderId = folderId,
            now = System.currentTimeMillis()
        )
    }

    override suspend fun getPreferredFolderForAnalysis(
        analysisType: String?,
        issuer: String?,
        confidence: Float?
    ): FolderItem? {
        val type = CorrectionMemoryKeyNormalizer.normalizeType(analysisType)
        val issuerKey = CorrectionMemoryKeyNormalizer.normalizeIssuer(issuer)
        val titleKey = CorrectionMemoryKeyNormalizer.normalizeTitle(null)

        if (type == null || type == "OTHER" || (confidence ?: 0f) < MIN_WRITE_CONFIDENCE || issuerKey == NO_ISSUER_KEY) {
            return null
        }

        val best = dao.getBestPreference(
            analysisType = type,
            issuerKey = issuerKey,
            titleKey = titleKey,
            minCount = MIN_SUGGESTION_COUNT
        ) ?: return null

        // Defensive check: does the folder still exist?
        return folderDao.findFolderById(best.folderId)?.toDomain()
    }
}
