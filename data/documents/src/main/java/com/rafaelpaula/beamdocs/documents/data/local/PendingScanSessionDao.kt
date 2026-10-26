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
        SET status = 'FINALIZED',
            documentId = :documentId,
            thumbnailRef = :thumbnailRef,
            errorCode = NULL,
            updatedAt = :updatedAt
        WHERE sessionId = :sessionId
          AND documentId IS NULL
          AND status IN ('READY_FOR_REVIEW', 'FINALIZING')
    """)
    suspend fun finalizeIfUnclaimed(
        sessionId: String,
        documentId: Long,
        thumbnailRef: String?,
        updatedAt: Long
    ): Int

    /**
     * Claims an expired session for release, or returns 0 when it changed since cleanup read it.
     *
     * The row is compared against the values cleanup decided on: `markActive` moves `updatedAt`
     * and the lease, a status write moves `updatedAt`, so a session opened or touched after the
     * read loses nothing. A won claim leaves the row DISCARDED with no lease, which a later pass
     * releases at once if this one stops before the row is gone.
     */
    @Query("""
        UPDATE pending_scan_sessions
        SET status = 'DISCARDED',
            activeLeaseUntil = NULL,
            updatedAt = :claimedAt
        WHERE sessionId = :sessionId
          AND status = :seenStatus
          AND updatedAt = :seenUpdatedAt
          AND activeLeaseUntil IS :seenLeaseUntil
          AND (activeLeaseUntil IS NULL OR activeLeaseUntil <= :claimedAt)
    """)
    suspend fun claimForRelease(
        sessionId: String,
        seenStatus: PendingScanSessionStatus,
        seenUpdatedAt: Long,
        seenLeaseUntil: Long?,
        claimedAt: Long
    ): Int

    @Query("DELETE FROM pending_scan_sessions WHERE sessionId = :sessionId")
    suspend fun deleteById(sessionId: String)
}
