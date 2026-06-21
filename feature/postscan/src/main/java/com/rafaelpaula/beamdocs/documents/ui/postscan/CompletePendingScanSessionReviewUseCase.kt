package com.rafaelpaula.beamdocs.documents.ui.postscan

import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionRepository
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface PendingScanSessionReviewCompleter {
    suspend operator fun invoke(sessionId: String): CompletePendingScanSessionReviewResult
}

class CompletePendingScanSessionReviewUseCase @Inject constructor(
    private val pendingScanSessionRepository: PendingScanSessionRepository,
    private val documentStore: SecureDocumentStore
) : PendingScanSessionReviewCompleter {
    override suspend operator fun invoke(sessionId: String): CompletePendingScanSessionReviewResult =
        withContext(Dispatchers.IO) {
            val session = pendingScanSessionRepository.getSession(sessionId)
                ?: return@withContext CompletePendingScanSessionReviewResult.NotFound

            try {
                documentStore.deleteArtifact(session.stagedPdfRef)
                pendingScanSessionRepository.deleteSession(session.sessionId)
                CompletePendingScanSessionReviewResult.Completed
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                CompletePendingScanSessionReviewResult.Failed
            }
        }
}

sealed interface CompletePendingScanSessionReviewResult {
    data object Completed : CompletePendingScanSessionReviewResult
    data object NotFound : CompletePendingScanSessionReviewResult
    data object Failed : CompletePendingScanSessionReviewResult
}
