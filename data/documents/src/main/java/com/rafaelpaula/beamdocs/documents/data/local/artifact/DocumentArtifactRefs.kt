package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwner
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwnerType
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRegistry
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.artifact.StagedPdfRef
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The typed sibling of [DocumentArtifactPaths] (slice S0-c2).
 *
 * [DocumentArtifactPaths] answers "what file does this column read from"; this class answers "what
 * artifact is this column about". A consumer that only needs to *identify* the artifact — pre-save
 * header recognition, the A4 copy writer — takes the ref and never sees a path, which is what lets
 * the platform-boundary gate stop matching those call sites.
 *
 * Both classes read the same column through the same [LegacyArtifactLocatorResolver.classify], so
 * they cannot disagree about which shape a column holds, and slice 4F deletes both together with
 * the columns.
 *
 * **A column that still holds a legacy path gets its ref minted here, lazily.** The 23 -> 24
 * migration minted a `MIGRATION_PENDING` row per legacy locator, but every row created after that
 * migration still has none, and a ref-taking contract cannot serve those rows without one.
 * [ArtifactRegistry.mintPendingMigration] is idempotent by `(ownerType, ownerId)`, so a row that
 * already has its ref gets that ref back and a second read mints nothing.
 *
 * `MIGRATION_PENDING` is the truthful state for such a row: the bytes really are still under a
 * legacy path, and [ArtifactMaterializer] moves them on its own schedule. This is *not* the shape a
 * newly created document should be born in — that is the ref-first commit of S0-c1, which mints
 * `REGISTERED` after the bytes land under a storage key.
 *
 * **Reading a minted ref.** The ref this returns resolves through [ArtifactReadPathResolver], the
 * same dual-read every other ref reader uses, so a pending ref is readable from the moment it
 * exists. Minting is the only write a read performs here, and it writes registry identity only:
 * no file is copied, moved or deleted, and no owner column is rewritten.
 *
 * **Dispatcher.** [LegacyArtifactLocatorResolver.classify] is pure string work and
 * [ArtifactRegistry] owns the repository IO dispatcher for the mint; this class adds no IO of its
 * own.
 */
@Singleton
class DocumentArtifactRefs @Inject constructor(
    private val locators: LegacyArtifactLocatorResolver,
    private val registry: ArtifactRegistry
) {

    /**
     * The artifact `documents.fileUri` identifies for the document with [documentId], or `null`
     * when the column is empty or holds a value of another kind.
     */
    suspend fun pdfRef(documentId: Long, stored: String?): DocumentPdfRef? {
        if (documentId <= 0L) return null
        val owner = ArtifactOwner(ArtifactOwnerType.DOCUMENT_PDF, documentId)
        return refOf(stored, owner) as? DocumentPdfRef
    }

    /**
     * The artifact `pending_scan_sessions.stagedPdfRef` identifies for [sessionId], or `null` when
     * the column is empty or holds a value of another kind.
     */
    suspend fun stagedPdfRef(sessionId: String, stored: String?): StagedPdfRef? {
        if (sessionId.isBlank()) return null
        val owner = ArtifactOwner(ArtifactOwnerType.PENDING_SCAN_PDF, sessionId)
        return refOf(stored, owner) as? StagedPdfRef
    }

    private suspend fun refOf(stored: String?, owner: ArtifactOwner): ArtifactRef? =
        when (val locator = locators.classify(stored, owner.type.kind)) {
            is ArtifactLocator.Ref -> locator.ref
            is ArtifactLocator.Legacy -> mintOrAdopt(owner)
            ArtifactLocator.Absent -> null
        }

    /**
     * Mints the pending ref for [owner], or adopts the one a concurrent read minted first.
     *
     * The detail screen reads the same row twice — a snapshot and a flow — and PostScan does the
     * same with a session, so two mints for one owner can be in flight at once. The unique
     * `(ownerType, ownerId)` index rejects the loser's insert, and that rejection must not reach
     * the caller: minting identity is maintenance, and maintenance never fails the read it hangs
     * off. The retry re-reads by owner and returns the winner's ref; if even that fails the
     * document is simply unnamed for this read and stays fully readable through its path.
     *
     * Nothing is logged: the throwable can carry the rejected row, and the next read retries.
     */
    private suspend fun mintOrAdopt(owner: ArtifactOwner): ArtifactRef? =
        mintOrNull(owner) ?: mintOrNull(owner)

    private suspend fun mintOrNull(owner: ArtifactOwner): ArtifactRef? =
        try {
            registry.mintPendingMigration(owner)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (rejected: Exception) {
            null
        }
}
