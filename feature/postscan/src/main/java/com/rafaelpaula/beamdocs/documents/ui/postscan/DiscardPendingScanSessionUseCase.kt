package com.rafaelpaula.beamdocs.documents.ui.postscan

import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionFinalizeScheduler
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.DeleteDocumentUseCase
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface PendingScanSessionDiscarder {
    suspend operator fun invoke(sessionId: String): DiscardPendingScanSessionResult
}

class DiscardPendingScanSessionUseCase @Inject constructor(
    private val pendingScanSessionRepository: PendingScanSessionRepository,
    private val documentsRepository: DocumentsRepository,
    private val deleteDocument: DeleteDocumentUseCase,
    private val finalizeScheduler: PendingScanSessionFinalizeScheduler
) : PendingScanSessionDiscarder {
    override suspend operator fun invoke(sessionId: String): DiscardPendingScanSessionResult =
        withContext(Dispatchers.IO) {
            val session = pendingScanSessionRepository.getSession(sessionId)
                ?: return@withContext DiscardPendingScanSessionResult.NotFound

            try {
                pendingScanSessionRepository.updateStatus(
                    sessionId = session.sessionId,
                    status = PendingScanSessionStatus.DISCARDED
                )
                finalizeScheduler.cancel(session.sessionId)
                // A session without a document id may still have left a pending row behind;
                // finding its id first is what lets the same use case cancel before it deletes,
                // instead of cancelling a worker after its document is already gone.
                val documentId = session.documentId
                    ?: documentsRepository.getPendingDocumentIdForSession(session.sessionId)
                documentId?.let { deleteDocument(it) }
                // Deleting the session releases the staged PDF, and the pending thumbnail too
                // whenever no document claimed it.
                pendingScanSessionRepository.deleteSession(session.sessionId)
                DiscardPendingScanSessionResult.Discarded
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                DiscardPendingScanSessionResult.Failed
            }
        }
}

sealed interface DiscardPendingScanSessionResult {
    data object Discarded : DiscardPendingScanSessionResult
    data object NotFound : DiscardPendingScanSessionResult
    data object Failed : DiscardPendingScanSessionResult
}
