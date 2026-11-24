package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRegistry
import com.rafaelpaula.beamdocs.core.file.DocumentArtifactStore
import com.rafaelpaula.beamdocs.core.artifact.StagedPdfRef
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.domain.model.StagedPreviewSource
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The single owner of staged scan/import artifacts inside the data layer.
 *
 * Staging is the last locator that still held a raw path above the data layer. Everything the
 * pending-session flow does to a staged file after it is adopted — resolve it, remove it — goes
 * through here (adoption itself is `DocumentArtifactCommitter`'s, in the same commit as the session
 * row, SEC2h-a; so is the copy into the saved document at finalize, SEC2h-b), so PostScan, the finalize worker and the retention
 * cleanup all take a resolved value or a ref and never classify a column themselves.
 *
 * **Refs only for reads** (D3 group 1). A session column that still holds a legacy path, or a ref
 * whose registry row is still `MIGRATION_PENDING`, resolves to nothing: no preview, no ref, nothing
 * to finalize. The D2 drain proved neither is left. Since D3 group 2 removal follows the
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
     * The readable staged PDF *and* whether finalization leaves it alone.
     *
     * Finalization copies a staged ref and leaves it readable. Until D3 group 1 a legacy staged path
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
     * Only a staged ref with a storage key resolves to a path, and finalization copies such a ref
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
}
