package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwner
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwnerType
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRegistry
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import kotlinx.coroutines.withContext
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
 * - [legacyValueOf] dereferences the `ownerType + ownerId` back-reference of a
 *   `MIGRATION_PENDING` row (ADR-2), which is the only way to locate an artifact the materialiser of
 *   slice 4E has not moved yet.
 *
 * **Dispatcher.** [legacyValueOf] switches to the repository-owned IO dispatcher itself; [classify]
 * is pure string work and does no IO.
 */
@Singleton
class LegacyArtifactLocatorResolver @Inject constructor(
    private val registry: ArtifactRegistry,
    private val locatorDao: LegacyArtifactLocatorDao,
    private val dispatchers: CoroutineDispatchers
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
     * The legacy value [ref] still points at, or `null` when the ref has materialised, when its
     * owner row is gone, or when the column has already been rewritten to a ref by slice 4C.
     */
    suspend fun legacyValueOf(ref: ArtifactRef): String? {
        val owner = registry.recordOf(ref)?.takeIf { it.isPendingMigration }?.legacyOwner ?: return null
        return withContext(dispatchers.io) {
            readLegacyValue(owner)?.takeIf { it.isNotBlank() && !ArtifactRefCodec.looksLikeRef(it) }
        }
    }

    private suspend fun readLegacyValue(owner: ArtifactOwner): String? = when (owner.type) {
        ArtifactOwnerType.DOCUMENT_PDF -> owner.rowId()?.let { locatorDao.documentPdf(it) }
        ArtifactOwnerType.DOCUMENT_THUMBNAIL -> owner.rowId()?.let { locatorDao.documentThumbnail(it) }
        ArtifactOwnerType.PENDING_SCAN_PDF -> locatorDao.pendingScanPdf(owner.id)
        ArtifactOwnerType.PENDING_SCAN_THUMBNAIL -> locatorDao.pendingScanThumbnail(owner.id)
        ArtifactOwnerType.DOCUMENT_OCR_LAYOUT -> owner.rowId()?.let { locatorDao.ocrLayout(it) }
        ArtifactOwnerType.DOCUMENT_OCR_TEXT_SNAPSHOT ->
            owner.rowId()?.let { locatorDao.ocrTextSnapshot(it) }
        ArtifactOwnerType.DOCUMENT_OCR_QUALITY_SUMMARY ->
            owner.rowId()?.let { locatorDao.ocrQualitySummary(it) }
    }

    /** Owner keys are opaque text; only the session-keyed tables use a non-numeric one. */
    private fun ArtifactOwner.rowId(): Long? = id.toLongOrNull()?.takeIf { it > 0L }
}
