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

    /** Rows for a bounded set of ids; callers chunk below SQLite's bound-variable limit. */
    @Query("SELECT * FROM artifact_registry WHERE artifactId IN (:artifactIds)")
    suspend fun getByIds(artifactIds: List<String>): List<ArtifactRegistryEntity>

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

    @Query(
        "DELETE FROM artifact_registry " +
            "WHERE state IN (:retiredStates) AND updatedAt < :olderThanMillis"
    )
    suspend fun pruneRetired(retiredStates: List<String>, olderThanMillis: Long): Int
}
