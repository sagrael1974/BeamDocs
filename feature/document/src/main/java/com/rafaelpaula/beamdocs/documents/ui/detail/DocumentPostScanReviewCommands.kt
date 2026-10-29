package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.core.common.suspendRunCatching
import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.PostScanOcrEnqueuePolicy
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
    private val documentsRepository: DocumentsRepository,
    private val ocrScheduler: OcrScheduler,
    private val errorTracker: ErrorTracker
) {
    suspend fun save(input: PostScanReviewInput): PostScanReviewResult {
        val result = savePostScanReview(input)
        if (result is PostScanReviewResult.Saved && input.isPending) {
            enqueueOcrBestEffort(input.documentId)
        }
        return result
    }

    private suspend fun enqueueOcrBestEffort(documentId: Long) {
        // OCR may have completed while the user reviewed. A fresh snapshot avoids resetting a
        // successful result to PENDING, while a read failure intentionally falls through to retry.
        val snapshot = suspendRunCatching {
            documentsRepository.getDocumentSnapshot(documentId, resolveReadableThumbnail = false)
        }.getOrNull()
        val shouldEnqueue = snapshot == null || PostScanOcrEnqueuePolicy.shouldEnqueuePostScanOcr(
            ocrStatus = snapshot.ocrStatus,
            hasExtractedText = !snapshot.extractedText.isNullOrBlank()
        )
        if (!shouldEnqueue) return

        suspendRunCatching {
            documentsRepository.updateOcrStatus(documentId, null, OcrStatus.PENDING)
            ocrScheduler.enqueue(documentId)
        }.onFailure { error ->
            errorTracker.logNonFatal(error, "post_scan_review_ocr_enqueue_failed")
            suspendRunCatching {
                documentsRepository.updateOcrStatus(documentId, null, OcrStatus.FAILED)
            }
        }
    }
}
