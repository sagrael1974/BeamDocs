package com.rafaelpaula.beamdocs.documents.data.worker

import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.DocumentRef
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSession
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionSourceType
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionRepository
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class FinalizePendingScanSessionUseCase @Inject constructor(
    private val pendingScanSessionRepository: PendingScanSessionRepository,
    private val documentsRepository: DocumentsRepository,
    private val documentStore: SecureDocumentStore,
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

        val artifacts = FinalizeArtifacts(documentStore, pendingScanSessionRepository)
        val documentId = try {
            val thumbnailRef = generateThumbnail(session)
            artifacts.thumbnailRef = thumbnailRef

            val securePdfRef = securePdf(session)
                ?: return markFailedAndCleanup(session, artifacts, "secure_pdf_failed")
            artifacts.securePdfRef = securePdfRef

            if (!isStillFinalizable(session.sessionId)) {
                artifacts.cleanupBeforeDocumentRow()
                return FinalizePendingScanSessionResult.NotFinalizable
            }

            val documentId = documentsRepository.savePendingDocumentForSession(
                pendingSessionId = session.sessionId,
                fileName = session.displayName,
                fileUri = securePdfRef,
                thumbnailUri = thumbnailRef,
                pageCount = session.pageCount,
                fileSizeBytes = session.fileSizeBytes,
                requiresSignature = session.requiresSignature,
                sourceType = session.sourceType.toDocumentSourceType()
            )
            artifacts.documentId = documentId

            if (!isStillFinalizable(session.sessionId)) {
                documentsRepository.deletePendingDocumentForSession(session.sessionId)
                return FinalizePendingScanSessionResult.NotFinalizable
            }

            pendingScanSessionRepository.attachFinalizedArtifacts(
                sessionId = session.sessionId,
                documentId = documentId,
                thumbnailRef = thumbnailRef
            )
            enqueueOcrBestEffort(documentId)
            privacyLogger.debug(
                SafeErrorCode.of("pending_session_finalized"),
                documentMetadata(documentId)
            )
            documentId
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            return markFailedAndCleanup(session, artifacts, "finalize_unexpected_failure")
        }
        return FinalizePendingScanSessionResult.Finalized(documentId)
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
            pendingScanSessionRepository.attachFinalizedArtifacts(
                sessionId = session.sessionId,
                documentId = existingDocumentId,
                thumbnailRef = session.thumbnailRef
            )
            FinalizePendingScanSessionResult.AlreadyFinalized(existingDocumentId)
        } else {
            markFailed(session.sessionId, "document_missing")
            FinalizePendingScanSessionResult.Failed
        }

    private suspend fun isStillFinalizable(sessionId: String): Boolean {
        val latest = pendingScanSessionRepository.getSession(sessionId) ?: return false
        return latest.status in FinalizableStatuses && latest.documentId == null
    }

    private fun generateThumbnail(session: PendingScanSession): String? =
        try {
            session.stagedPdfPath?.let(documentStore::generateThumbnail)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            privacyLogger.warn(SafeErrorCode.of("pending_session_thumbnail_failed"))
            null
        }

    /**
     * The data layer owns the staged-to-document handoff: a registered staged artifact is copied
     * under a document ref, a legacy staged path is encrypted in place as before. Either way the
     * returned locator is what `documents.fileUri` stores.
     */
    private suspend fun securePdf(session: PendingScanSession): String? =
        try {
            pendingScanSessionRepository.promoteStagedPdf(session.sessionId)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            null
        }

    private suspend fun markFailedAndCleanup(
        session: PendingScanSession,
        artifacts: FinalizeArtifacts,
        reason: String
    ): FinalizePendingScanSessionResult {
        artifacts.cleanupBeforeDocumentRow()
        markFailed(session.sessionId, reason)
        return FinalizePendingScanSessionResult.Failed
    }

    private suspend fun markFailed(sessionId: String, reason: String) {
        pendingScanSessionRepository.updateStatus(
            sessionId = sessionId,
            status = PendingScanSessionStatus.FINALIZE_FAILED,
            errorCode = reason
        )
        privacyLogger.warn(
            SafeErrorCode.of("pending_session_finalize_failed"),
            PrivacyMetadata.of("reason" to PrivacySafeString.safe(reason))
        )
    }

    private fun documentMetadata(documentId: Long): PrivacyMetadata =
        PrivacyMetadata.of("documentRef" to DocumentRef.fromId(documentId).asMetadataValue())

    private fun PendingScanSessionSourceType.toDocumentSourceType(): String =
        when (this) {
            PendingScanSessionSourceType.SCAN -> SOURCE_TYPE_SCAN
            PendingScanSessionSourceType.IMPORT -> SOURCE_TYPE_IMPORT
        }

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

/**
 * The artifacts a failed finalization has to take back. The thumbnail is a freshly generated file
 * this use case owns; the promoted PDF is a data-layer locator, so its removal goes back through
 * the repository that minted it.
 */
private class FinalizeArtifacts(
    private val documentStore: SecureDocumentStore,
    private val pendingScanSessionRepository: PendingScanSessionRepository
) {
    var thumbnailRef: String? = null
    var securePdfRef: String? = null
    var documentId: Long? = null

    suspend fun cleanupBeforeDocumentRow() {
        if (documentId != null) return
        thumbnailRef?.let(documentStore::deleteArtifact)
        pendingScanSessionRepository.discardPromotedPdf(securePdfRef)
    }
}
