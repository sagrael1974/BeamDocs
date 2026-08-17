package com.rafaelpaula.beamdocs.documents.domain.repository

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
    suspend fun attachFinalizedArtifacts(
        sessionId: String,
        documentId: Long,
        thumbnailRef: String?,
        updatedAt: Long = System.currentTimeMillis()
    )
    /**
     * Turns the staged PDF of [sessionId] into the document artifact the finalized row points at,
     * and returns the locator to persist in `documents.fileUri`. The staged artifact stays readable
     * until the session is deleted, so an interrupted finalization never loses the scan.
     *
     * Returns `null` when the session is gone or the staged PDF is not readable.
     */
    suspend fun promoteStagedPdf(sessionId: String): String?

    /**
     * Removes a [promoteStagedPdf] result whose document row was never committed. The staged
     * artifact is untouched, so the session stays finalizable.
     */
    suspend fun discardPromotedPdf(locator: String?)

    /** Deletes the session row together with the staged artifacts it still owns. */
    suspend fun deleteSession(sessionId: String)
    suspend fun cleanupExpiredSessions(nowMillis: Long = System.currentTimeMillis()): PendingScanSessionCleanupResult
}

data class PendingScanSessionCleanupResult(
    val deletedSessionCount: Int
)
