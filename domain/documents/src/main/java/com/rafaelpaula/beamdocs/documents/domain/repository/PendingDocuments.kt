package com.rafaelpaula.beamdocs.documents.domain.repository

/** The post-scan draft row: finding it for a session and committing it within the creation limit. */
interface PendingDocuments {
    suspend fun getPendingDocumentIdForSession(pendingSessionId: String): Long?
    suspend fun commitPendingDocumentWithinLimit(
        id: Long,
        limit: DocumentCreationLimit
    ): DocumentCreationResult
}
