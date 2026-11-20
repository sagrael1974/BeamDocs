package com.rafaelpaula.beamdocs.documents.domain.usecase

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentDeletion
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries

/**
 * The order this use case exists to own: OCR work is cancelled before anything is deleted.
 *
 * The batch is here for a second reason. A multi-select used to run one deletion per document, so
 * a failure part-way left a prefix of the selection gone; it is now a single repository call, and
 * the atomicity of that call is what the store's own test proves.
 */
class DeleteDocumentUseCaseTest {
    private lateinit var documentsRepository: DeletionAndQueries
    private lateinit var ocrScheduler: OcrScheduler
    private lateinit var useCase: DeleteDocumentUseCase

    @Before
    fun setUp() {
        documentsRepository = mock()
        ocrScheduler = mock()
        useCase = DeleteDocumentUseCase(documentsRepository, documentsRepository, ocrScheduler)
    }

    @Test
    fun `a single document is cancelled before it is deleted`() = runTest {
        useCase(7L)

        inOrder(ocrScheduler, documentsRepository) {
            verify(ocrScheduler).cancel(7L)
            verify(documentsRepository).deleteDocument(7L)
        }
    }

    @Test
    fun `a batch is deleted in one call, not one call per document`() = runTest {
        useCase(listOf(1L, 2L, 3L))

        verify(documentsRepository).deleteDocuments(listOf(1L, 2L, 3L))
        verify(documentsRepository, never()).deleteDocument(any())
    }

    @Test
    fun `every document in a batch has its OCR cancelled before anything is deleted`() = runTest {
        useCase(listOf(1L, 2L))

        inOrder(ocrScheduler, documentsRepository) {
            verify(ocrScheduler).cancel(1L)
            verify(ocrScheduler).cancel(2L)
            verify(documentsRepository).deleteDocuments(listOf(1L, 2L))
        }
    }

    @Test
    fun `an empty selection still reaches the repository as an empty batch`() = runTest {
        useCase(emptyList<Long>())

        verify(documentsRepository).deleteDocuments(emptyList())
        verify(ocrScheduler, never()).cancel(any())
    }

    @Test
    fun `an expired draft is cancelled before its conditional deletion`() = runTest {
        whenever(documentsRepository.deleteExpiredPendingDraft(7L, CUTOFF)).thenReturn(true)

        assertTrue(useCase.deleteExpiredDraft(7L, CUTOFF))

        inOrder(ocrScheduler, documentsRepository) {
            verify(ocrScheduler).cancel(7L)
            verify(documentsRepository).deleteExpiredPendingDraft(7L, CUTOFF)
        }
        verify(ocrScheduler, never()).enqueue(any())
        verify(documentsRepository, never()).deleteDocument(any())
    }

    /** Save → enqueue OCR → cleanup cancel → skipped delete: the saved document must get OCR again. */
    @Test
    fun `a draft saved meanwhile gets its unfinished OCR back`() = runTest {
        listOf(OcrStatus.NONE, OcrStatus.PENDING, OcrStatus.PROCESSING).forEach { status ->
            reset(ocrScheduler, documentsRepository)
            whenever(documentsRepository.deleteExpiredPendingDraft(7L, CUTOFF)).thenReturn(false)
            whenever(documentsRepository.getDocument(7L)).thenReturn(savedDocument(status))

            assertFalse(useCase.deleteExpiredDraft(7L, CUTOFF))

            inOrder(ocrScheduler, documentsRepository) {
                verify(ocrScheduler).cancel(7L)
                verify(documentsRepository).deleteExpiredPendingDraft(7L, CUTOFF)
                verify(ocrScheduler).enqueue(7L)
            }
        }
    }

    @Test
    fun `a draft saved meanwhile with finished OCR is not enqueued again`() = runTest {
        listOf(OcrStatus.DONE, OcrStatus.NO_TEXT, OcrStatus.FAILED).forEach { status ->
            reset(ocrScheduler, documentsRepository)
            whenever(documentsRepository.deleteExpiredPendingDraft(7L, CUTOFF)).thenReturn(false)
            whenever(documentsRepository.getDocument(7L)).thenReturn(savedDocument(status))

            assertFalse(useCase.deleteExpiredDraft(7L, CUTOFF))

            verify(ocrScheduler, never()).enqueue(any())
        }
    }

