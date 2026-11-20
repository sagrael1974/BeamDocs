package com.rafaelpaula.beamdocs.documents.domain.usecase

import com.rafaelpaula.beamdocs.core.common.suspendRunCatching
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentOcrState
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import javax.inject.Inject

/**
 * The one place that asks for a document's OCR after the document was written (C3).
 *
 * Three modes, one per behaviour that exists today; they differ on purpose and are not unified:
 * - [withoutStatus]: a row that was just created or restored. Only the scheduler is asked.
 * - [withStatus]: the A4 copy. The row is marked `PENDING` first and `FAILED` when that fails.
 * - [afterPostScanReview]: a saved post-scan review. Like [withStatus], but only when a fresh
 *   snapshot shows OCR still worth starting ([PostScanOcrEnqueuePolicy]).
 *
 * Writing a status is more than a label: `updateOcrStatus` with any status but `DONE` clears the
 * extracted text and every analysis field. [withoutStatus] therefore never writes one, on success
 * or failure. Finalize relies on that too: nothing here moves its new row off `NONE`, so if the
 * request is lost before a worker runs, the post-scan save still enqueues OCR.
 *
 * Returning normally means the scheduler call returned. It does not mean WorkManager stored the
 * work: the adapter does not wait for the `Operation` it gets back.
 *
 * Re-enqueuing OCR that a cancelled draft deletion may have stopped is not one of these modes. It
 * answers a different question and stays in `DeleteDocumentUseCase`.
 */
class EnqueueDocumentOcrUseCase @Inject constructor(
    private val documentOcrState: DocumentOcrState,
    private val documentQueries: DocumentQueries,
    private val ocrScheduler: OcrScheduler
) {
    /**
     * Asks the scheduler and nothing else. Nothing is caught: each caller keeps the catch it had,
     * because they differ on a cancellation that is not their own.
     */
    fun withoutStatus(documentId: Long) {
        ocrScheduler.enqueue(documentId)
    }

    /**
     * Marks the row `PENDING` and asks the scheduler. A failure of either is reported through
     * [onEnqueueFailed] before the row is marked `FAILED`, so the report survives a cancellation
     * that lands during that write. A failed `FAILED` write is dropped. The caller's own
     * cancellation is handed on at every step.
     */
    suspend fun withStatus(documentId: Long, onEnqueueFailed: (Throwable) -> Unit) {
        suspendRunCatching {
            documentOcrState.updateOcrStatus(documentId, null, OcrStatus.PENDING)
            ocrScheduler.enqueue(documentId)
        }.onFailure { error ->
            onEnqueueFailed(error)
            suspendRunCatching {
                documentOcrState.updateOcrStatus(documentId, null, OcrStatus.FAILED)
            }
        }
    }

    /**
     * [withStatus] unless OCR may have finished or started while the user reviewed. A snapshot
     * that cannot be read counts as "start it", so a read failure falls through to a retry rather
     * than leaving the document without OCR.
     */
    suspend fun afterPostScanReview(documentId: Long, onEnqueueFailed: (Throwable) -> Unit) {
        val snapshot = suspendRunCatching {
            documentQueries.getDocumentSnapshot(documentId, resolveReadableThumbnail = false)
        }.getOrNull()
        val shouldEnqueue = snapshot == null || PostScanOcrEnqueuePolicy.shouldEnqueuePostScanOcr(
            ocrStatus = snapshot.ocrStatus,
            hasExtractedText = !snapshot.extractedText.isNullOrBlank()
        )
        if (shouldEnqueue) withStatus(documentId, onEnqueueFailed)
    }
}
