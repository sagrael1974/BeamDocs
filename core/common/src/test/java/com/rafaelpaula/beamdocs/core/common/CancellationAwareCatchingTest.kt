package com.rafaelpaula.beamdocs.core.common

import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CancellationAwareCatchingTest {

    @Test
    fun successIsReturned() = runBlocking {
        assertEquals(kotlin.Result.success(7), suspendRunCatching { 7 })
    }

    @Test
    fun anOrdinaryFailureIsReturned() = runBlocking {
        val result = suspendRunCatching<Int> { throw IOException("disk") }

        assertTrue(result.exceptionOrNull() is IOException)
    }

    @Test
    fun theCallersCancellationEscapesInsteadOfBecomingAResult() = runBlocking {
        val suspended = CompletableDeferred<Unit>()
        var result: kotlin.Result<Unit>? = null
        var escaped: Throwable? = null

        val worker = launch {
            try {
                result = suspendRunCatching {
                    suspended.complete(Unit)
                    awaitCancellation()
                }
            } catch (cancellation: CancellationException) {
                escaped = cancellation
                throw cancellation
            }
        }
        suspended.await()
        worker.cancelAndJoin()

        assertNull(result)
        assertTrue(escaped is CancellationException)
    }

    @Test
    fun aCancelledCallerRethrowsEvenWhenTheBlockFailedForAnotherReason() = runBlocking {
        var result: kotlin.Result<Unit>? = null
        var escaped: Throwable? = null

        val worker = launch {
            try {
                currentCoroutineContext().job.cancel()
                result = suspendRunCatching { throw IOException("disk") }
            } catch (cancellation: CancellationException) {
                escaped = cancellation
                throw cancellation
            }
        }
        worker.join()

        assertNull(result)
        assertTrue(escaped is CancellationException)
    }

    @Test
    fun anInnerTimeoutIsAFailureWhileTheCallerStaysActive() = runBlocking {
        val result = suspendRunCatching { withTimeout(1) { awaitCancellation() } }

        assertTrue(result.exceptionOrNull() is TimeoutCancellationException)
        assertTrue(currentCoroutineContext().isActive)
    }

    @Test
    fun aForeignCancellationIsAFailureWhileTheCallerStaysActive() = runBlocking {
        val cancelledElsewhere = CompletableDeferred<Int>().apply { cancel() }

        val result = suspendRunCatching { cancelledElsewhere.await() }

        assertTrue(result.exceptionOrNull() is CancellationException)
        assertTrue(currentCoroutineContext().isActive)
    }

    @Test
    fun aCleanupTailUnderNonCancellableKeepsItsFailureAsAValue() = runBlocking {
        val suspended = CompletableDeferred<Unit>()
        var cleanup: kotlin.Result<Unit>? = null

        val worker = launch {
            try {
                suspended.complete(Unit)
                awaitCancellation()
            } finally {
                withContext(NonCancellable) {
                    cleanup = suspendRunCatching { throw IOException("cleanup") }
                }
            }
        }
        suspended.await()
        worker.cancelAndJoin()

        assertTrue(cleanup?.exceptionOrNull() is IOException)
    }

    @Test
    fun theNonSuspendingVariantReturnsEveryFailure() {
        assertEquals(kotlin.Result.success(3), runCatchingNonSuspending { 3 })
        assertTrue(runCatchingNonSuspending { throw IOException("disk") }.exceptionOrNull() is IOException)
        // Classification, not filtering: the block cannot suspend, so whatever it throws is its own.
        assertTrue(
            runCatchingNonSuspending { throw CancellationException("own") }.exceptionOrNull()
                is CancellationException
        )
    }
}