    @Test
    fun `a draft that is already gone enqueues nothing`() = runTest {
        whenever(documentsRepository.deleteExpiredPendingDraft(7L, CUTOFF)).thenReturn(false)
        whenever(documentsRepository.getDocument(7L)).thenReturn(null)

        assertFalse(useCase.deleteExpiredDraft(7L, CUTOFF))

        verify(ocrScheduler, never()).enqueue(any())
    }

    /**
     * Cancelled exactly between the skipped deletion and the repair. A plain mock has no suspension
     * point, so the read yields: without a non-cancellable repair that is where it would stop.
     */
    @Test
    fun `a cancellation between the skip and the repair still restores OCR and propagates`() = runTest {
        var returned = false
        documentsRepository.stub {
            onBlocking { deleteExpiredPendingDraft(7L, CUTOFF) } doSuspendableAnswer {
                currentCoroutineContext().cancel()
                false
            }
            onBlocking { getDocument(7L) } doSuspendableAnswer {
                yield()
                savedDocument(OcrStatus.PENDING)
            }
        }

        val job = launch {
            useCase.deleteExpiredDraft(7L, CUTOFF)
            returned = true
        }
        job.join()

        verify(ocrScheduler).enqueue(7L)
        assertTrue(job.isCancelled)
        assertFalse("the cancellation reaches the caller", returned)
    }

    @Test
    fun `a cancellation thrown by the deletion still restores OCR and propagates`() = runTest {
        documentsRepository.stub {
            onBlocking { deleteExpiredPendingDraft(7L, CUTOFF) } doSuspendableAnswer {
                currentCoroutineContext().cancel()
                yield()
                false
            }
            onBlocking { getDocument(7L) } doReturn savedDocument(OcrStatus.PROCESSING)
        }

        val job = launch { useCase.deleteExpiredDraft(7L, CUTOFF) }
        job.join()

        verify(ocrScheduler).enqueue(7L)
        assertTrue(job.isCancelled)
    }

    @Test
    fun `an ordinary deletion failure still restores OCR and the failure reaches the caller`() = runTest {
        documentsRepository.stub {
            onBlocking { deleteExpiredPendingDraft(7L, CUTOFF) } doThrow IllegalStateException("delete")
            onBlocking { getDocument(7L) } doReturn savedDocument(OcrStatus.NONE)
        }

        val thrown = runCatching { useCase.deleteExpiredDraft(7L, CUTOFF) }.exceptionOrNull()

        assertEquals("delete", thrown?.message)
        verify(ocrScheduler).enqueue(7L)
    }

    @Test
    fun `a failed repair does not hide the deletion failure`() = runTest {
        documentsRepository.stub {
            onBlocking { deleteExpiredPendingDraft(7L, CUTOFF) } doThrow IllegalStateException("delete")
            onBlocking { getDocument(7L) } doThrow IllegalStateException("read")
        }

        val thrown = runCatching { useCase.deleteExpiredDraft(7L, CUTOFF) }.exceptionOrNull()

        assertEquals("delete", thrown?.message)
        assertEquals(listOf("read"), thrown?.suppressed?.map { it.message })
    }

    /** Cancelled while the deletion fails: the repair's failure is kept, not replaced by the cancellation. */
    @Test
    fun `a failed repair under cancellation is kept with the deletion failure`() = runTest {
        documentsRepository.stub {
            onBlocking { deleteExpiredPendingDraft(7L, CUTOFF) } doSuspendableAnswer {
                currentCoroutineContext().cancel()
                throw IllegalStateException("delete")
            }
            onBlocking { getDocument(7L) } doThrow IllegalStateException("read")
        }
        var thrown: Throwable? = null

        val job = launch {
            thrown = runCatching { useCase.deleteExpiredDraft(7L, CUTOFF) }.exceptionOrNull()
        }
        job.join()

        assertEquals("delete", thrown?.message)
        assertEquals(listOf("read"), thrown?.suppressed?.map { it.message })
    }

    private fun savedDocument(ocrStatus: OcrStatus) = DocumentItem(
        id = 7L,
        fileName = "scan.pdf",
        thumbnailUri = null,
        createdAt = 1L,
        pageCount = 1,
        ocrStatus = ocrStatus,
        isPending = false
    )

    private companion object {
        const val CUTOFF = 1_000L
    }
}

/** One mock for the roles the subject reaches, so stubs and verifications stay on one object. */
private interface DeletionAndQueries : DocumentDeletion, DocumentQueries
