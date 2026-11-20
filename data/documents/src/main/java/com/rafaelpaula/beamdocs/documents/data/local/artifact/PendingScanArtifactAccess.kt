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
 * **Refs only for reads and promotion** (D3 group 1). A session column that still holds a legacy
 * path, or a ref whose registry row is still `MIGRATION_PENDING`, resolves to nothing: no preview,
 * no ref, no promotion. The D2 drain proved neither is left. Since D3 group 2 removal follows the
 * same rule: a legacy path names nothing, so session cleanup drops the column and leaves the file it
 * names where it is.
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
     * Promotion copies a staged ref and leaves it readable. Until D3 group 1 a legacy staged path
     * was consumed by its promotion, which is what [StagedPreviewSource.Consumable] reported; a
     * legacy path now resolves to [StagedPreviewSource.Unavailable] instead. The distinction stays
     * the owner's to make: classifying the column above this boundary is exactly the leak the
     * artifact seam exists to prevent.
     */
    suspend fun stagedPreviewSource(stored: String?): StagedPreviewSource

    /**
     * The artifact a session column value identifies, or `null` when there is none. A legacy path
     * identifies nothing; nothing is minted.
     */
    suspend fun stagedPdfRef(sessionId: String, stored: String?): StagedPdfRef?

    /** Registers a staged file as an artifact and returns the locator to persist, or `null`. */
    suspend fun register(stagedPath: String): String?

    /**
     * Copies the staged artifact of [sessionId] into a document PDF and returns the ref locator a
     * finalized row points at, or `null` when the staged column holds no readable ref. A legacy
     * path is never promoted: the save fails before it writes anything, and the session and its
     * staged file stay as they are.
     */
    suspend fun promoteToDocumentPdf(sessionId: String, stored: String?): String?

    /**
     * Removes the artifact [stored] refers to: a ref is deleted through its storage key and retired.
     * A legacy path names nothing, so nothing is deleted for it (D3 group 2).
     */
    suspend fun remove(stored: String?, kind: ArtifactKind)

    /**
     * Removes the staged PDF of [sessionId] and retires the ref that named it. The session is
     * named for the callers' contract; the column value alone decides what goes.
     */
    suspend fun removeStagedPdf(sessionId: String, stored: String?)

    /**
     * [removeStagedPdf], answering whether no file it named is left on disk.
     *
     * Removal confirms nothing, so a caller that drops the only row naming a file asks this
     * instead. The files are found and deleted *before* any ref is retired, and the ref is retired
     * only once no file is left, so a survivor keeps a ref a later attempt can find again.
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

    /** The resolved path names the store's directory, which the store creates on demand: disk work. */
    override suspend fun stagedPdfPath(stored: String?): String? =
        withContext(dispatchers.io) { artifactPaths.stagedPdfPath(stored) }

    /**
     * Only a staged ref with a storage key resolves to a path, and promotion copies such a ref
     * without consuming it, so every readable staged PDF is [StagedPreviewSource.Stable].
     *
     * Nothing is minted or adopted on this path - it answers a read, on the IO dispatcher like
     * [stagedPdfPath].
     */
    override suspend fun stagedPreviewSource(stored: String?): StagedPreviewSource =
        stagedPdfPath(stored)
            ?.let { path -> StagedPreviewSource.Stable(path) }
            ?: StagedPreviewSource.Unavailable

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
     * A legacy staged path is not promoted (D3 group 1): it returns `null` before anything is
     * written, so the session and its staged file stay as they are.
     */
    override suspend fun promoteToDocumentPdf(sessionId: String, stored: String?): String? {
        val ref = stagedRefOf(stored) ?: return null
        return when (val result = artifactStore.promoteStaged(ref, ArtifactKind.DOCUMENT_PDF)) {
            is ArtifactWriteResult.Written -> ArtifactRefCodec.encode(result.ref)
            is ArtifactWriteResult.Failed -> null
        }
    }

    /**
     * Removes what [stored] refers to. A ref is deleted through its storage key and retired; a
     * `MIGRATION_PENDING` ref has no storage key, so only its retirement remains. A legacy path
     * names nothing (D3 group 2): its file is left where it is.
     */
    override suspend fun remove(stored: String?, kind: ArtifactKind) {
        when (val locator = locators.classify(stored, kind)) {
            is ArtifactLocator.Ref -> artifactStore.delete(locator.ref)
            is ArtifactLocator.Legacy, ArtifactLocator.Absent -> Unit
        }
    }

    override suspend fun removeStagedPdf(sessionId: String, stored: String?) {
        remove(stored, ArtifactKind.STAGED_PDF)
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
    private suspend fun deleteFilesNamedBy(stored: String?, kind: ArtifactKind): Boolean =
        withContext(dispatchers.io) {
            val files = filesNamedBy(stored, kind)
            files.forEach(documentStore::deleteArtifact)
            files.none(documentStore::exists)
        }

    /**
     * Every file [stored] can name right now: the storage-key file of a ref. A legacy path names
     * none (D3 group 2), so releasing it leaves its file where it is.
     */
    private suspend fun filesNamedBy(stored: String?, kind: ArtifactKind): List<String> =
        when (val locator = locators.classify(stored, kind)) {
            is ArtifactLocator.Ref -> listOfNotNull(
                registry.recordOf(locator.ref)?.storageKey
                    ?.let { key -> documentStore.artifactPath(key, locator.ref.kind) }
            )
            is ArtifactLocator.Legacy, ArtifactLocator.Absent -> emptyList()
        }

    private fun stagedRefOf(stored: String?): StagedPdfRef? =
        (locators.classify(stored, ArtifactKind.STAGED_PDF) as? ArtifactLocator.Ref)?.ref as? StagedPdfRef
}
