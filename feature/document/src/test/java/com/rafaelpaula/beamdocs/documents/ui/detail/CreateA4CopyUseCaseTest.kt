package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.core.billing.ProAccessManager
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.A4CopyOutcome
import com.rafaelpaula.beamdocs.documents.domain.repository.A4CopyRejection
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentA4CopyWriter
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentOcrState
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.documents.domain.usecase.CheckDocumentCreationCapacityUseCase
import com.rafaelpaula.beamdocs.documents.domain.usecase.EnqueueDocumentOcrUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/**
 * What is left on the feature side once the copy itself belongs to [DocumentA4CopyWriter]: the
 * preflight, the mapping to a UI outcome, and the best-effort OCR enqueue. The cleanup ordering of
 * a failed copy is asserted in `A4CopyRegistrarTest` in `:data:documents`.
 */
class CreateA4CopyUseCaseTest {
    private lateinit var repository: CreateA4CopyUseCaseDocumentRoles
    private lateinit var a4CopyWriter: DocumentA4CopyWriter
    private lateinit var ocrScheduler: OcrScheduler
    private lateinit var proAccessManager: ProAccessManager
    private lateinit var useCase: CreateA4CopyUseCase
    private lateinit var sourceDocument: DocumentItem

    @Before
    fun setUp() {
        repository = mock()
        a4CopyWriter = mock()
        ocrScheduler = mock()
        proAccessManager = mock()
        whenever(proAccessManager.isProUnlockedFlow).thenReturn(flowOf(false))
        whenever(repository.getDocumentCount()).thenReturn(flowOf(0))
        useCase = CreateA4CopyUseCase(
            documentsRepository = repository,
            a4CopyWriter = a4CopyWriter,
            enqueueDocumentOcr = EnqueueDocumentOcrUseCase(repository, repository, ocrScheduler),
            checkDocumentCreationCapacity = CheckDocumentCreationCapacityUseCase(
                documentsRepository = repository,
                proAccessManager = proAccessManager
            )
        )
        sourceDocument = DocumentItem(
            id = 7L,
            fileName = "Invoice.pdf",
            fileUri = "dpdf:11111111-1111-4111-8111-111111111111",
            pdfPath = "/secure/Invoice.pdf",
            thumbnailUri = "original-thumb.jpg",
            createdAt = 0L,
            pageCount = 1,
            sourceType = SOURCE_TYPE_IMPORT
        )
    }

    @Test
    fun `missing document is refused before any capacity or copy work`() = runTest {
        whenever(repository.getDocument(7L)).thenReturn(null)

        val result = useCase(7L)

        assertEquals(CreateA4CopyResult.Failure(CreateA4CopyError.DocumentMissing), result)
        verify(a4CopyWriter, never()).isA4CopyEligible(any())
        verify(a4CopyWriter, never()).createA4Copy(any(), any())
    }

    @Test
    fun `full capacity returns limit reached before eligibility is even asked`() = runTest {
        whenever(repository.getDocument(7L)).thenReturn(sourceDocument)
        whenever(repository.getDocumentCount()).thenReturn(flowOf(60))

        val result = useCase(7L)

        assertEquals(CreateA4CopyResult.Failure(CreateA4CopyError.LimitReached), result)
        verify(a4CopyWriter, never()).isA4CopyEligible(any())
        verify(a4CopyWriter, never()).createA4Copy(any(), any())
    }

    @Test
    fun `an ineligible document never reaches the writer`() = runTest {
        whenever(repository.getDocument(7L)).thenReturn(sourceDocument)
        whenever(a4CopyWriter.isA4CopyEligible(sourceDocument)).thenReturn(false)

        val result = useCase(7L)

        assertEquals(CreateA4CopyResult.Failure(CreateA4CopyError.NotEligible), result)
        verify(a4CopyWriter, never()).createA4Copy(any(), any())
    }

    @Test
    fun `success returns the committed copy and enqueues OCR`() = runTest {
        givenEligibleSource()
        whenever(a4CopyWriter.createA4Copy(any(), any())).thenReturn(A4CopyOutcome.Created(42L))

        val result = useCase(7L)

        assertEquals(CreateA4CopyResult.Success(documentId = 42L), result)
        verify(repository).updateOcrStatus(42L, null, OcrStatus.PENDING)
        verify(ocrScheduler).enqueue(42L)
    }

