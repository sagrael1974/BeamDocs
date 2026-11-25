package com.rafaelpaula.beamdocs.documents.domain.usecase

import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentOcrState
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.documents.domain.repository.OcrRequestState
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

/**
 * The OCR request after a document was written, one mode per behaviour that exists (C3).
 *
 * The callers' own tests keep their scenarios; this pins what the three modes do differently: which
 * statuses are written, when a failure is reported, and which cancellation escapes. The locked
 * read-decide-write of [EnqueueDocumentOcrUseCase.afterPostScanReview] is pinned where it runs,
 * in `PostReviewOcrRequestTest` (data/documents).
 */
class EnqueueDocumentOcrUseCaseTest {
    private lateinit var documentsRepository: OcrStateAndQueries
    private lateinit var ocrScheduler: OcrScheduler
    private lateinit var useCase: EnqueueDocumentOcrUseCase
    private val reported = mutableListOf<Throwable>()
    private val events = mutableListOf<String>()
    private lateinit var caller: Job
    private var returned = false
    private var escaped: Throwable? = null

    @Before
    fun setUp() {
        documentsRepository = mock()
        ocrScheduler = mock()
        useCase = EnqueueDocumentOcrUseCase(documentsRepository, ocrScheduler)
    }

    // withoutStatus

    @Test
    fun `without status only the scheduler is asked`() {
        useCase.withoutStatus(DOCUMENT_ID)

        verify(ocrScheduler).enqueue(DOCUMENT_ID)
        verifyNoInteractions(documentsRepository)
    }

    @Test
    fun `without status a scheduler failure reaches the caller unchanged and writes nothing`() {
        val failure = IllegalStateException("worker unavailable")
        doThrow(failure).whenever(ocrScheduler).enqueue(DOCUMENT_ID)

        val thrown = runCatching { useCase.withoutStatus(DOCUMENT_ID) }.exceptionOrNull()

        assertSame(failure, thrown)
        verifyNoInteractions(documentsRepository)
    }

    @Test
    fun `without status a scheduler cancellation reaches the caller unchanged`() {
        val cancellation = CancellationException("work request cancelled")
        doThrow(cancellation).whenever(ocrScheduler).enqueue(DOCUMENT_ID)

        val thrown = runCatching { useCase.withoutStatus(DOCUMENT_ID) }.exceptionOrNull()

        assertSame(cancellation, thrown)
        verifyNoInteractions(documentsRepository)
    }

    // withStatus

    @Test
    fun `with status the row is marked pending before the scheduler is asked`() = runTest {
        useCase.withStatus(DOCUMENT_ID, reported::add)

        inOrder(documentsRepository, ocrScheduler) {
            verify(documentsRepository).updateOcrStatus(DOCUMENT_ID, null, OcrStatus.PENDING)
            verify(ocrScheduler).enqueue(DOCUMENT_ID)
        }
        verify(documentsRepository, never()).updateOcrStatus(DOCUMENT_ID, null, OcrStatus.FAILED)
        assertEquals(emptyList<Throwable>(), reported)
    }

    @Test
    fun `with status a scheduler failure is reported before the row is marked failed`() = runTest {
        val failure = IllegalStateException("worker unavailable")
        doThrow(failure).whenever(ocrScheduler).enqueue(DOCUMENT_ID)
        val order = mutableListOf<String>()
        whenever(documentsRepository.updateOcrStatus(DOCUMENT_ID, null, OcrStatus.FAILED)).thenAnswer {
            order += "failed"
            Unit
        }

        useCase.withStatus(DOCUMENT_ID) { error ->
            reported += error
            order += "reported"
        }

        assertEquals(listOf(failure), reported)
        assertEquals(listOf("reported", "failed"), order)
    }

    @Test
    fun `with status a failed pending write is reported, marked failed and never enqueued`() = runTest {
        val failure = IllegalStateException("db busy")
        whenever(documentsRepository.updateOcrStatus(DOCUMENT_ID, null, OcrStatus.PENDING)).thenThrow(failure)

        useCase.withStatus(DOCUMENT_ID, reported::add)

        assertEquals(listOf<Throwable>(failure), reported)
        verify(documentsRepository).updateOcrStatus(DOCUMENT_ID, null, OcrStatus.FAILED)
        verify(ocrScheduler, never()).enqueue(any())
    }

    @Test
    fun `with status a failed failed write is dropped after the report`() = runTest {
        doThrow(IllegalStateException("worker unavailable")).whenever(ocrScheduler).enqueue(DOCUMENT_ID)
        whenever(documentsRepository.updateOcrStatus(DOCUMENT_ID, null, OcrStatus.FAILED))
            .thenThrow(IllegalStateException("db closed"))

        useCase.withStatus(DOCUMENT_ID, reported::add)

        assertEquals(1, reported.size)
    }

