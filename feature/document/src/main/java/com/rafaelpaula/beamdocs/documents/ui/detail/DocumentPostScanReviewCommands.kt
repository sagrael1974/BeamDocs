package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.documents.domain.usecase.EnqueueDocumentOcrUseCase
import com.rafaelpaula.beamdocs.documents.domain.usecase.PostScanReviewInput
import com.rafaelpaula.beamdocs.documents.domain.usecase.PostScanReviewResult
import com.rafaelpaula.beamdocs.documents.domain.usecase.SavePostScanReviewUseCase
import javax.inject.Inject

/**
 * Persists a post-scan decision and performs its best-effort OCR handoff.
 *
 * The repositories own their IO dispatchers. This class only sequences the already-existing
 * post-save work, so ViewModel code cannot accidentally make saving depend on OCR scheduling.
 */
class DocumentPostScanReviewCommands @Inject constructor(
    private val savePostScanReview: SavePostScanReviewUseCase,
    private val enqueueDocumentOcr: EnqueueDocumentOcrUseCase,
    private val errorTracker: ErrorTracker
) {
    suspend fun save(input: PostScanReviewInput): PostScanReviewResult {
        val result = savePostScanReview(input)
        if (result is PostScanReviewResult.Saved && input.isPending) {
            enqueueDocumentOcr.afterPostScanReview(input.documentId) { error ->
                errorTracker.logNonFatal(error, "post_scan_review_ocr_enqueue_failed")
            }
        }
        return result
    }
}
