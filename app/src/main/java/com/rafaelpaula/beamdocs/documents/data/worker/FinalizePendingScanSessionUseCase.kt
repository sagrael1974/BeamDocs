package com.rafaelpaula.beamdocs.documents.data.worker

import com.rafaelpaula.beamdocs.core.privacy.DocumentRef
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSession
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanDocumentResult
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanDocumentWriter
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionRepository
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class FinalizePendingScanSessionUseCase @Inject constructor(
    private val pendingScanSessionRepository: PendingScanSessionRepository,
    private val documentsRepository: DocumentsRepository,
    private val pendingScanDocumentWriter: PendingScanDocumentWriter,
    private val ocrScheduler: OcrScheduler,
    private val privacyLogger: PrivacyLogger
) {
    suspend operator fun invoke(sessionId: String): FinalizePendingScanSessionResult =
        withContext(Dispatchers.IO) {
            finalizeOnIo(sessionId)
        }

    private suspend fun finalizeOnIo(sessionId: String): FinalizePendingScanSessionResult {
        val session = pendingScanSessionRepository.getSession(sessionId)
            ?: return FinalizePendingScanSessionResult.NotFound

        session.documentId?.let {
            existingFinalizedResult(session, it)?.let { result -> return result }
        }

        if (session.status !in FinalizableStatuses) {
            return FinalizePendingScanSessionResult.NotFinalizable
        }

        documentsRepository.getPendingDocumentIdForSession(session.sessionId)?.let { existingDocumentId ->
            existingFinalizedResult(session, existingDocumentId)?.let { return it }
        }

        pendingScanSessionRepository.updateStatus(
            sessionId = session.sessionId,
            status = PendingScanSessionStatus.FINALIZING
        )

        // Checked before anything is produced rather than in the middle of it: nothing this use
        // case owns exists yet, so a session that stopped being finalizable costs nothing.
        if (!isStillFinalizable(session.sessionId)) {
            return FinalizePendingScanSessionResult.NotFinalizable
        }

        val saved = try {
            when (val outcome = pendingScanDocumentWriter.savePendingDocument(session.sessionId)) {
                is PendingScanDocumentResult.Saved -> outcome
                PendingScanDocumentResult.PdfUnavailable ->
                    return markFailed(session.sessionId, "secure_pdf_failed")
                PendingScanDocumentResult.NotWritten ->
                    return markFailed(session.sessionId, "document_row_not_written")
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            return markFailed(session.sessionId, "finalize_unexpected_failure")
        }

        if (!isStillFinalizable(session.sessionId)) {
            // The row and its artifacts go together; deleting the document is what takes back the
            // PDF and the thumbnail the writer committed.
            documentsRepository.deletePendingDocumentForSession(session.sessionId)
            return FinalizePendingScanSessionResult.NotFinalizable
        }

        pendingScanSessionRepository.attachFinalizedArtifacts(
            sessionId = session.sessionId,
            documentId = saved.documentId,
            thumbnail = saved.thumbnail
        )
        enqueueOcrBestEffort(saved.documentId)
        privacyLogger.debug(
            SafeErrorCode.of("pending_session_finalized"),
            documentMetadata(saved.documentId)
        )
        return FinalizePendingScanSessionResult.Finalized(saved.documentId)
    }

    /**
     * Starts OCR as soon as the document row exists, so the analysis (issuer,
     * type, date, confidence) is ready while the user is still in PostScan
     * instead of landing a second after they save.
     *
     * Best effort on purpose: a scheduler failure must not fail finalization.
     * The save-time enqueue in `DocumentDetailViewModel` still covers a document
     * left at [com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus.NONE].
     */
    private fun enqueueOcrBestEffort(documentId: Long) {
        runCatching { ocrScheduler.enqueue(documentId) }.onFailure {
            privacyLogger.warn(
                SafeErrorCode.of("pending_session_ocr_enqueue_failed"),
                documentMetadata(documentId)
            )
        }
    }

    private suspend fun existingFinalizedResult(
        session: PendingScanSession,
        existingDocumentId: Long
    ): FinalizePendingScanSessionResult? =
        if (documentsRepository.getDocument(existingDocumentId) != null) {
            pendingScanSessionRepository.markFinalized(
                sessionId = session.sessionId,
                documentId = existingDocumentId
            )
            FinalizePendingScanSessionResult.AlreadyFinalized(existingDocumentId)
        } else {
            markFailed(session.sessionId, "document_missing")
        }

    private suspend fun isStillFinalizable(sessionId: String): Boolean {
        val latest = pendingScanSessionRepository.getSession(sessionId) ?: return false
        return latest.status in FinalizableStatuses && latest.documentId == null
    }

    private suspend fun markFailed(
        sessionId: String,
        reason: String
    ): FinalizePendingScanSessionResult {
        pendingScanSessionRepository.updateStatus(
            sessionId = sessionId,
            status = PendingScanSessionStatus.FINALIZE_FAILED,
            errorCode = reason
        )
        privacyLogger.warn(
            SafeErrorCode.of("pending_session_finalize_failed"),
            PrivacyMetadata.of("reason" to PrivacySafeString.safe(reason))
        )
        return FinalizePendingScanSessionResult.Failed
    }

    private fun documentMetadata(documentId: Long): PrivacyMetadata =
        PrivacyMetadata.of("documentRef" to DocumentRef.fromId(documentId).asMetadataValue())

    private companion object {
        val FinalizableStatuses = setOf(
            PendingScanSessionStatus.READY_FOR_REVIEW,
            PendingScanSessionStatus.FINALIZING
        )
    }
}

sealed interface FinalizePendingScanSessionResult {
    data class Finalized(val documentId: Long) : FinalizePendingScanSessionResult
    data class AlreadyFinalized(val documentId: Long) : FinalizePendingScanSessionResult
    data object NotFound : FinalizePendingScanSessionResult
    data object NotFinalizable : FinalizePendingScanSessionResult
    data object Failed : FinalizePendingScanSessionResult
}
