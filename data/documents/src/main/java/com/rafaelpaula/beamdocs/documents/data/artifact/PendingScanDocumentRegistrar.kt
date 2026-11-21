package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import com.rafaelpaula.beamdocs.documents.data.local.PendingScanSessionDao
import com.rafaelpaula.beamdocs.documents.data.local.PendingScanSessionEntity
import com.rafaelpaula.beamdocs.documents.data.local.artifact.PendingScanArtifactAccess
import com.rafaelpaula.beamdocs.documents.data.local.toDocumentSourceType
import com.rafaelpaula.beamdocs.documents.data.local.toInitialNameSource
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanDocumentResult
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanDocumentWriter
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * The staged-to-document handoff of a finalized scan session, start to finish.
 *
 * Promotion, render and row live together here because splitting them is what puts a locator in a
 * caller's hands: the promoted PDF of a session that predates the ref shape is a plain file path,
 * and a contract that returned it to `:app` so `:app` could pass it back down would have moved a
 * path across two layer boundaries. The caller names a session and gets a document.
 *
 * The order is the committer's, and each step exists because of what it survives:
 *
 * 1. **Promote** the staged PDF into a document artifact. The staged copy is left alone, so an
 *    interrupted finalization still has the scan.
 * 2. **Render** the preview - best effort, never fatal.
 * 3. **Adopt the render and write the row in one transaction**, through
 *    [DocumentArtifactCommitter], which reserves and journals the thumbnail ref before its bytes
 *    are copied and closes the journal with the row that names it.
 *
 * **What a failure takes back.** Everything this call produced: the render, and the promoted PDF
 * that no row ended up owning. The staged artifact is never touched - it belongs to the session,
 * and it is what makes a failed finalization retryable.
 *
 * **Dispatcher:** every collaborator owns the IO dispatcher for its own work; this class adds none.
 */
@Singleton
class PendingScanDocumentRegistrar @Inject constructor(
    private val dao: DocumentsDao,
    private val sessionDao: PendingScanSessionDao,
    private val artifacts: PendingScanArtifactAccess,
    private val thumbnails: PendingScanThumbnailRenderer,
    private val committer: DocumentArtifactCommitter,
    private val clock: Clock
) : PendingScanDocumentWriter {

    override suspend fun savePendingDocument(pendingSessionId: String): PendingScanDocumentResult {
        dao.getPendingBySessionId(pendingSessionId)?.let { existing ->
            // The row this call would write already exists - a finalization that got that far and
            // is being retried. Promoting and rendering again would produce artifacts no row ever
            // points at, so the existing row answers instead.
            return PendingScanDocumentResult.Existing(existing.id)
        }

        val session = sessionDao.getById(pendingSessionId)
            ?: return PendingScanDocumentResult.PdfUnavailable
        val staged = artifacts.stagedPdfRef(session.sessionId, session.stagedPdfRef)
        val promoted = artifacts.promoteToDocumentPdf(session.sessionId, session.stagedPdfRef)
            ?: return dao.getPendingBySessionId(pendingSessionId)
                ?.let { PendingScanDocumentResult.Existing(it.id) }
                ?: PendingScanDocumentResult.PdfUnavailable

        var rendered: String? = null
        val commit = try {
            rendered = thumbnails.render(staged, promoted)
            committer.commitThumbnail(rendered) { thumbnailRef ->
                val insertedId = dao.insertPendingSessionDocument(entityOf(session, promoted, thumbnailRef))
                if (insertedId == -1L) {
                    return@commitThumbnail null
                }
                if (sessionDao.finalizeIfUnclaimed(
                    sessionId = session.sessionId,
                    documentId = insertedId,
                    thumbnailRef = thumbnailRef,
                    updatedAt = clock.millis()
                ) == 1) {
                    PendingScanDocumentResult.Created(insertedId)
                } else {
                    null
                }
            }
        } catch (failure: Throwable) {
            // Cancellation included: the committer took back what it adopted, the rest is this
            // call's to undo.
            discardProduced(rendered, promoted)
            throw failure
        }
        return when (commit) {
            is DocumentCommitResult.Committed -> commit.value
            is DocumentCommitResult.Failed -> {
                discardProduced(rendered, promoted)
                dao.getPendingBySessionId(pendingSessionId)
                    ?.let { PendingScanDocumentResult.Existing(it.id) }
                    ?: PendingScanDocumentResult.NotWritten
            }
        }
    }

    /** The staged artifact is deliberately absent here: it is the session's, and it stays. */
    private suspend fun discardProduced(rendered: String?, promotedLocator: String) {
        withContext(NonCancellable) {
            try {
                thumbnails.discard(rendered)
            } finally {
                artifacts.remove(promotedLocator, ArtifactKind.DOCUMENT_PDF)
            }
        }
    }

    private fun entityOf(
        session: PendingScanSessionEntity,
        documentPdfLocator: String,
        thumbnailRef: String?
    ): DocumentEntity {
        val sourceType = session.sourceType.toDocumentSourceType()
        return DocumentEntity(
            fileName = session.displayName,
            nameSource = sourceType.toInitialNameSource(),
            fileUri = documentPdfLocator,
            thumbnailUri = thumbnailRef,
            createdAt = clock.millis(),
            pageCount = session.pageCount,
            fileSizeBytes = session.fileSizeBytes,
            requiresSignature = session.requiresSignature,
            sourceType = sourceType,
            isPending = true,
            pendingSessionId = session.sessionId
        )
    }
}