    @Test
    fun `ocr enqueue failure keeps committed copy and marks OCR failed`() = runTest {
        givenEligibleSource()
        whenever(a4CopyWriter.createA4Copy(any(), any())).thenReturn(A4CopyOutcome.Created(42L))
        doThrow(IllegalStateException("worker unavailable")).whenever(ocrScheduler).enqueue(42L)

        val result = useCase(7L)

        assertEquals(CreateA4CopyResult.Success(documentId = 42L), result)
        verify(repository).updateOcrStatus(42L, null, OcrStatus.PENDING)
        verify(repository).updateOcrStatus(42L, null, OcrStatus.FAILED)
    }

    /**
     * The copy has committed; a failed PENDING write is still marked FAILED under a cancelled
     * caller (SEC2m), and the caller gets its cancellation afterwards.
     */
    @Test
    fun `a copy cancelled while its OCR pending write fails marks it failed, then hands the cancellation on`() =
        runTest {
            givenEligibleSource()
            whenever(a4CopyWriter.createA4Copy(any(), any())).thenReturn(A4CopyOutcome.Created(42L))
            lateinit var caller: Job
            var result: CreateA4CopyResult? = null
            whenever(repository.updateOcrStatus(42L, null, OcrStatus.PENDING)).thenAnswer {
                caller.cancel()
                throw IllegalStateException("db closed")
            }

            caller = launch { result = useCase(7L) }
            caller.join()

            assertTrue(caller.isCancelled)
            assertNull(result)
            verify(ocrScheduler, never()).enqueue(any())
            verify(repository).updateOcrStatus(42L, null, OcrStatus.FAILED)
        }

    @Test
    fun `a copy cancelled while marking OCR failed hands the cancellation on`() = runTest {
        givenEligibleSource()
        whenever(a4CopyWriter.createA4Copy(any(), any())).thenReturn(A4CopyOutcome.Created(42L))
        doThrow(IllegalStateException("worker unavailable")).whenever(ocrScheduler).enqueue(42L)
        lateinit var caller: Job
        var result: CreateA4CopyResult? = null
        whenever(repository.updateOcrStatus(42L, null, OcrStatus.FAILED)).thenAnswer {
            caller.cancel()
            throw IllegalStateException("db closed")
        }

        caller = launch { result = useCase(7L) }
        caller.join()

        assertTrue(caller.isCancelled)
        assertNull(result)
    }

    @Test
    fun `every writer rejection maps to its own error and skips OCR`() = runTest {
        val expected = mapOf(
            A4CopyRejection.SourceUnavailable to CreateA4CopyError.SourceUnavailable,
            A4CopyRejection.NormalizationFailed to CreateA4CopyError.NormalizationFailed,
            A4CopyRejection.OutputMissing to CreateA4CopyError.OutputMissing,
            A4CopyRejection.ValidationFailed to CreateA4CopyError.ValidationFailed,
            A4CopyRejection.SecureStoreFailed to CreateA4CopyError.SecureStoreFailed,
            A4CopyRejection.LimitReached to CreateA4CopyError.LimitReached,
            A4CopyRejection.SaveFailed to CreateA4CopyError.SaveFailed
        )
        assertEquals(A4CopyRejection.entries.toSet(), expected.keys)

        givenEligibleSource()
        expected.forEach { (rejection, error) ->
            whenever(a4CopyWriter.createA4Copy(any(), any()))
                .thenReturn(A4CopyOutcome.Rejected(rejection))

            assertEquals(CreateA4CopyResult.Failure(error), useCase(7L))
        }
        verify(repository, never()).updateOcrStatus(any(), anyOrNull(), any())
        verify(ocrScheduler, never()).enqueue(any())
    }

    private suspend fun givenEligibleSource() {
        whenever(repository.getDocument(7L)).thenReturn(sourceDocument)
        whenever(a4CopyWriter.isA4CopyEligible(sourceDocument)).thenReturn(true)
    }
}

/** The document roles the subject under test is built from, behind one mock. */
private interface CreateA4CopyUseCaseDocumentRoles : DocumentOcrState, DocumentQueries
