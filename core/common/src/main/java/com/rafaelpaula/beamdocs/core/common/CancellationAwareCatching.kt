package com.rafaelpaula.beamdocs.core.common

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * `runCatching` for suspend code: catches every failure except the cancellation of the coroutine
 * that runs it.
 *
 * After a failure it asks whether *this* coroutine is still active. If it was cancelled, that
 * cancellation is thrown and the caller never sees a [kotlin.Result]: a cancelled screen must not
 * show an error, and a cancelled commit must not read as a failed one. Otherwise the failure is
 * returned, including a `CancellationException` that belongs to someone else, such as an inner
 * `withTimeout` that fired or an awaited job that was cancelled elsewhere. Under
 * `withContext(NonCancellable)` this coroutine counts as active, so a cleanup tail keeps its
 * failures as values.
 *
 * Catches `Throwable`, as `runCatching` does. Replacing a narrower `catch` with it widens what is
 * caught; keep the `catch` and start it with `currentCoroutineContext().ensureActive()` instead.
 */
suspend inline fun <T> suspendRunCatching(block: () -> T): kotlin.Result<T> =
    try {
        kotlin.Result.success(block())
    } catch (throwable: Throwable) {
        currentCoroutineContext().ensureActive()
        kotlin.Result.failure(throwable)
    }

/**
 * `runCatching` whose block cannot suspend, stated in the type: the lambda is neither `suspend` nor
 * inline, so a suspend call inside it does not compile.
 *
 * This is a classification, not a fix. A block that cannot suspend cannot receive this coroutine's
 * cancellation, so catching everything in it swallows nothing that matters. It is the tool for
 * per-item cleanup loops, where one failed delete must not stop the next.
 */
fun <T> runCatchingNonSuspending(block: () -> T): kotlin.Result<T> = runCatching(block)
