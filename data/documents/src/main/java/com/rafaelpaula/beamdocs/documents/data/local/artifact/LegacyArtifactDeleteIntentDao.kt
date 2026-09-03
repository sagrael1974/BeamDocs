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

    /** Oldest intents first, so a backlog drains in the order it accumulated. */
    @Query(
        "SELECT * FROM legacy_artifact_delete_intents ORDER BY createdAt ASC LIMIT :limit"
    )
    suspend fun pending(limit: Int): List<LegacyArtifactDeleteIntentEntity>

    @Query("SELECT COUNT(*) FROM legacy_artifact_delete_intents")
    suspend fun openCount(): Int

    /** Unbounded on purpose: a payload is an orphan only if *no* open intent names it. */
    @Query("SELECT intentId FROM legacy_artifact_delete_intents")
    suspend fun allOpenIntentIds(): List<String>

    /** Returns the number of rows removed, so a caller can tell a close from a lost race. */
    @Query("DELETE FROM legacy_artifact_delete_intents WHERE intentId = :intentId")
    suspend fun delete(intentId: String): Int
}
