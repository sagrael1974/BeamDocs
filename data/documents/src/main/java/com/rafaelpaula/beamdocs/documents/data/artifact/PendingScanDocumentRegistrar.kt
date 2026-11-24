package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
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

/**
 * The staged-to-document handoff of a finalized scan session, start to finish.
 *
 * Render, copy and row live together here because splitting them is what puts a locator in a
 * caller's hands: the staged PDF is resolved to a path inside this layer, and a contract that
 * returned it to `:app` so `:app` could pass it back down would have moved a path across two layer
 * boundaries. The caller names a session and gets a document.
 *
 * The order, and what each step survives:
 *
 * 1. **Render** the preview from the staged artifact - best effort, never fatal.
 * 2. **Commit the document PDF and the render in one [DocumentArtifactCommitter.commitArtifacts]**
 *    (SEC2h-b): both refs are reserved and journalled under one intent before the first byte is
 *    copied, and the row that names them closes the journal in the same transaction. The staged
 *    PDF is a [CommitArtifactSource.KeptFile]: it is copied, never deleted, so an interrupted
 *    finalization still has the scan. A copy a killed process left behind keeps its journal row,
 *    and the recovery pass takes it back.
 *
 * **What a failure takes back.** The committer retires everything it reserved and copied; this
 * call discards only its plaintext render. The staged artifact is never touched - it belongs to the
 * session, and it is what makes a failed finalization retryable. A cancellation that reaches this
 * call after the row committed (SEC2h-0) leaves the committed copies alone, because the committer
 * decides on the row it captured, never on the exception.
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
        existingRow(pendingSessionId)?.let { existing ->
            // The row this call would write already exists - a finalization that got that far and
            // is being retried. Copying and rendering again would produce artifacts no row ever
            // points at, so the existing row answers instead.
            return existing
        }

        val session = sessionDao.getById(pendingSessionId)
            ?: return PendingScanDocumentResult.PdfUnavailable
        // A legacy staged path resolves to nothing: the save fails before it reserves anything,
        // and the session and its staged file stay as they are.
        val stagedPath = artifacts.stagedPdfPath(session.stagedPdfRef)
            ?: return existingRow(pendingSessionId) ?: PendingScanDocumentResult.PdfUnavailable
        val staged = artifacts.stagedPdfRef(session.sessionId, session.stagedPdfRef)

        var rendered: String? = null
        val commit = try {
            rendered = thumbnails.render(staged)
            committer.commitArtifacts(sourcesOf(stagedPath, rendered)) { refs ->
                writeRow(session, pdfRef = refs[PDF_SOURCE], thumbnailRef = refs.getOrNull(THUMBNAIL_SOURCE))
            }
        } catch (failure: Throwable) {
            // Cancellation included: the committer took back what it reserved; the render is ours.
            thumbnails.discard(rendered)
            throw failure
        }
        return when (commit) {
            is DocumentCommitResult.Committed -> commit.value
            is DocumentCommitResult.Failed -> {
                thumbnails.discard(rendered)
                existingRow(pendingSessionId) ?: failureOf(commit)
            }
        }
    }

    private suspend fun existingRow(pendingSessionId: String): PendingScanDocumentResult.Existing? =
        dao.getPendingBySessionId(pendingSessionId)?.let { PendingScanDocumentResult.Existing(it.id) }

    private fun sourcesOf(stagedPath: String, rendered: String?): List<CommitArtifactSource> = buildList {
        add(CommitArtifactSource.KeptFile(ArtifactKind.DOCUMENT_PDF, stagedPath))
        rendered?.let { add(CommitArtifactSource.File(ArtifactKind.DOCUMENT_THUMBNAIL, it)) }
    }

    private suspend fun writeRow(
        session: PendingScanSessionEntity,
        pdfRef: ArtifactRef,
        thumbnailRef: ArtifactRef?
    ): PendingScanDocumentResult.Created? {
        val entity = entityOf(
            session = session,
            documentPdfLocator = ArtifactRefCodec.encode(pdfRef),
            thumbnailRef = thumbnailRef?.let(ArtifactRefCodec::encode)
        )
        val insertedId = dao.insertPendingSessionDocument(entity)
        if (insertedId == -1L) return null
        val claimed = sessionDao.finalizeIfUnclaimed(
            sessionId = session.sessionId,
            documentId = insertedId,
            updatedAt = clock.millis()
        ) == 1
        return if (claimed) PendingScanDocumentResult.Created(insertedId) else null
    }

    /**
     * Without a row to answer with, a failure says whether the scan itself could be saved: a PDF
     * that could not be reserved or copied is [PendingScanDocumentResult.PdfUnavailable]; a
     * thumbnail copy that failed, or a declined row, is [PendingScanDocumentResult.NotWritten].
     */
    private fun failureOf(failed: DocumentCommitResult.Failed): PendingScanDocumentResult =
        when (failed.reason) {
            DocumentCommitFailure.RESERVATION_FAILED -> PendingScanDocumentResult.PdfUnavailable
            DocumentCommitFailure.COPY_FAILED ->
                if (failed.failedSourceIndex == PDF_SOURCE) {
                    PendingScanDocumentResult.PdfUnavailable
                } else {
                    PendingScanDocumentResult.NotWritten
                }
            DocumentCommitFailure.ROW_NOT_WRITTEN -> PendingScanDocumentResult.NotWritten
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

    private companion object {
        const val PDF_SOURCE = 0
        const val THUMBNAIL_SOURCE = 1
    }
}
