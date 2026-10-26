package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.file.ArtifactWriteResult
import com.rafaelpaula.beamdocs.core.file.DocumentArtifactStore
import com.rafaelpaula.beamdocs.core.artifact.StagedPdfRef
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.SecureArtifactCopyResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.domain.model.StagedPreviewSource
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The single owner of staged scan/import artifacts inside the data layer.
 *
 * Staging is the last locator that still held a raw path above the data layer. Everything the
 * pending-session flow does to a staged file — register it, resolve it, promote it into the saved
 * document, remove it — goes through here, so PostScan, the finalize worker and the retention
 * cleanup all take a resolved value or a ref and never classify a column themselves.
 *
 * **Dual read.** A session created before this slice still holds a legacy path in its column, and a
 * `MIGRATION_PENDING` registry row still resolves through its back-reference. Both shapes stay
 * readable for the whole dual-read window; only [register] mints the ref shape.
 *
 * **Dispatcher.** Blocking store calls run on the repository-owned IO dispatcher here. Callers do
 * not pick one.
 */
interface PendingScanArtifactAccess {

    /** The readable staged PDF behind a session column value, or `null` when there is none. */
    suspend fun stagedPdfPath(stored: String?): String?

    /**
     * The readable staged PDF *and* whether promotion leaves it alone.
     *
     * [promoteToDocumentPdf] splits by locator shape, and only one of the two branches consumes
     * the file it promotes. A caller that wants to keep reading the staged PDF while finalization
     * runs needs that distinction, and it is the owner's to make: classifying the column above
     * this boundary is exactly the leak the artifact seam exists to prevent.
     */
    suspend fun stagedPreviewSource(stored: String?): StagedPreviewSource

    /**
     * The artifact a session column value identifies, or `null` when there is none. A session row
     * that predates the ref shape has its pending ref minted here, lazily and idempotently, so a
     * ref-taking contract can serve it before the materialiser has moved the bytes.
     */
    suspend fun stagedPdfRef(sessionId: String, stored: String?): StagedPdfRef?

    /** Registers a staged file as an artifact and returns the locator to persist, or `null`. */
    suspend fun register(stagedPath: String): String?

    /**
     * Turns the staged locator of [sessionId] into the document-PDF locator a finalized row
     * points at.
     *
     * The session is named because promotion can *consume* the staged artifact: the legacy
     * shape is encrypted in place, which deletes the plaintext the session column and its
     * pending registry row both point at. Retiring that row is part of the promotion, and it
     * needs the owner to find it.
     */
    suspend fun promoteToDocumentPdf(sessionId: String, stored: String?): String?

    /** Removes whatever [stored] points at, in either shape. */
    suspend fun remove(stored: String?, kind: ArtifactKind)

    /**
     * Removes the staged PDF of [sessionId] and retires the ref that named it.
     *
     * The staged artifact is the one an owner column can lose *without* the registry hearing
     * about it: a legacy locator is a plain path, so deleting the file leaves the
     * `MIGRATION_PENDING` row that names it pointing at nothing. That row can never
     * materialise and nothing else collects it. Staged removal therefore has its own
     * operation rather than sharing the generic [remove], which serves thumbnails whose rows
     * belong to a document that outlives the session.
     */
    suspend fun removeStagedPdf(sessionId: String, stored: String?)

    /**
     * [removeStagedPdf], answering whether no file it named is left on disk.
     *
     * Removal confirms nothing, so a caller that drops the only row naming a file asks this
     * instead. The files are found and deleted *before* any ref is retired, and the refs are
     * retired only once no file is left: retiring a pending ref drops its legacy back-reference,
     * so a survivor would be read as gone afterwards and no later attempt could find it again.
     */
    suspend fun releaseStagedPdf(sessionId: String, stored: String?): Boolean

    /** [remove] of a pending thumbnail no document took over, answering as [releaseStagedPdf]. */
    suspend fun releaseThumbnail(stored: String?): Boolean

    /** Drops an artifact [register] minted but the caller could not commit a row for. */
    suspend fun discardRegistered(stored: String?) = remove(stored, ArtifactKind.STAGED_PDF)
}

