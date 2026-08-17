package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwner
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwnerType
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRecord
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState

/**
 * Mapping a corrupt persisted row is the data adapter's job, not the contract's: every rejection
 * below returns `null` so the caller treats the row as absent, and no rejection echoes the row's
 * values, because `ownerId` can be a session key.
 */
internal fun ArtifactRegistryEntity.toRecordOrNull(): ArtifactRecord? {
    val id = ArtifactId.parseOrNull(artifactId) ?: return null
    val artifactKind = ArtifactKind.fromToken(kind) ?: return null
    val artifactState = ArtifactState.fromNameOrNull(state) ?: return null

    val owner = when {
        ownerType == null && ownerId == null -> null
        else -> {
            val type = ArtifactOwnerType.fromNameOrNull(ownerType) ?: return null
            val key = ownerId?.takeIf { it.isNotBlank() } ?: return null
            ArtifactOwner(type, key)
        }
    }

    // The record's own invariants reject any combination the columns could hold but the state
    // machine never produces — a half-written row is dropped rather than repaired into a guess.
    return runCatching {
        ArtifactRecord(
            ref = artifactKind.refOf(id),
            state = artifactState,
            storageKey = storageKey,
            legacyOwner = owner,
            updatedAtMillis = updatedAt
        )
    }.getOrNull()
}

internal fun ArtifactRecord.toEntity(): ArtifactRegistryEntity = ArtifactRegistryEntity(
    artifactId = ref.id.value,
    kind = ref.kind.token,
    state = state.name,
    storageKey = storageKey,
    ownerType = legacyOwner?.type?.name,
    ownerId = legacyOwner?.id,
    updatedAt = updatedAtMillis
)
