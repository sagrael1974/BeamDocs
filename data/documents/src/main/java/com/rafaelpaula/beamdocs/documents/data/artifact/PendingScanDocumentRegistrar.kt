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
import javax.inject.Inject
import javax.inject.Singleton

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
    private val committer: DocumentArtifactCommitter
) : PendingScanDocumentWriter {

    override suspend fun savePendingDocument(pendingSessionId: String): PendingScanDocumentResult {
        dao.getPendingBySessionId(pendingSessionId)?.let { existing ->
            // The row this call would write already exists - a finalization that got that far and
            // is being retried. Promoting and rendering again would produce artifacts no row ever
            // points at, so the existing row answers instead.
            return PendingScanDocumentResult.Saved(existing.id, thumbnailRefOf(existing.thumbnailUri))
        }

        val session = sessionDao.getById(pendingSessionId)
            ?: return PendingScanDocumentResult.PdfUnavailable
        val staged = artifacts.stagedPdfRef(session.sessionId, session.stagedPdfRef)
        val promoted = artifacts.promoteToDocumentPdf(session.sessionId, session.stagedPdfRef)
            ?: return PendingScanDocumentResult.PdfUnavailable

        val rendered = thumbnails.render(staged, promoted)
        val commit = try {
            committer.commitThumbnail(rendered) { thumbnailRef ->
                dao.savePendingSessionDocument(entityOf(session, promoted, thumbnailRef))
                    .takeIf { it > 0L }
                    ?.let { id -> PendingScanDocumentResult.Saved(id, thumbnailRefOf(thumbnailRef)) }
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
                PendingScanDocumentResult.NotWritten
            }
        }
    }

    /** The staged artifact is deliberately absent here: it is the session's, and it stays. */
    private suspend fun discardProduced(rendered: String?, promotedLocator: String) {
        thumbnails.discard(rendered)
        artifacts.remove(promotedLocator, ArtifactKind.DOCUMENT_PDF)
    }

    private fun thumbnailRefOf(stored: String?): DocumentThumbnailRef? =
        ArtifactRefCodec.decodeOrNull(stored, ArtifactKind.DOCUMENT_THUMBNAIL) as? DocumentThumbnailRef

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
            createdAt = System.currentTimeMillis(),
            pageCount = session.pageCount,
            fileSizeBytes = session.fileSizeBytes,
            requiresSignature = session.requiresSignature,
            sourceType = sourceType,
            isPending = true,
            pendingSessionId = session.sessionId
        )
    }
}
