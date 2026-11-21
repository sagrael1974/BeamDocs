package com.rafaelpaula.beamdocs.documents.data.worker

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.privacy.DocumentRef
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSession
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanDocumentResult
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanDocumentWriter
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.EnqueueDocumentOcrUseCase
import com.rafaelpaula.beamdocs.documents.domain.usecase.FinalizedPendingScanDocumentVerifier
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext

class FinalizePendingScanSessionUseCase @Inject constructor(
    private val pendingScanSessionRepository: PendingScanSessionRepository,
    private val pendingScanDocumentWriter: PendingScanDocumentWriter,
    private val enqueueDocumentOcr: EnqueueDocumentOcrUseCase,
    private val finalizedDocumentVerifier: FinalizedPendingScanDocumentVerifier,
    private val privacyLogger: PrivacyLogger,
    private val dispatchers: CoroutineDispatchers,
    private val clock: Clock
) {
    suspend operator fun invoke(sessionId: String): FinalizePendingScanSessionResult =
        withContext(dispatchers.io) {
            finalizeOnIo(sessionId)
        }

    private suspend fun finalizeOnIo(sessionId: String): FinalizePendingScanSessionResult {
        val session = pendingScanSessionRepository.getSession(sessionId)
            ?: return FinalizePendingScanSessionResult.NotFound

        session.documentId?.let { documentId ->
            return if (finalizedDocumentVerifier.exists(documentId)) {
                FinalizePendingScanSessionResult.AlreadyFinalized(documentId)
            } else {
                FinalizePendingScanSessionResult.DocumentGone
            }
        }

        if (session.status !in FinalizableStatuses) {
            return FinalizePendingScanSessionResult.NotFinalizable
        }

        pendingScanSessionRepository.updateStatus(
            sessionId = session.sessionId,
            status = PendingScanSessionStatus.FINALIZING,
            updatedAt = clock.millis()
        )

        // Checked before anything is produced rather than in the middle of it: nothing this use
        // case owns exists yet, so a session that stopped being finalizable costs nothing.
        if (!isStillFinalizable(session.sessionId)) {
            return FinalizePendingScanSessionResult.NotFinalizable
        }

        val outcome = try {
            when (val outcome = pendingScanDocumentWriter.savePendingDocument(session.sessionId)) {
                is PendingScanDocumentResult.Created,
                is PendingScanDocumentResult.Existing -> outcome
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

        return when (outcome) {
            is PendingScanDocumentResult.Created -> {
                enqueueOcrBestEffort(outcome.documentId)
                privacyLogger.debug(
                    SafeErrorCode.of("pending_session_finalized"),
                    documentMetadata(outcome.documentId)
                )
                FinalizePendingScanSessionResult.Finalized(outcome.documentId)
            }
            is PendingScanDocumentResult.Existing ->
                FinalizePendingScanSessionResult.AlreadyFinalized(outcome.documentId)
            PendingScanDocumentResult.PdfUnavailable,
            PendingScanDocumentResult.NotWritten -> error("Handled above")
        }
    }

    /**
     * Starts OCR as soon as the document row exists, so the analysis (issuer,
     * type, date, confidence) is ready while the user is still in PostScan
     * instead of landing a second after they save.
     *
     * Best effort on purpose: a scheduler failure must not fail finalization.
     * No status is written here, so nothing but a worker moves the new row off
     * [com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus.NONE], and the
     * post-scan save still enqueues OCR whose request here was lost.
     */
    private fun enqueueOcrBestEffort(documentId: Long) {
        runCatching { enqueueDocumentOcr.withoutStatus(documentId) }.onFailure {
            privacyLogger.warn(
                SafeErrorCode.of("pending_session_ocr_enqueue_failed"),
                documentMetadata(documentId)
            )
        }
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
            errorCode = reason,
            updatedAt = clock.millis()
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

    /**
     * The session names a document whose row is gone. Terminal: nothing is left to finalize, and
     * the session cannot be finalized again because it already names a document.
     */
    data object DocumentGone : FinalizePendingScanSessionResult
    data object NotFound : FinalizePendingScanSessionResult
    data object NotFinalizable : FinalizePendingScanSessionResult
    data object Failed : FinalizePendingScanSessionResult
}
