package com.rafaelpaula.beamdocs.documents.domain.usecase

import com.rafaelpaula.beamdocs.core.common.suspendRunCatching
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * The one sequence that follows a decision to request a document's OCR (SEC2o): mark the row
 * `PENDING`, call [request], and when either fails, report it through [onRequestFailed] and mark
 * the row `FAILED`.
 *
 * Two callers, which differ only in how a status reaches the row: `EnqueueDocumentOcrUseCase.withStatus`
 * (SEC2m) goes through `updateOcrStatus`, which takes the document's OCR write lock;
 * `DocumentOcrStateImpl.requestOcrIf` (SEC2n) already holds that lock and writes straight to the
 * DAO, because the lock is not reentrant. Each caller hands on its own cancellation after this
 * returns: `requestOcrIf` has to release the lock first.
 *
 * Everything here runs `NonCancellable`, so the caller's cancellation never separates a committed
 * `PENDING` from [request] and never skips the report or the `FAILED` write. Under `NonCancellable`
 * the coroutine counts as active, so every failure, a cancellation that is not the caller's
 * included, is reported and marked `FAILED`. A failed `FAILED` write is dropped. When
 * [onRequestFailed] itself throws, `FAILED` is still written, and the callback's exception then
 * reaches the caller.
 */
suspend fun markPendingThenRequestOcr(
    markPending: suspend () -> Unit,
    request: () -> Unit,
    onRequestFailed: (Throwable) -> Unit,
    markFailed: suspend () -> Unit
) {
    withContext(NonCancellable) {
        suspendRunCatching {
            markPending()
            request()
        }.onFailure { error ->
            try {
                onRequestFailed(error)
            } finally {
                suspendRunCatching { markFailed() }
            }
        }
    }
}
