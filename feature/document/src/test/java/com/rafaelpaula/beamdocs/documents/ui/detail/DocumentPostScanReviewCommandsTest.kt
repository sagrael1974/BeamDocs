package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCommands
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentOcrState
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.documents.domain.repository.OcrRequestState
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingDocuments
import com.rafaelpaula.beamdocs.documents.domain.usecase.EnqueueDocumentOcrUseCase
import com.rafaelpaula.beamdocs.folders.domain.usecase.PostScanReviewInput
import com.rafaelpaula.beamdocs.folders.domain.usecase.PostScanReviewResult
import com.rafaelpaula.beamdocs.folders.domain.usecase.PostScanReviewSaved
import com.rafaelpaula.beamdocs.folders.domain.usecase.SavePostScanReviewUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions

/**
 * The post-save OCR handoff is best effort, but only against failures: a caller cancelled at any of
 * its steps gets the cancellation back instead of a saved result. A caller cancelled before the OCR
 * decision gets nothing logged; once the request has started, its failure is still logged first
 * (SEC2m, SEC2n). The save itself has committed by then. The locked read-decide-write and its
 * FAILED fallback are pinned in `PostReviewOcrRequestTest`.
 */
class DocumentPostScanReviewCommandsTest {

    private lateinit var caller: Job
    private lateinit var documentsRepository: DocumentPostScanReviewCommandsDocumentRoles
    private lateinit var ocrScheduler: OcrScheduler
    private lateinit var errorTracker: ErrorTracker
    private lateinit var commands: DocumentPostScanReviewCommands
    private var result: PostScanReviewResult? = null

    @Before
    fun setUp() {
        val saved = PostScanReviewResult.Saved(
            PostScanReviewSaved(folderLearning = mock(), correctedTitle = null, shouldRecordFolderLearning = false)
        )
        val savePostScanReview = mock<SavePostScanReviewUseCase> {
            onBlocking { invoke(any()) } doReturn saved
        }
        documentsRepository = mock()
        ocrScheduler = mock()
        errorTracker = mock()
        commands = DocumentPostScanReviewCommands(
            savePostScanReview = savePostScanReview,
            enqueueDocumentOcr = EnqueueDocumentOcrUseCase(documentsRepository, ocrScheduler),
            errorTracker = errorTracker
        )
    }

    @Test
    fun `a saved review asks for OCR through the scheduler when the locked state allows it`() = runTest {
        stubRequest { shouldRequest, request, _ ->
            if (shouldRequest(OcrRequestState(OcrStatus.NONE, hasExtractedText = false))) request()
        }

        val saved = commands.save(pendingInput())

        assertTrue(saved is PostScanReviewResult.Saved)
        verify(ocrScheduler).enqueue(DOCUMENT_ID)
        verifyNoInteractions(errorTracker)
    }

    @Test
    fun `a save cancelled before the OCR decision hands the cancellation on and logs nothing`() = runTest {
        stubRequest { _, _, _ ->
            caller.cancel()
            currentCoroutineContext().ensureActive()
        }

        caller = launch { result = commands.save(pendingInput()) }
        caller.join()

        assertCancelled()
        verify(ocrScheduler, never()).enqueue(any())
        verifyNoInteractions(errorTracker)
    }

    @Test
    fun `a failed OCR request is logged and the save still succeeds`() = runTest {
        val failure = IllegalStateException("worker unavailable")
        stubRequest { _, _, onRequestFailed -> onRequestFailed(failure) }

        val saved = commands.save(pendingInput())

        assertTrue(saved is PostScanReviewResult.Saved)
        verify(errorTracker).logNonFatal(failure, "post_scan_review_ocr_enqueue_failed")
    }

    @Test
    fun `a save cancelled after a failed OCR request logs it, then hands the cancellation on`() = runTest {
        val failure = IllegalStateException("db closed")
        stubRequest { _, _, onRequestFailed ->
            caller.cancel()
            // The real request reports under NonCancellable and hands the cancellation on after (SEC2n).
            onRequestFailed(failure)
            currentCoroutineContext().ensureActive()
        }

        caller = launch { result = commands.save(pendingInput()) }
        caller.join()

        assertCancelled()
        verify(errorTracker).logNonFatal(failure, "post_scan_review_ocr_enqueue_failed")
    }

    /** What the conditional request does is pinned in `PostReviewOcrRequestTest`; here it is scripted. */
    @Suppress("UNCHECKED_CAST")
    private fun stubRequest(
        script: suspend (
            shouldRequest: (OcrRequestState?) -> Boolean,
            request: () -> Unit,
            onRequestFailed: (Throwable) -> Unit
        ) -> Unit
    ) {
        documentsRepository.stub {
            onBlocking { requestOcrIf(eq(DOCUMENT_ID), any(), any(), any()) } doSuspendableAnswer { invocation ->
                script(
                    invocation.getArgument(1) as (OcrRequestState?) -> Boolean,
                    invocation.getArgument(2) as () -> Unit,
                    invocation.getArgument(3) as (Throwable) -> Unit
                )
            }
        }
    }

    private fun assertCancelled() {
        assertTrue(caller.isCancelled)
        assertNull(result)
    }

    private fun pendingInput(): PostScanReviewInput = mock {
        on { documentId } doReturn DOCUMENT_ID
        on { isPending } doReturn true
    }

    private companion object {
        const val DOCUMENT_ID = 7L
    }
}

/** The document roles the subject under test is built from, behind one mock. */
private interface DocumentPostScanReviewCommandsDocumentRoles : DocumentCommands, DocumentOcrState, DocumentQueries, PendingDocuments
