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

    /**
     * DISCARDED is terminal: a discarded session is being released, by the user's discard or by
     * a cleanup claim, and no status may bring it back while its files are deleted.
     */
    @Query("""
        UPDATE pending_scan_sessions
        SET status = :status,
            errorCode = :errorCode,
            updatedAt = :updatedAt
        WHERE sessionId = :sessionId
          AND (status != 'DISCARDED' OR :status = 'DISCARDED')
    """)
    suspend fun updateStatus(
        sessionId: String,
        status: PendingScanSessionStatus,
        errorCode: String?,
        updatedAt: Long
    )

    /** A discarded session cannot be opened again: it gains no lease while it is released. */
    @Query("""
        UPDATE pending_scan_sessions
        SET lastOpenedAt = :lastOpenedAt,
            activeLeaseUntil = :activeLeaseUntil,
            updatedAt = :lastOpenedAt
        WHERE sessionId = :sessionId
          AND status != 'DISCARDED'
    """)
    suspend fun markActive(
        sessionId: String,
        lastOpenedAt: Long,
        activeLeaseUntil: Long
    )

    /**
     * Hands the session over to [documentId]. The thumbnail the registrar adopted is written to the
     * document only, its one owner from here on (SEC2a), so the session's column is cleared rather
     * than left naming the same ref. Whatever the column held before is dropped without a release;
     * no current write path puts a ref there before finalization.
     */
    @Query("""
        UPDATE pending_scan_sessions
        SET status = 'FINALIZED',
            documentId = :documentId,
            thumbnailRef = NULL,
            errorCode = NULL,
            updatedAt = :updatedAt
        WHERE sessionId = :sessionId
          AND documentId IS NULL
          AND status IN ('READY_FOR_REVIEW', 'FINALIZING')
    """)
    suspend fun finalizeIfUnclaimed(
        sessionId: String,
        documentId: Long,
        updatedAt: Long
    ): Int

    /**
     * Claims an expired session for release, or returns 0 when it changed since cleanup read it.
     *
     * The row is compared against the values cleanup decided on: `markActive` moves `updatedAt`
     * and the lease, a status write moves `updatedAt`, so a session opened or touched after the
     * read loses nothing. A won claim leaves the row DISCARDED with no lease, which nothing can
     * reopen or change ([markActive], [updateStatus]) and a later pass releases at once if this
     * one stops before the row is gone.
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

    /** The last step of a cleanup release: only the claimed, still discarded row goes. */
    @Query("DELETE FROM pending_scan_sessions WHERE sessionId = :sessionId AND status = 'DISCARDED'")
    suspend fun deleteDiscarded(sessionId: String): Int
}
