package com.rafaelpaula.beamdocs.documents.ui.postscan

import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionFinalizeScheduler
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingDocuments
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.DeleteDocumentUseCase
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

interface PendingScanSessionDiscarder {
    suspend operator fun invoke(sessionId: String): DiscardPendingScanSessionResult
}

/**
 * Picks no dispatcher: each repository owns the IO of its own calls, and the finalize scheduler's
 * cancel only enqueues WorkManager work (B2).
 */
class DiscardPendingScanSessionUseCase @Inject constructor(
    private val pendingScanSessionRepository: PendingScanSessionRepository,
    private val documentsRepository: PendingDocuments,
    private val deleteDocument: DeleteDocumentUseCase,
    private val finalizeScheduler: PendingScanSessionFinalizeScheduler,
    private val clock: Clock
) : PendingScanSessionDiscarder {
    override suspend operator fun invoke(sessionId: String): DiscardPendingScanSessionResult {
        val session = pendingScanSessionRepository.getSession(sessionId)
            ?: return DiscardPendingScanSessionResult.NotFound

        return try {
            pendingScanSessionRepository.updateStatus(
                sessionId = session.sessionId,
                status = PendingScanSessionStatus.DISCARDED,
                updatedAt = clock.millis()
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
