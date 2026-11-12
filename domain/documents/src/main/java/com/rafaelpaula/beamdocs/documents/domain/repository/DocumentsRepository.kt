package com.rafaelpaula.beamdocs.documents.domain.repository

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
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
    suspend fun renameDocument(id: Long, newName: String) =
        renameDocumentWithNameSource(id, newName, DocumentNameSource.USER)
    suspend fun renameDocumentWithNameSource(id: Long, newName: String, nameSource: DocumentNameSource)
    suspend fun updateDocumentNameSource(id: Long, nameSource: DocumentNameSource)
    suspend fun deleteDocument(id: Long)
    suspend fun deleteDocuments(ids: Collection<Long>)
    /** Ids of drafts (`isPending`) created before [cutoffMillis]. A selection only; deletes nothing. */
    suspend fun getExpiredPendingDraftIds(cutoffMillis: Long): List<Long>
    /**
     * Deletes [id] only if it is still a draft created before [cutoffMillis] inside the deletion
     * transaction. `false` means it was gone or no longer eligible, and was left untouched.
     */
    suspend fun deleteExpiredPendingDraft(id: Long, cutoffMillis: Long): Boolean
    /** Removes readable caches whose lifetime has ended. Touches no document. */
    suspend fun cleanupExpiredCaches()
    suspend fun commitPendingDocument(id: Long)
    suspend fun commitPendingDocumentWithinLimit(
        id: Long,
        limit: DocumentCreationLimit
    ): DocumentCreationResult = DocumentCreationResult.NotFound
    suspend fun updateOcrStatus(id: Long, text: String?, status: OcrStatus)
    suspend fun moveDocumentsToFolder(ids: List<Long>, folderId: Long?)
    suspend fun updateRequiresSignature(id: Long, requiresSignature: Boolean)
    suspend fun updateFavorite(id: Long, isFavorite: Boolean)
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
        artifact: OcrArtifactWrite
    )
    /**
     * The manual type change in Detail: the type, its category and the manual marker, which the OCR
     * and Smart writes keep. Nothing else of the document is written.
     */
    suspend fun updateManualDocumentType(id: Long, documentType: DocumentType)
}

/**
 * A restored document row. [fileRef] and [thumbnailRef] are encoded artifact refs the caller already
 * committed - never a path: the contract that names a restored artifact must not leak where it sits.
 *
 * [nameSource], [requiresSignature], [sourceType] and [manualType] are written as given (BK2a): the
 * archive reader decides them, from the archive for format v4 and as the fixed v1-v3 defaults for an
 * older archive. A null [manualType] is a row without a manual type (`typeSource = AUTO`).
 */
data class RestoredDocumentWrite(
    val archiveRef: String? = null,
    val fileName: String,
    val fileRef: String,
    val thumbnailRef: String?,
    val pageCount: Int,
    val fileSizeBytes: Long? = null,
    val nameSource: DocumentNameSource,
    val requiresSignature: Boolean,
    val sourceType: String,
    val manualType: RestoredManualType?,
    val folderRef: String? = null,
    val folderId: Long? = null,
    val isFavorite: Boolean = false,
    val isPending: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    /** Present for an edited document from a revision-aware archive; [fileRef] is then its source. */
    val revision: RestoredRevisionWrite? = null
)

/** A manual document type the archive carried: written with `typeSource = USER`. */
data class RestoredManualType(
    val analysisType: String,
    val category: String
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
