package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface PendingScanSessionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PendingScanSessionEntity)

    @Query("SELECT * FROM pending_scan_sessions WHERE sessionId = :sessionId")
    suspend fun getById(sessionId: String): PendingScanSessionEntity?

    @Query("SELECT * FROM pending_scan_sessions WHERE sessionId = :sessionId")
    fun observeById(sessionId: String): Flow<PendingScanSessionEntity?>

    @Query("SELECT * FROM pending_scan_sessions WHERE status IN (:statuses)")
    suspend fun getByStatuses(statuses: List<PendingScanSessionStatus>): List<PendingScanSessionEntity>

    @Query("""
        UPDATE pending_scan_sessions
        SET status = :status,
            errorCode = :errorCode,
            updatedAt = :updatedAt
        WHERE sessionId = :sessionId
    """)
    suspend fun updateStatus(
        sessionId: String,
        status: PendingScanSessionStatus,
        errorCode: String?,
        updatedAt: Long
    )

    @Query("""
        UPDATE pending_scan_sessions
        SET lastOpenedAt = :lastOpenedAt,
            activeLeaseUntil = :activeLeaseUntil,
            updatedAt = :lastOpenedAt
        WHERE sessionId = :sessionId
    """)
    suspend fun markActive(
        sessionId: String,
        lastOpenedAt: Long,
        activeLeaseUntil: Long
    )

    @Query("""
        UPDATE pending_scan_sessions
        SET status = :status,
            documentId = :documentId,
            thumbnailRef = :thumbnailRef,
            errorCode = NULL,
            updatedAt = :updatedAt
        WHERE sessionId = :sessionId
    """)
    suspend fun attachFinalizedArtifacts(
        sessionId: String,
        status: PendingScanSessionStatus,
        documentId: Long,
        thumbnailRef: String?,
        updatedAt: Long
    )

    @Query("""
        UPDATE pending_scan_sessions
        SET status = :status,
            documentId = :documentId,
            errorCode = NULL,
            updatedAt = :updatedAt
        WHERE sessionId = :sessionId
    """)
    suspend fun markFinalized(
        sessionId: String,
        status: PendingScanSessionStatus,
        documentId: Long,
        updatedAt: Long
    )

    @Query("DELETE FROM pending_scan_sessions WHERE sessionId = :sessionId")
    suspend fun deleteById(sessionId: String)
}
