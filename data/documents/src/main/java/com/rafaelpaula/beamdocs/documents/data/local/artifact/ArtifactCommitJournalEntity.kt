package com.rafaelpaula.beamdocs.documents.data.local.artifact

import androidx.room.Entity

/**
 * One artifact of an in-flight ref-first commit (S0-c).
 *
 * A commit reserves its refs and writes these rows in the same transaction, then copies the bytes,
 * then writes the owning row and deletes the journal rows in one further transaction. A surviving
 * row therefore means exactly one thing: **the owning row was never written**, so recovery never has
 * to guess what a crash interrupted.
 *
 * Like `artifact_registry`, the table stores no path, no file name, no SAF URI and no document
 * title — only the artifact identity and its opaque storage key.
 *
 * [kind] persists `ArtifactKind.token`, the same spelling `ArtifactRefCodec` writes. An unknown
 * value is a corrupt row; recovery retires it rather than guessing which directory it belonged to.
 */
@Entity(
    tableName = "artifact_commit_journal",
    primaryKeys = ["intentId", "artifactId"]
)
data class ArtifactCommitJournalEntity(
    val intentId: String,
    val artifactId: String,
    val kind: String,
    val storageKey: String,
    val createdAt: Long
)
