package com.rafaelpaula.beamdocs.documents.data.local.artifact

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

/**
 * Writes, reads and closes legacy deletion intents.
 *
 * [insert] belongs inside the transaction that deletes the owning document; on its own it would
 * claim a file is orphaned when it is not. [delete] is the opposite end and runs only after the
 * file's absence has been confirmed.
 */
@Dao
interface LegacyArtifactDeleteIntentDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: LegacyArtifactDeleteIntentEntity)

    /**
     * Never-attempted intents first, then the least recently attempted, oldest first within each.
     *
     * `createdAt` alone would be a head-of-line block: an intent that can never close -- a corrupt
     * payload, a target outside the allowed roots -- stays open by design and would hold its slot
     * in the batch forever, so nothing written after it would ever be swept. Ordering by the
     * attempt mark first rotates those to the back and keeps a fresh intent ahead of them.
     */
    @Query(
        "SELECT * FROM legacy_artifact_delete_intents " +
            "ORDER BY lastAttemptAt ASC, createdAt ASC LIMIT :limit"
    )
    suspend fun pending(limit: Int): List<LegacyArtifactDeleteIntentEntity>

    /**
     * Marks the intents a pass could not close, so the next pass looks past them first.
     *
     * Only the mark changes; the intent stays open and stays counted. Returns the number of rows
     * updated, so a caller can tell the write from a lost race.
     */
    @Query(
        "UPDATE legacy_artifact_delete_intents SET lastAttemptAt = :at WHERE intentId IN (:intentIds)"
    )
    suspend fun markAttempted(intentIds: List<String>, at: Long): Int

    @Query("SELECT COUNT(*) FROM legacy_artifact_delete_intents")
    suspend fun openCount(): Int

    /** Unbounded on purpose: a payload is an orphan only if *no* open intent names it. */
    @Query("SELECT intentId FROM legacy_artifact_delete_intents")
    suspend fun allOpenIntentIds(): List<String>

    /** Returns the number of rows removed, so a caller can tell a close from a lost race. */
    @Query("DELETE FROM legacy_artifact_delete_intents WHERE intentId = :intentId")
    suspend fun delete(intentId: String): Int
}
