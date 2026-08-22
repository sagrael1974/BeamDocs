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
    /** Deletes the session row together with the staged artifacts it still owns. */
    suspend fun deleteSession(sessionId: String)
    suspend fun cleanupExpiredSessions(nowMillis: Long = System.currentTimeMillis()): PendingScanSessionCleanupResult
}

data class PendingScanSessionCleanupResult(
    val deletedSessionCount: Int
)
