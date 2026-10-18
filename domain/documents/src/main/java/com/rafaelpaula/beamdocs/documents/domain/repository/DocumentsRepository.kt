package com.rafaelpaula.beamdocs.documents.domain.repository

import com.rafaelpaula.beamdocs.documents.domain.naming.SuggestedNameBasis
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

interface DocumentsRepository {
    fun getDocuments(): Flow<List<DocumentItem>>
    fun getRecentDocuments(limit: Int): Flow<List<DocumentItem>> =
        getDocuments().map { documents -> documents.take(limit.coerceAtLeast(0)) }
    fun getDocumentCount(): Flow<Int> = getDocuments().map { documents -> documents.size }
    /** Resolved on-disk locations of every committed document, for the envelope storage migration. */
    suspend fun getDocumentStorageLocations(): List<DocumentStorageLocation> = emptyList()
    suspend fun getDocument(id: Long): DocumentItem?
    suspend fun getDocumentSnapshot(
        id: Long,
        resolveReadableThumbnail: Boolean = true
    ): DocumentItem? = getDocument(id)
    fun getDocumentFlow(id: Long): Flow<DocumentItem?>
    fun getDocumentFlow(
        id: Long,
        resolveReadableThumbnail: Boolean
    ): Flow<DocumentItem?> = getDocumentFlow(id)
    suspend fun resolveReadableThumbnail(thumbnailRef: String?): String? = null
    suspend fun getReadyOcrLayoutJson(id: Long): String?
    suspend fun repairThumbnails(): Int
    suspend fun saveDocument(
        fileName: String,
        fileUri: String,
        thumbnailUri: String?,
        pageCount: Int,
        fileSizeBytes: Long? = null,
        requiresSignature: Boolean = false,
        sourceType: String = "scan",
        isPending: Boolean = false
    ): Long
    suspend fun createDocumentWithinLimit(
        request: DocumentCreationRequest,
        limit: DocumentCreationLimit
    ): DocumentCreationResult = DocumentCreationResult.LimitReached
    suspend fun getPendingDocumentIdForSession(pendingSessionId: String): Long? = null
    suspend fun saveRestoredDocumentsAtomically(documents: List<RestoredDocumentWrite>): List<Long>
    suspend fun saveSignedCopy(
        sourceDocumentId: Long,
        fileName: String,
        fileUri: String,
        thumbnailUri: String?,
        pageCount: Int,
        fileSizeBytes: Long? = null
    ): Long
    suspend fun saveSignedCopyWithinLimit(
        sourceDocumentId: Long,
        fileName: String,
        fileUri: String,
        thumbnailUri: String?,
        pageCount: Int,
        fileSizeBytes: Long? = null,
        limit: DocumentCreationLimit
    ): DocumentCreationResult = DocumentCreationResult.LimitReached
    suspend fun renameDocument(id: Long, newName: String) =
        renameDocumentWithNameSource(id, newName, DocumentNameSource.USER)
    suspend fun renameDocumentWithNameSource(id: Long, newName: String, nameSource: DocumentNameSource)
    suspend fun updateDocumentNameSource(id: Long, nameSource: DocumentNameSource)
    suspend fun deleteDocument(id: Long)
    suspend fun deleteDocuments(ids: Collection<Long>)
    suspend fun cleanupPendingDocumentsOlderThan(cutoffMillis: Long): List<Long>
    suspend fun commitPendingDocument(id: Long)
    suspend fun commitPendingDocumentWithinLimit(
        id: Long,
        limit: DocumentCreationLimit
    ): DocumentCreationResult = DocumentCreationResult.NotFound
    suspend fun updateOcrStatus(id: Long, text: String?, status: OcrStatus)
    suspend fun moveDocumentsToFolder(ids: List<Long>, folderId: Long?)
    suspend fun updateRequiresSignature(id: Long, requiresSignature: Boolean)
    suspend fun updateFavorite(id: Long, isFavorite: Boolean)
    suspend fun updateDocumentStorage(id: Long, fileUri: String, thumbnailUri: String?)
    fun getDocumentsByFolder(folderId: Long?): Flow<List<DocumentItem>>
    suspend fun getDocumentCountByFolder(folderId: Long): Int
    suspend fun updateSmartMetadata(id: Long, category: String?, suggestedName: String?)
    suspend fun updateOcrSuccessWithAnalysis(
        id: Long,
        text: String,
        category: String?,
        suggestedName: String?,
        analysisType: String?,
        analysisIssuer: String?,
        analysisDate: String?,
        analysisConfidence: Float?,
        analysisSignalFingerprint: String? = null,
        namingFinalPrivacyBand: PrivacySafetyBand? = null,
        namingSuppressedFieldCount: Int = 0,
        suggestedNameBasis: SuggestedNameBasis? = null
    )
    suspend fun updateOcrSuccessWithArtifact(
        id: Long,
        text: String,
        category: String?,
        suggestedName: String?,
        analysisType: String?,
        analysisIssuer: String?,
        analysisDate: String?,
        analysisConfidence: Float?,
        analysisSignalFingerprint: String? = null,
        namingFinalPrivacyBand: PrivacySafetyBand? = null,
        namingSuppressedFieldCount: Int = 0,
        suggestedNameBasis: SuggestedNameBasis? = null,
        artifact: OcrArtifactWrite,
        derivedCache: OcrDerivedCacheWrite? = null
    )
    suspend fun updateDocumentAnalysis(
        id: Long,
        category: String?,
        suggestedName: String?,
        analysisType: String?,
        analysisIssuer: String?,
        analysisDate: String?,
        analysisConfidence: Float?,
        analysisSignalFingerprint: String? = null,
        namingFinalPrivacyBand: PrivacySafetyBand? = null,
        namingSuppressedFieldCount: Int = 0
    )
}

/**
 * A restored document row. [fileRef] and [thumbnailRef] are encoded artifact refs the caller already
 * committed - never a path: the contract that names a restored artifact must not leak where it sits.
 */
data class RestoredDocumentWrite(
    val archiveRef: String? = null,
    val fileName: String,
    val fileRef: String,
    val thumbnailRef: String?,
    val pageCount: Int,
    val fileSizeBytes: Long? = null,
    val sourceType: String,
    val folderRef: String? = null,
    val folderId: Long? = null,
    val isFavorite: Boolean = false,
    val isPending: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    /** Present for an edited document from a revision-aware archive; [fileRef] is then its source. */
    val revision: RestoredRevisionWrite? = null
)

/**
 * The editable revision a restored row owns, as encoded refs the caller committed with the row:
 * the current result, the elements payload bound to the row's source and the signature snapshot.
 */
data class RestoredRevisionWrite(
    val revision: Long,
    val currentRef: String,
    val elementsRef: String,
    val signatureRef: String?
) {
    override fun toString(): String = "RestoredRevisionWrite(redacted)"
}
