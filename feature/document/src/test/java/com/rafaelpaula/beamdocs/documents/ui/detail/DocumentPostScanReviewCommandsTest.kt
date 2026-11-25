package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCommands
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentOcrState
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingDocuments
import com.rafaelpaula.beamdocs.documents.domain.usecase.EnqueueDocumentOcrUseCase
import com.rafaelpaula.beamdocs.folders.domain.usecase.PostScanReviewInput
import com.rafaelpaula.beamdocs.folders.domain.usecase.PostScanReviewResult
import com.rafaelpaula.beamdocs.folders.domain.usecase.PostScanReviewSaved
import com.rafaelpaula.beamdocs.folders.domain.usecase.SavePostScanReviewUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.eq
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/**
 * The post-save OCR handoff is best effort, but only against failures: a caller cancelled at any of
 * its steps gets the cancellation back instead of a saved result. A caller cancelled during the
 * snapshot read gets nothing marked or logged; once the OCR request has started (SEC2m), its
 * failure is still logged and marked FAILED first. The save itself has committed by then.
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
            enqueueDocumentOcr = EnqueueDocumentOcrUseCase(documentsRepository, documentsRepository, ocrScheduler),
            errorTracker = errorTracker
        )
    }

    @Test
    fun `a save cancelled while reading the fresh snapshot hands the cancellation on`() = runTest {
        whenever(documentsRepository.getDocumentSnapshot(DOCUMENT_ID, resolveReadableThumbnail = false))
            .thenAnswer {
                caller.cancel()
                throw IllegalStateException("db closed")
            }

        caller = launch { result = commands.save(pendingInput()) }
        caller.join()

        assertCancelled()
        verify(documentsRepository, never()).updateOcrStatus(any(), anyOrNull(), any())
    }

    @Test
    fun `a save cancelled while a pending write fails logs, marks it failed, then hands the cancellation on`() =
        runTest {
            val failure = IllegalStateException("db closed")
            whenever(documentsRepository.updateOcrStatus(DOCUMENT_ID, null, OcrStatus.PENDING)).thenAnswer {
                caller.cancel()
                throw failure
            }

            caller = launch { result = commands.save(pendingInput()) }
            caller.join()

            assertCancelled()
            // From entry into withStatus the sequence finishes under a cancelled caller (SEC2m).
            inOrder(errorTracker, documentsRepository) {
                verify(errorTracker).logNonFatal(failure, "post_scan_review_ocr_enqueue_failed")
                verify(documentsRepository).updateOcrStatus(DOCUMENT_ID, null, OcrStatus.FAILED)
            }
        }

    @Test
    fun `a save cancelled while OCR is marked failed hands the cancellation on`() = runTest {
        doThrow(IllegalStateException("worker unavailable")).whenever(ocrScheduler).enqueue(DOCUMENT_ID)
        whenever(documentsRepository.updateOcrStatus(DOCUMENT_ID, null, OcrStatus.FAILED)).thenAnswer {
            caller.cancel()
            throw IllegalStateException("db closed")
        }

        caller = launch { result = commands.save(pendingInput()) }
        caller.join()

        assertCancelled()
        // Reported before the FAILED write, so the cancellation that hit that write cannot lose it.
        verify(errorTracker).logNonFatal(any(), eq("post_scan_review_ocr_enqueue_failed"))
    }

    @Test
    fun `a failed OCR enqueue is reported before the document is marked failed`() = runTest {
        val failure = IllegalStateException("worker unavailable")
        doThrow(failure).whenever(ocrScheduler).enqueue(DOCUMENT_ID)

        val saved = commands.save(pendingInput())

        assertTrue(saved is PostScanReviewResult.Saved)
        inOrder(errorTracker, documentsRepository) {
            verify(errorTracker).logNonFatal(failure, "post_scan_review_ocr_enqueue_failed")
            verify(documentsRepository).updateOcrStatus(DOCUMENT_ID, null, OcrStatus.FAILED)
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
