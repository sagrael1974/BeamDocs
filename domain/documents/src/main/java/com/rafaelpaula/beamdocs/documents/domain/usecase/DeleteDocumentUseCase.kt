package com.rafaelpaula.beamdocs.documents.domain.usecase

import com.rafaelpaula.beamdocs.core.common.suspendRunCatching
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentDeletion
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * The single way a document is deleted, from anywhere.
 *
 * `BeamDocs_App_Flow.md` requires that an explicit discard or delete cancels the document's OCR
 * work before its file is removed. Four call sites implemented that rule, three of them by hand and
 * two of them not at all — the ordinary delete in Detail and the orphan delete cancelled nothing,
 * which left an OCR worker running against a document that no longer existed. That is not an
 * inconsistency to tidy up; it is the race the rest of this work exists to close.
 *
 * The rule therefore lives here, once. Cancellation comes first: a worker that starts after the
 * deletion has begun would write artifacts nothing owns.
 *
 * It sits in the domain layer because `:data:documents` may not depend on the OCR scheduler, and
 * the rule may not live below the contract that states it. Both dependencies are contracts of this
 * module's own layer.
 */
class DeleteDocumentUseCase @Inject constructor(
    private val documentDeletion: DocumentDeletion,
    private val documentQueries: DocumentQueries,
    private val ocrScheduler: OcrScheduler
) {
    /** Deletes [documentId] and everything it owns, cancelling its OCR work first. */
    suspend operator fun invoke(documentId: Long) {
        ocrScheduler.cancel(documentId)
        documentDeletion.deleteDocument(documentId)
    }

    /**
     * The same operation for a batch, so a multi-select does not re-implement the order.
     *
     * Cancellation still comes first, for every document, before anything is written. The deletion
     * itself is one call rather than a loop over [invoke]: it commits the whole selection in a
     * single transaction, so a failure part-way leaves nothing deleted instead of a prefix of the
     * selection gone and the rest still listed.
     */
    suspend operator fun invoke(documentIds: Collection<Long>) {
        documentIds.forEach { ocrScheduler.cancel(it) }
        documentDeletion.deleteDocuments(documentIds)
    }

    /**
     * Startup cleanup of one draft selected as older than [cutoffMillis]. Returns `true` when it was
     * deleted.
     *
     * Cancellation still comes first, but here it can hit the wrong document: a Save that lands after
     * the selection enqueues OCR for the now-saved row, the cancel stops it, and the deletion then
     * skips the row because it is no longer a draft. A cancelled worker writes no status, and the
     * post-scan enqueue policy will not start OCR again for `PENDING` or `PROCESSING`, so the saved
     * document would never get OCR. A skipped row can only be saved or gone — `createdAt` never
     * changes — so a surviving row with unfinished OCR is enqueued again. When the cancel hit no
     * work, OCR runs twice and writes the same result.
     *
     * The repair runs for every outcome but a deletion: a skip, a failure, and a cancellation that
     * lands inside the deletion or right after it. Startup cleanup runs in a scope that can be
     * cancelled at any point, and a repair that a cancellation can interrupt leaves the same
     * document without OCR — the next cleanup no longer selects it. So the repair is
     * non-cancellable, and the cancellation or failure reaches the caller after it.
     *
     * `cancel` only asks WorkManager and does not wait, so it is no guarantee that a worker has
     * stopped. For a deleted row that is safe because a late worker finds no row to write to.
     */
    suspend fun deleteExpiredDraft(documentId: Long, cutoffMillis: Long): Boolean {
        ocrScheduler.cancel(documentId)
        val deleted = try {
            documentDeletion.deleteExpiredPendingDraft(documentId, cutoffMillis)
        } catch (failure: Throwable) {
            // The failure, a cancellation included, is rethrown; catching it here only lets the
            // repair run first and keeps a failed repair from hiding it. The repair's own failure
            // is caught inside NonCancellable, so it is kept even when the caller is cancelled.
            withContext(NonCancellable) { suspendRunCatching { restoreUnfinishedOcr(documentId) } }
                .exceptionOrNull()
                ?.let(failure::addSuppressed)
            throw failure
        }
        if (deleted) return true
        restoreUnfinishedOcr(documentId)
        currentCoroutineContext().ensureActive()
        return false
    }

    /** Re-enqueues OCR for a surviving row whose OCR the cancel above may have stopped. */
    private suspend fun restoreUnfinishedOcr(documentId: Long) = withContext(NonCancellable) {
        val survivor = documentQueries.getDocument(documentId) ?: return@withContext
        if (survivor.ocrStatus in UNFINISHED_OCR) ocrScheduler.enqueue(documentId)
    }

    private companion object {
        val UNFINISHED_OCR = setOf(OcrStatus.NONE, OcrStatus.PENDING, OcrStatus.PROCESSING)
    }
}
