package com.rafaelpaula.beamdocs.documents.ui.postscan

import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionRepository
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

interface PendingScanSessionReviewCompleter {
    suspend operator fun invoke(sessionId: String): CompletePendingScanSessionReviewResult
}

/**
 * Picks no dispatcher: the session repository owns the IO of every call it makes (B2).
 */
class CompletePendingScanSessionReviewUseCase @Inject constructor(
    private val pendingScanSessionRepository: PendingScanSessionRepository
) : PendingScanSessionReviewCompleter {
    override suspend operator fun invoke(sessionId: String): CompletePendingScanSessionReviewResult {
        val session = pendingScanSessionRepository.getSession(sessionId)
            ?: return CompletePendingScanSessionReviewResult.NotFound

        return try {
            // Deleting the session releases the staged artifact; the finalized document keeps
            // its own copy and its thumbnail.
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