    @Test
    fun `with status a throwing report still marks the row failed, then its exception reaches the caller`() = runTest {
        doThrow(IllegalStateException("worker unavailable")).whenever(ocrScheduler).enqueue(DOCUMENT_ID)
        val reportFailure = IllegalStateException("tracker down")

        val thrown = runCatching { useCase.withStatus(DOCUMENT_ID) { throw reportFailure } }.exceptionOrNull()

        // Stack-trace recovery may hand on a copy, so the type and message identify it.
        assertTrue(thrown is IllegalStateException && thrown.message == reportFailure.message)
        verify(documentsRepository).updateOcrStatus(DOCUMENT_ID, null, OcrStatus.FAILED)
    }

    @Test
    fun `with status a cancellation that is not the caller's is a failure`() = runTest {
        val foreign = CancellationException("work request cancelled")
        doThrow(foreign).whenever(ocrScheduler).enqueue(DOCUMENT_ID)

        useCase.withStatus(DOCUMENT_ID, reported::add)

        assertEquals(listOf<Throwable>(foreign), reported)
        verify(documentsRepository).updateOcrStatus(DOCUMENT_ID, null, OcrStatus.FAILED)
    }

    @Test
    fun `with status a caller cancelled after the pending commit still enqueues once, then is cancelled`() = runTest {
        whenever(documentsRepository.updateOcrStatus(DOCUMENT_ID, null, OcrStatus.PENDING)).doSuspendableAnswer {
            events += "pending committed"
            caller.cancel()
            // The real status write checks its caller's cancellation (SEC2l), in its own context.
            currentCoroutineContext().ensureActive()
        }
        doAnswer { events += "enqueued" }.whenever(ocrScheduler).enqueue(DOCUMENT_ID)

        runCancellable { useCase.withStatus(DOCUMENT_ID, reported::add) }

        assertCancellationEscaped()
        assertEquals(listOf("pending committed", "enqueued", "cancelled"), events)
        verify(ocrScheduler, times(1)).enqueue(DOCUMENT_ID)
        assertEquals(emptyList<Throwable>(), reported)
        verify(documentsRepository, never()).updateOcrStatus(DOCUMENT_ID, null, OcrStatus.FAILED)
    }

    @Test
    fun `with status a caller cancelled before the call still marks pending and enqueues`() = runTest {
        whenever(documentsRepository.updateOcrStatus(DOCUMENT_ID, null, OcrStatus.PENDING)).doSuspendableAnswer {
            currentCoroutineContext().ensureActive()
            events += "pending committed"
        }
        doAnswer { events += "enqueued" }.whenever(ocrScheduler).enqueue(DOCUMENT_ID)

        runCancellable {
            caller.cancel()
            useCase.withStatus(DOCUMENT_ID, reported::add)
        }

        assertCancellationEscaped()
        assertEquals(listOf("pending committed", "enqueued", "cancelled"), events)
        assertEquals(emptyList<Throwable>(), reported)
        verify(documentsRepository, never()).updateOcrStatus(DOCUMENT_ID, null, OcrStatus.FAILED)
    }

    @Test
    fun `with status a caller cancelled while a pending write fails reports, marks failed, then is cancelled`() =
        runTest {
            val failure = IllegalStateException("db closed")
            whenever(documentsRepository.updateOcrStatus(DOCUMENT_ID, null, OcrStatus.PENDING)).thenAnswer {
                caller.cancel()
                throw failure
            }
            whenever(documentsRepository.updateOcrStatus(DOCUMENT_ID, null, OcrStatus.FAILED)).thenAnswer {
                events += "failed"
                Unit
            }

            runCancellable {
                useCase.withStatus(DOCUMENT_ID) { error ->
                    reported += error
                    events += "reported"
                }
            }

            assertCancellationEscaped()
            assertEquals(listOf<Throwable>(failure), reported)
            assertEquals(listOf("reported", "failed", "cancelled"), events)
            verify(ocrScheduler, never()).enqueue(any())
        }

    @Test
    fun `with status a caller cancelled while marking failed keeps the report`() = runTest {
        doThrow(IllegalStateException("worker unavailable")).whenever(ocrScheduler).enqueue(DOCUMENT_ID)
        whenever(documentsRepository.updateOcrStatus(DOCUMENT_ID, null, OcrStatus.FAILED)).thenAnswer {
            caller.cancel()
            throw IllegalStateException("db closed")
        }

        runCancellable { useCase.withStatus(DOCUMENT_ID, reported::add) }

        assertCancellationEscaped()
        assertEquals(1, reported.size)
    }

