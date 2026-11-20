package com.rafaelpaula.beamdocs.documents.domain.repository

/** Writes of new document rows: a plain save, a save within the creation limit, a restore. */
interface DocumentCreation {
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
    ): DocumentCreationResult
    suspend fun saveRestoredDocumentsAtomically(documents: List<RestoredDocumentWrite>): List<Long>
}
