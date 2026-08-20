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
     * The artifact a session column value identifies, or `null` when there is none. A session row
     * that predates the ref shape has its pending ref minted here, lazily and idempotently, so a
     * ref-taking contract can serve it before the materialiser has moved the bytes.
     */
    suspend fun stagedPdfRef(sessionId: String, stored: String?): StagedPdfRef?

    /** Registers a staged file as an artifact and returns the locator to persist, or `null`. */
    suspend fun register(stagedPath: String): String?

    /** Turns a staged locator into the document-PDF locator a finalized row points at. */
    suspend fun promoteToDocumentPdf(stored: String?): String?

    /** Removes whatever [stored] points at, in either shape. */
    suspend fun remove(stored: String?, kind: ArtifactKind)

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
     * file is encrypted in place by [SecureDocumentStore.securePdf].
     */
    override suspend fun promoteToDocumentPdf(stored: String?): String? {
        val ref = materializedStagedRef(stored)
            ?: return withContext(dispatchers.io) {
                artifactPaths.stagedPdfPath(stored)?.let(documentStore::securePdf)
            }
        return when (val result = artifactStore.promoteStaged(ref, ArtifactKind.DOCUMENT_PDF)) {
            is ArtifactWriteResult.Written -> ArtifactRefCodec.encode(result.ref)
            is ArtifactWriteResult.Failed -> null
        }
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

    private suspend fun materializedStagedRef(stored: String?): StagedPdfRef? {
        val ref = (locators.classify(stored, ArtifactKind.STAGED_PDF) as? ArtifactLocator.Ref)?.ref
        return (ref as? StagedPdfRef)?.takeIf { locators.legacyValueOf(it) == null }
    }
}
