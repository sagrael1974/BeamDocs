package com.rafaelpaula.beamdocs.documents.data.local.artifact

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One legacy artifact whose owning document row is gone but whose file may not be.
 *
 * The row is written in the same transaction that deletes the document, so a surviving row means
 * exactly one thing: **the file was never confirmed deleted**. Recovery reads the row, deletes the
 * file, confirms its absence, and only then removes the row.
 *
 * The locator is deliberately absent. A path in a database column is the plaintext leak the
 * privacy architecture forbids, and `artifact_commit_journal.storageKey` is opaque by contract, so
 * a locator could not be smuggled through there either. What lives here is [intentId] — a random
 * value with no meaning of its own — and `LegacyDeletionIntentStore` holds the encrypted locator
 * under that same id. Nothing links the two but the id.
 *
 * [kind] persists `ArtifactKind.token`, the spelling the rest of the artifact layer already uses.
 * [artifactId] is set only when the deleted document also had a `MIGRATION_PENDING` registry
 * record, which recovery has to carry to `DELETED` after the file is gone; a legacy artifact
 * without such a record leaves it null.
 */
@Entity(
    tableName = "legacy_artifact_delete_intents",
    indices = [Index(value = ["createdAt"])]
)
data class LegacyArtifactDeleteIntentEntity(
    @PrimaryKey val intentId: String,
    val kind: String,
    val artifactId: String?,
    val createdAt: Long
)
