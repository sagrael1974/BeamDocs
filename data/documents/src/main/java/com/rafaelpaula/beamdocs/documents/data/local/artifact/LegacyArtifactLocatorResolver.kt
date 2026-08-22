package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRegistry
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import javax.inject.Inject
import javax.inject.Singleton

/**
 * What a legacy locator column currently holds. Both shapes coexist for the whole dual-read window,
 * so every reader has to be able to take either.
 */
sealed interface ArtifactLocator {

    /** The column already holds an encoded ref. */
    data class Ref(val ref: ArtifactRef) : ArtifactLocator

    /**
     * The column still holds a legacy path or SAF URI. The value stays inside the data layer; it is
     * never handed to a contract above it and never logged.
     */
    data class Legacy(val value: String) : ArtifactLocator

    /** Nothing stored, or a value neither shape accepts. */
    data object Absent : ArtifactLocator
}

/**
 * The dual-read adapter (slice 4B).
 *
 * Two directions, both confined to the data layer:
 * - [classify] tells a ref column value apart from a legacy path on read, which is what lets a build
 *   with refs and a build rolled back to legacy paths read the same database.
 * - [legacyValueOf] reads the private 26 → 27 escrow entry of a `MIGRATION_PENDING` row.
 *
 * **Dispatcher.** [classify] is pure string work and does no IO.
 */
@Singleton
class LegacyArtifactLocatorResolver @Inject constructor(
    private val registry: ArtifactRegistry,
    @Suppress("unused") private val locatorDao: LegacyArtifactLocatorDao,
    @Suppress("unused") private val dispatchers: CoroutineDispatchers,
    private val escrowDao: ArtifactEscrowDao? = null
) {

    /**
     * A well-formed ref of another kind is [ArtifactLocator.Absent], not a legacy path: a value that
     * decodes as a ref is never a file name, so falling back would resolve the wrong artifact.
     */
    fun classify(raw: String?, expectedKind: ArtifactKind): ArtifactLocator {
        val value = raw?.takeIf { it.isNotBlank() } ?: return ArtifactLocator.Absent
        if (!ArtifactRefCodec.looksLikeRef(value)) return ArtifactLocator.Legacy(value)
        val ref = ArtifactRefCodec.decodeOrNull(value, expectedKind) ?: return ArtifactLocator.Absent
        return ArtifactLocator.Ref(ref)
    }

    /**
     * The pending escrow locator of [ref], or `null` after it has materialised or when the upgrade
     * did not create an escrow entry. It deliberately never reads an owner column.
     */
    suspend fun legacyValueOf(ref: ArtifactRef): String? {
        if (registry.recordOf(ref)?.isPendingMigration != true) return null
        return escrowDao?.pendingLocator(ref.id.value)
            ?.takeIf { it.isNotBlank() && !ArtifactRefCodec.looksLikeRef(it) }
    }
}
