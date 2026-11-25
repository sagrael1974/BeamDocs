package com.rafaelpaula.beamdocs.documents.domain.usecase

import com.rafaelpaula.beamdocs.core.common.suspendRunCatching
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentOcrState
import javax.inject.Inject
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * The one place that asks for a document's OCR after the document was written (C3).
 *
 * Three modes, one per behaviour that exists today; they differ on purpose and are not unified:
 * - [withoutStatus]: a row that was just created or restored. Only the scheduler is asked.
 * - [withStatus]: the A4 copy. The row is marked `PENDING` first and `FAILED` when that fails.
 * - [afterPostScanReview]: a saved post-scan review. Like [withStatus], but only when the OCR state,
 *   read under the document's OCR write lock, shows OCR still worth starting
 *   ([PostScanOcrEnqueuePolicy]).
 *
 * Writing a status is more than a label: `updateOcrStatus` with any status but `DONE` clears the
 * extracted text and every analysis field. [withoutStatus] therefore never writes one, on success
 * or failure. Finalize relies on that too: nothing here moves its new row off `NONE`, so if the
 * request is lost before a worker runs, the post-scan save still enqueues OCR.
 *
 * Returning normally means the scheduler call returned. It does not mean WorkManager stored the
 * work: the adapter does not wait for the `Operation` it gets back. For the same reason, at `NONE`
 * an earlier scheduler call by finalize means an attempt to request OCR, not certainty that the
 * work is still queued.
 *
 * The caller's own cancellation is handed on at every step except once a `PENDING` write is
 * decided: inside [withStatus] (SEC2m) and after [afterPostScanReview] decided to start OCR (SEC2n),
 * the `PENDING` write, scheduler call and failure fallback finish first. The read and the decision
 * in [afterPostScanReview] stay cancellable, also when the read returns normally.
 *
 * Re-enqueuing OCR that a cancelled draft deletion may have stopped is not one of these modes. It
 * answers a different question and stays in `DeleteDocumentUseCase`.
 */
class EnqueueDocumentOcrUseCase @Inject constructor(
    private val documentOcrState: DocumentOcrState,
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
     * [onEnqueueFailed] before the row is marked `FAILED`. A failed `FAILED` write is dropped.
     *
     * From entry into this function, the caller's cancellation does not interrupt the sequence
     * between a successful `PENDING` write and the [OcrScheduler.enqueue] call (SEC2m): the
     * `PENDING` write, the scheduler call and the failure fallback run inside one
     * `NonCancellable` block. The protection covers waiting for the OCR result-write lock
     * (SEC2l). The caller's cancellation reaches it right after the block, never in place of a
     * report or the `FAILED` write. Durable acceptance of the work by WorkManager is a separate
     * matter, because the adapter does not wait for the returned `Operation`.
     */
    suspend fun withStatus(documentId: Long, onEnqueueFailed: (Throwable) -> Unit) {
        withContext(NonCancellable) {
            // Under NonCancellable this coroutine counts as active, so every failure, a
            // cancellation that is not the caller's included, is reported and marked FAILED.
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
        // On the same dispatcher the block above returns normally even when the caller was
        // cancelled meanwhile; this check hands that cancellation on.
        currentCoroutineContext().ensureActive()
    }

    /**
     * [withStatus] unless OCR may have finished or started while the user reviewed. A state that
     * cannot be read, or a missing row, counts as "start it", so a read failure falls through to a
     * retry rather than leaving the document without OCR.
     *
     * SEC2n: the read, this decision and the `PENDING` write run under the document's OCR write
     * lock ([DocumentOcrState.requestOcrIf]), so a worker's `PROCESSING` or a committed `DONE` with
     * text can no longer slip in between the read and the write. Up to the decision the caller's
     * cancellation stops everything; after a "start" decision the sequence finishes as in
     * [withStatus] and the cancellation reaches the caller afterwards.
     */
    suspend fun afterPostScanReview(documentId: Long, onEnqueueFailed: (Throwable) -> Unit) {
        documentOcrState.requestOcrIf(
            id = documentId,
            shouldRequest = { current ->
                current == null || PostScanOcrEnqueuePolicy.shouldEnqueuePostScanOcr(
                    ocrStatus = current.status,
                    hasExtractedText = current.hasExtractedText
                )
            },
            request = { ocrScheduler.enqueue(documentId) },
            onRequestFailed = onEnqueueFailed
        )
    }
}
