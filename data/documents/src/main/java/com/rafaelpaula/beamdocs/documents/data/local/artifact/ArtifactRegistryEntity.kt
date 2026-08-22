package com.rafaelpaula.beamdocs.documents.data.local.artifact

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One registry row (ADR-2), the persisted form of `ArtifactRecord`.
 *
 * The table stores no path, no file name, no SAF URI and no document title. A row that still awaits
 * materialisation carries the `ownerType + ownerId` back-reference instead, and only
 * [LegacyArtifactLocatorResolver] dereferences it.
 *
 * [kind] persists `ArtifactKind.token` — the same spelling `ArtifactRefCodec` writes — while [state]
 * and [ownerType] persist their enum names. All three are part of the storage format. An unknown
 * value is a corrupt row; the mapper drops it rather than guessing.
 *
 * The unique index on `(ownerType, ownerId)` is what makes the 23 → 24 migration idempotent: SQLite
 * treats NULLs as distinct, so it constrains pending rows only and leaves materialised rows — whose
 * back-reference is dropped — unconstrained.
 */
@Entity(
    tableName = "artifact_registry",
    indices = [
        Index("state"),
        Index(value = ["ownerType", "ownerId"], unique = true)
    ]
)
data class ArtifactRegistryEntity(
    @PrimaryKey val artifactId: String,
    val kind: String,
    val state: String,
    val storageKey: String? = null,
    val ownerType: String? = null,
    val ownerId: String? = null,
    val updatedAt: Long
)
