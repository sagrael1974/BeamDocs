package com.rafaelpaula.beamdocs.documents.domain.repository

/**
 * The members that delete a document. Only `DeleteDocumentUseCase` calls them, because it cancels
 * the document's OCR work first (`BeamDocs_App_Flow.md`); `ModuleDependencyDirectionTest` keeps it so.
 */
interface DocumentDeletion {
    suspend fun deleteDocument(id: Long)
    suspend fun deleteDocuments(ids: Collection<Long>)
    /**
     * Deletes [id] only if it is still a draft created before [cutoffMillis] inside the deletion
     * transaction. `false` means it was gone or no longer eligible, and was left untouched.
     */
    suspend fun deleteExpiredPendingDraft(id: Long, cutoffMillis: Long): Boolean
}
