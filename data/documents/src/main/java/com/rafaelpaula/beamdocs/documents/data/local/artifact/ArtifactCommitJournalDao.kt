package com.rafaelpaula.beamdocs.documents.data.local.artifact

import androidx.room.Dao
import androidx.room.Query

/**
 * Reads and closes journal rows. The insert belongs to the reservation adapter that writes them,
 * and lands with it in S0-c1 rather than sitting here unused.
 */
@Dao
interface ArtifactCommitJournalDao {

    /**
     * Rows old enough to be acted on. The grace window is applied by the caller through
     * [dueBefore] — a commit still in flight must never have its artifacts swept underneath it.
     */
    @Query(
        "SELECT * FROM artifact_commit_journal WHERE createdAt <= :dueBefore " +
            "ORDER BY createdAt ASC LIMIT :limit"
    )
    suspend fun due(dueBefore: Long, limit: Int): List<ArtifactCommitJournalEntity>

    @Query("SELECT COUNT(*) FROM artifact_commit_journal WHERE createdAt > :dueBefore")
    suspend fun deferredCount(dueBefore: Long): Int

    @Query("SELECT COUNT(*) FROM artifact_commit_journal")
    suspend fun openCount(): Int

    @Query(
        "DELETE FROM artifact_commit_journal " +
            "WHERE intentId = :intentId AND artifactId = :artifactId"
    )
    suspend fun delete(intentId: String, artifactId: String): Int
}