@Singleton
class RegistryPendingScanArtifactAccess @Inject constructor(
    private val registry: ArtifactRegistry,
    private val locators: LegacyArtifactLocatorResolver,
    private val artifactPaths: DocumentArtifactPaths,
    private val artifactRefs: DocumentArtifactRefs,
    private val artifactStore: DocumentArtifactStore,
    private val documentStore: SecureDocumentStore,
    private val dispatchers: CoroutineDispatchers
) : PendingScanArtifactAccess {

    override suspend fun stagedPdfPath(stored: String?): String? = artifactPaths.stagedPdfPath(stored)

    /**
     * Stability is decided by the same predicate promotion branches on, [materializedStagedRef],
     * so the two can never disagree: a ref that still carries a legacy value is rejected there and
     * reported [StagedPreviewSource.Consumable] here, despite looking like a ref.
     *
     * Nothing is minted or adopted on this path - it answers a read.
     */
    override suspend fun stagedPreviewSource(stored: String?): StagedPreviewSource {
        val path = artifactPaths.stagedPdfPath(stored) ?: return StagedPreviewSource.Unavailable
        return if (materializedStagedRef(stored) != null) {
            StagedPreviewSource.Stable(path)
        } else {
            StagedPreviewSource.Consumable(path)
        }
    }

    override suspend fun stagedPdfRef(sessionId: String, stored: String?): StagedPdfRef? =
        artifactRefs.stagedPdfRef(sessionId, stored)

    /**
     * Registers [stagedPath] as a staged artifact and returns the locator to persist.
     *
     * The ref is minted before the bytes land, as [DocumentArtifactStore] requires: an interrupted
     * registration leaves a registered row whose verification resolves to
     * [ArtifactState.MISSING], never an orphan file with no row. The source file is left in place;
     * the caller releases it only after the session row referencing the copy exists.
     */
    override suspend fun register(stagedPath: String): String? = withContext(dispatchers.io) {
        val ref = registry.mint(ArtifactKind.STAGED_PDF)
        val storageKey = registry.recordOf(ref)?.storageKey
        if (storageKey == null) {
            registry.updateState(ref, ArtifactState.DELETED)
            return@withContext null
        }
        when (documentStore.copyArtifactToStorageKey(stagedPath, storageKey, ArtifactKind.STAGED_PDF)) {
            SecureArtifactCopyResult.Created,
            SecureArtifactCopyResult.AlreadyPresent -> ArtifactRefCodec.encode(ref)
            SecureArtifactCopyResult.SourceMissing,
            SecureArtifactCopyResult.Failed -> {
                registry.updateState(ref, ArtifactState.DELETED)
                null
            }
        }
    }

    /**
     * Copies the staged PDF into a document artifact and returns the locator for
     * `documents.fileUri`, or `null` when the staged PDF is not readable.
     *
     * A registered staged artifact is copied rather than moved: the saved document owns its own
     * file before the row exists, and the staged copy stays readable until the session is deleted,
     * so a crash between the two leaves the scan recoverable instead of gone.
     *
     * A session still holding a legacy staged path keeps the pre-slice behaviour: the plaintext
     * file is encrypted in place by [SecureDocumentStore.securePdf] — and is *gone* afterwards,
     * which is why that branch retires the ref that named it.
     */
    override suspend fun promoteToDocumentPdf(sessionId: String, stored: String?): String? {
        val ref = materializedStagedRef(stored)
            ?: return promoteLegacyStagedPdf(sessionId, stored)
        return when (val result = artifactStore.promoteStaged(ref, ArtifactKind.DOCUMENT_PDF)) {
            is ArtifactWriteResult.Written -> ArtifactRefCodec.encode(result.ref)
            is ArtifactWriteResult.Failed -> null
        }
    }

    /**
     * `securePdf` encrypts the staged plaintext *in place* and deletes the original, so the
     * artifact this session staged no longer exists once it returns. Whatever named it — the
     * `MIGRATION_PENDING` row minted for the legacy locator, whether by this call or by the
     * first read of the session — is retired in the same step.
     *
     * Without that, every legacy finalization left a pending row pointing at a deleted file:
     * unmaterialisable, uncollected by session cleanup (which only deletes the file), and
     * counted forever by `stagingPendingCount()` — the signal slice 4F waits on.
     */
    private suspend fun promoteLegacyStagedPdf(sessionId: String, stored: String?): String? {
        val secured = withContext(dispatchers.io) {
            artifactPaths.stagedPdfPath(stored)?.let(documentStore::securePdf)
        } ?: return null
        retireConsumedStagedRef(sessionId, stored)
        return secured
    }

    /**
     * Resolving the ref here adopts the pending row rather than minting a second one:
     * `mintPendingMigration` is idempotent by owner and adopts regardless of state, so a
     * later read of the same session gets this retired ref back instead of a fresh pending
     * one.
     */
    private suspend fun retireConsumedStagedRef(sessionId: String, stored: String?) {
        val ref = artifactRefs.stagedPdfRef(sessionId, stored) ?: return
        registry.updateState(ref, ArtifactState.DELETED)
    }

    /**
     * Removes whatever [stored] points at, in either shape. A ref that has not materialised yet is
     * dereferenced first, so the legacy file is removed instead of being orphaned by a registry row
     * flipped to [ArtifactState.DELETED].
     */
    override suspend fun remove(stored: String?, kind: ArtifactKind) {
        when (val locator = locators.classify(stored, kind)) {
            is ArtifactLocator.Legacy -> withContext(dispatchers.io) {
                documentStore.deleteArtifact(locator.value)
            }
            is ArtifactLocator.Ref -> {
                locators.legacyValueOf(locator.ref)?.let { legacy ->
                    withContext(dispatchers.io) { documentStore.deleteArtifact(legacy) }
                }
                artifactStore.delete(locator.ref)
            }
            ArtifactLocator.Absent -> Unit
        }
    }

    /**
     * Deletion first, retirement second, and both unconditional: the file may be gone already
     * — a finalized session hands its staged plaintext to `securePdf` — while the row that
     * named it is still pending. A ref-shaped column is already retired by [remove], and the
     * second transition is rejected without changing the row.
     */
    override suspend fun removeStagedPdf(sessionId: String, stored: String?) {
        remove(stored, ArtifactKind.STAGED_PDF)
        retireConsumedStagedRef(sessionId, stored)
    }

    override suspend fun releaseStagedPdf(sessionId: String, stored: String?): Boolean {
        if (!deleteFilesNamedBy(stored, ArtifactKind.STAGED_PDF)) return false
        removeStagedPdf(sessionId, stored)
        return true
    }

    override suspend fun releaseThumbnail(stored: String?): Boolean {
        if (!deleteFilesNamedBy(stored, ArtifactKind.DOCUMENT_THUMBNAIL)) return false
        remove(stored, ArtifactKind.DOCUMENT_THUMBNAIL)
        return true
    }

    /** Deletes the files [stored] names, leaving every ref as it is; `true` when none is left. */
    private suspend fun deleteFilesNamedBy(stored: String?, kind: ArtifactKind): Boolean {
        val files = filesNamedBy(stored, kind)
        return withContext(dispatchers.io) {
            files.forEach(documentStore::deleteArtifact)
            files.none(documentStore::exists)
        }
    }

    /**
     * Every file [stored] can name right now: a legacy path, or for a ref both the legacy value
     * it may still carry and its storage-key file. Read without enqueueing materialisation, which
     * a read path would do.
     */
    private suspend fun filesNamedBy(stored: String?, kind: ArtifactKind): List<String> =
        when (val locator = locators.classify(stored, kind)) {
            is ArtifactLocator.Legacy -> listOf(locator.value)
            is ArtifactLocator.Ref -> listOfNotNull(
                locators.legacyValueOf(locator.ref),
                registry.recordOf(locator.ref)?.storageKey
                    ?.let { key -> documentStore.artifactPath(key, locator.ref.kind) }
            )
            ArtifactLocator.Absent -> emptyList()
        }

    private suspend fun materializedStagedRef(stored: String?): StagedPdfRef? {
        val ref = (locators.classify(stored, ArtifactKind.STAGED_PDF) as? ArtifactLocator.Ref)?.ref
        return (ref as? StagedPdfRef)?.takeIf { locators.legacyValueOf(it) == null }
    }
}
