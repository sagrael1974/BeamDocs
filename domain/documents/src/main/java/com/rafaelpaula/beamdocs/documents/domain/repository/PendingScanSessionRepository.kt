package com.rafaelpaula.beamdocs.documents.domain.repository

import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSession
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import kotlinx.coroutines.flow.Flow

interface PendingScanSessionRepository {
    suspend fun upsertSession(session: PendingScanSession)
    suspend fun getSession(sessionId: String): PendingScanSession?
    fun observeSession(sessionId: String): Flow<PendingScanSession?>
    suspend fun updateStatus(
        sessionId: String,
        status: PendingScanSessionStatus,
        errorCode: String? = null,
        updatedAt: Long = System.currentTimeMillis()
    )
    suspend fun markSessionActive(
        sessionId: String,
        lastOpenedAt: Long,
        activeLeaseUntil: Long
    )
    /**
     * Records the document a fresh finalization produced, together with the thumbnail that
     * document owns. The ref is typed rather than stored-shaped: what the column holds is the
     * data layer's business, and a caller that could pass a string could pass a path.
     */
    suspend fun attachFinalizedArtifacts(
        sessionId: String,
        documentId: Long,
        thumbnail: DocumentThumbnailRef?,
        updatedAt: Long = System.currentTimeMillis()
    )

    /**
     * Records the document of a finalization that had already happened. The thumbnail column is
     * left exactly as it is: a repeated finalize learns nothing new about it, and overwriting it
     * would strip the saved document of its preview.
     */
    suspend fun markFinalized(
        sessionId: String,
        documentId: Long,
        updatedAt: Long = System.currentTimeMillis()
    )

    /** Deletes the session row together with the staged artifacts it still owns. */
    suspend fun deleteSession(sessionId: String)
    suspend fun cleanupExpiredSessions(nowMillis: Long = System.currentTimeMillis()): PendingScanSessionCleanupResult
}

data class PendingScanSessionCleanupResult(
    val deletedSessionCount: Int
)