    // afterPostScanReview: the read, the decision and the write run in DocumentOcrState.requestOcrIf
    // under the document's OCR write lock (SEC2n); its own tests pin that sequence and its
    // cancellation boundary. Here: the decision, the request and the report the use case hands it.

    @Test
    fun `after review OCR that is running or has text is left alone`() = runTest {
        val shouldRequest = afterReviewArguments().shouldRequest

        listOf(
            OcrRequestState(OcrStatus.PENDING, hasExtractedText = false),
            OcrRequestState(OcrStatus.PROCESSING, hasExtractedText = false),
            OcrRequestState(OcrStatus.DONE, hasExtractedText = true)
        ).forEach { current -> assertFalse("$current", shouldRequest(current)) }
    }

    @Test
    fun `after review OCR that never ran, failed or found no text is requested`() = runTest {
        val shouldRequest = afterReviewArguments().shouldRequest

        listOf(
            OcrRequestState(OcrStatus.NONE, hasExtractedText = false),
            OcrRequestState(OcrStatus.FAILED, hasExtractedText = false),
            OcrRequestState(OcrStatus.NO_TEXT, hasExtractedText = false),
            OcrRequestState(OcrStatus.DONE, hasExtractedText = false)
        ).forEach { current -> assertTrue("$current", shouldRequest(current)) }
    }

    @Test
    fun `after review a state that cannot be read or a missing row is requested`() = runTest {
        assertTrue(afterReviewArguments().shouldRequest(null))
    }

    @Test
    fun `after review the request asks the scheduler for the document and writes nothing itself`() = runTest {
        val arguments = afterReviewArguments()
        verify(ocrScheduler, never()).enqueue(any())

        arguments.request()

        assertEquals(DOCUMENT_ID, arguments.id)
        verify(ocrScheduler, times(1)).enqueue(DOCUMENT_ID)
        verify(documentsRepository, never()).updateOcrStatus(any(), anyOrNull(), any())
    }

    @Test
    fun `after review a failed request reaches the caller's report`() = runTest {
        val failure = IllegalStateException("worker unavailable")

        afterReviewArguments().onRequestFailed(failure)

        assertEquals(listOf<Throwable>(failure), reported)
    }

    @Test
    fun `after review a cancellation from the conditional request reaches the caller`() = runTest {
        documentsRepository.stub {
            onBlocking { requestOcrIf(any(), any(), any(), any()) } doSuspendableAnswer {
                caller.cancel()
                currentCoroutineContext().ensureActive()
            }
        }

        runCancellable { useCase.afterPostScanReview(DOCUMENT_ID, reported::add) }

        assertCancellationEscaped()
        verify(ocrScheduler, never()).enqueue(any())
    }

    private class AfterReviewArguments(
        val id: Long,
        val shouldRequest: (OcrRequestState?) -> Boolean,
        val request: () -> Unit,
        val onRequestFailed: (Throwable) -> Unit
    )

    /** Runs [EnqueueDocumentOcrUseCase.afterPostScanReview] and returns what it handed the state. */
    @Suppress("UNCHECKED_CAST")
    private suspend fun afterReviewArguments(): AfterReviewArguments {
        var captured: AfterReviewArguments? = null
        documentsRepository.stub {
            onBlocking { requestOcrIf(any(), any(), any(), any()) } doSuspendableAnswer { invocation ->
                captured = AfterReviewArguments(
                    id = invocation.getArgument(0),
                    shouldRequest = invocation.getArgument(1) as (OcrRequestState?) -> Boolean,
                    request = invocation.getArgument(2) as () -> Unit,
                    onRequestFailed = invocation.getArgument(3) as (Throwable) -> Unit
                )
            }
        }
        useCase.afterPostScanReview(DOCUMENT_ID, reported::add)
        return checkNotNull(captured) { "afterPostScanReview did not reach requestOcrIf" }
    }

    private fun TestScope.runCancellable(block: suspend () -> Unit) {
        caller = launch {
            try {
                block()
                returned = true
            } catch (cancellation: CancellationException) {
                escaped = cancellation
                events += "cancelled"
                throw cancellation
            }
        }
        testScheduler.advanceUntilIdle()
    }

    private fun assertCancellationEscaped() {
        assertTrue("the call must not return", !returned)
        assertTrue(escaped is CancellationException)
    }

    private companion object {
        const val DOCUMENT_ID = 7L
    }
}

/** One mock for both roles the use case reaches, so stubs and verifications stay on one object. */
private interface OcrStateAndQueries : DocumentOcrState, DocumentQueries
