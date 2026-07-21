package com.rafaelpaula.beamdocs.documents.ui.postscan

import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionFinalizeScheduler
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionRepository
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
    private val documentStore: SecureDocumentStore,
    private val ocrScheduler: OcrScheduler,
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
                session.documentId?.let { documentId ->
                    ocrScheduler.cancel(documentId)
                    documentsRepository.deleteDocument(documentId)
                }
                if (session.documentId == null) {
                    documentsRepository.deletePendingDocumentForSession(session.sessionId)?.let(ocrScheduler::cancel)
                    session.thumbnailRef?.let(documentStore::deleteArtifact)
                }
                documentStore.deleteArtifact(session.stagedPdfRef)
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
