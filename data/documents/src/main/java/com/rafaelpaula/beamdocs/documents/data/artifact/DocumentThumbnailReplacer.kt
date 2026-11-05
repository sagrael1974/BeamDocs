package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * Puts a freshly rendered thumbnail on a row under a new ref.
 *
 * The write is a compare-and-set of the thumbnail column alone, so a Save, rename or folder move
 * that landed during the render stays, and a thumbnail that changed meanwhile wins. The bytes go
 * through [DocumentArtifactCommitter], like every other thumbnail a document gets.
 *
 * **Nothing is retired.** The repair only replaces a column that holds no thumbnail ref: an empty
 * one, or a legacy path, which names nothing since D3 group 2. Such a path's file is left where it
 * is; the D2 drain proved no such column is left.
 *
 * **The rendered file is this class's until the commit has taken it.** The committer only removes
 * its sources after a commit, so every exit that did not write the row releases it here. Room can
 * commit and still report the caller's cancellation on the way out, so a cancellation after a write
 * that ran leaves the rendered file to the committer.
 */
@Singleton
class DocumentThumbnailReplacer internal constructor(
    private val artifacts: DocumentArtifactCommitter,
    private val rows: DocumentThumbnailRows,
    private val documentStore: SecureDocumentStore,
    private val privacyLogger: PrivacyLogger
) {

    @Inject
    constructor(
        artifacts: DocumentArtifactCommitter,
        rows: DocumentThumbnailRows,
        documentStore: SecureDocumentStore
    ) : this(
        artifacts = artifacts,
        rows = rows,
        documentStore = documentStore,
        privacyLogger = PrivacyLogger()
    )

    /**
     * Writes [rendered] over the thumbnail column [row] was read with. `false` when the row keeps
     * what it holds: it moved on, or the bytes could not be copied. A failure of the database itself
     * travels on, after the same cleanup.
     */
    suspend fun replace(row: DocumentEntity, rendered: String): Boolean {
        var written = false
        val result = try {
            artifacts.commitThumbnail(rendered) { encodedRef ->
                written = rows.replaceWithinTransaction(row, checkNotNull(encodedRef))
                // A non-null value means commit, so a lost compare-and-set has to answer null.
                written.takeIf { it }
            }
        } catch (failure: Throwable) {
            if (!written || failure !is CancellationException) release(rendered)
            throw failure
        }

        return when (result) {
            is DocumentCommitResult.Committed -> true
            is DocumentCommitResult.Failed -> {
                release(rendered)
                false
            }
        }
    }

    private suspend fun release(rendered: String) = withContext(NonCancellable) {
        documentStore.deleteArtifact(rendered)
        if (documentStore.exists(rendered)) {
            privacyLogger.error(SafeErrorCode.of("thumbnail_repair_release_failed"))
        }
    }
}

/** The row half of a thumbnail replacement. [replaceWithinTransaction] runs in the commit's transaction. */
interface DocumentThumbnailRows {
    /** `false` when the column no longer holds what [row] was read with; nothing is written then. */
    suspend fun replaceWithinTransaction(row: DocumentEntity, encodedRef: String): Boolean
}
