package com.rafaelpaula.beamdocs.documents.data.local.artifact

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface ArtifactRegistryDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: ArtifactRegistryEntity)

    @Query("SELECT * FROM artifact_registry WHERE artifactId = :artifactId")
    suspend fun getById(artifactId: String): ArtifactRegistryEntity?

    @Query(
        "SELECT * FROM artifact_registry WHERE ownerType = :ownerType AND ownerId = :ownerId"
    )
    suspend fun getByOwner(ownerType: String, ownerId: String): ArtifactRegistryEntity?

    @Query(
        "SELECT * FROM artifact_registry " +
            "WHERE state = :state AND (:kind IS NULL OR kind = :kind) " +
            "ORDER BY updatedAt ASC LIMIT :limit"
    )
    suspend fun inState(state: String, kind: String?, limit: Int): List<ArtifactRegistryEntity>

    /**
     * Every pending row is processable since the staging slice: staged scan artifacts resolve and
     * rewrite through the same back-reference as the document ones, so nothing is held back.
     */
    @Query(
        "SELECT * FROM artifact_registry WHERE state = 'MIGRATION_PENDING' " +
            "ORDER BY updatedAt ASC LIMIT :limit"
    )
    suspend fun processablePending(limit: Int): List<ArtifactRegistryEntity>

    @Query("SELECT COUNT(*) FROM artifact_registry WHERE state = 'MIGRATION_PENDING'")
    suspend fun processablePendingCount(): Int

    @Query(
        "SELECT COUNT(*) FROM artifact_registry WHERE state = 'MIGRATION_PENDING' " +
            "AND ownerType IN ('PENDING_SCAN_PDF', 'PENDING_SCAN_THUMBNAIL')"
    )
    suspend fun stagingPendingCount(): Int

    @Query("SELECT EXISTS(SELECT 1 FROM artifact_registry WHERE state = :state)")
    suspend fun existsInState(state: String): Boolean

    /**
     * Compare-and-set on the previous state, so two concurrent writers cannot both apply a
     * transition the state machine allowed only once.
     */
    @Query(
        "UPDATE artifact_registry SET state = :toState, updatedAt = :updatedAt " +
            "WHERE artifactId = :artifactId AND state = :fromState"
    )
    suspend fun updateState(
        artifactId: String,
        fromState: String,
        toState: String,
        updatedAt: Long
    ): Int

    /**
     * The materialisation step of slice 4E: flips the state and drops the back-reference in one
     * statement, which is the atomicity an interrupted pass depends on.
     */
    @Query(
        "UPDATE artifact_registry " +
            "SET state = :toState, storageKey = :storageKey, ownerType = NULL, ownerId = NULL, updatedAt = :updatedAt " +
            "WHERE artifactId = :artifactId AND state = :fromState"
    )
    suspend fun markMaterialized(
        artifactId: String,
        fromState: String,
        toState: String,
        storageKey: String,
        updatedAt: Long
    ): Int

    @Query(
        "DELETE FROM artifact_registry " +
            "WHERE state IN (:retiredStates) AND updatedAt < :olderThanMillis"
    )
    suspend fun pruneRetired(retiredStates: List<String>, olderThanMillis: Long): Int
}
