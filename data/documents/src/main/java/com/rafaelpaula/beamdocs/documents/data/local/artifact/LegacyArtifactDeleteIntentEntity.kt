package com.rafaelpaula.beamdocs.documents.data.local.artifact

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Schema 33 entity of `legacy_artifact_delete_intents`, kept only so the schema stays unchanged.
 *
 * Nothing reads or writes it since D3 group 2: a legacy path names nothing on deletion, so no
 * intent is opened any more, and the D2 drain proved the table empty. `TransitionalStateCensus`
 * still counts its rows, and the D3 group 5 schema step drops the table after checking it is empty.
 * The row never held a locator, only a random intent id.
 */
@Entity(
    tableName = "legacy_artifact_delete_intents",
    indices = [Index(value = ["lastAttemptAt", "createdAt"])]
)
data class LegacyArtifactDeleteIntentEntity(
    @PrimaryKey val intentId: String,
    val kind: String,
    val artifactId: String?,
    val createdAt: Long,
    val lastAttemptAt: Long = 0L
)
