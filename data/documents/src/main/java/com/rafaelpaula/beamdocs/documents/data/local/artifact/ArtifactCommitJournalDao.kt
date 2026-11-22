package com.rafaelpaula.beamdocs.documents.data.local.artifact

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

/**
 * Writes, reads and closes journal rows.
 *
 * [insert] and [deleteIntent] are only ever called from inside a transaction that also does the
 * thing the journal is a signal about — reserving the refs, or writing the owning row. Calling
 * either on its own would produce exactly the ambiguity the journal exists to remove.
 */
@Dao
interface ArtifactCommitJournalDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: ArtifactCommitJournalEntity)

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

    /**
     * Journal rows of one commit whose registry row still exists and is still `REGISTERED`. An
     * inner join, so a registry row that is gone counts as missing rather than as allowed.
     */
    @Query(
        "SELECT COUNT(*) FROM artifact_commit_journal AS journal " +
            "INNER JOIN artifact_registry AS registry ON registry.artifactId = journal.artifactId " +
            "WHERE journal.intentId = :intentId AND registry.state = 'REGISTERED'"
    )
    suspend fun registeredCount(intentId: String): Int

    /**
     * Whether any commit, under any intent, still holds this artifact open. The orphan thumbnail
     * sweep leaves such a file to recovery: an open row is a decision recovery has not made yet.
     */
    @Query("SELECT EXISTS(SELECT 1 FROM artifact_commit_journal WHERE artifactId = :artifactId)")
    suspend fun hasOpenRow(artifactId: String): Boolean

    /** Closes every artifact of one commit at once, for the transaction that writes the owning row. */
    @Query("DELETE FROM artifact_commit_journal WHERE intentId = :intentId")
    suspend fun deleteIntent(intentId: String): Int
}
