package com.rafaelpaula.beamdocs.documents.domain.usecase

import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

/**
 * The order this use case exists to own: OCR work is cancelled before anything is deleted.
 *
 * The batch is here for a second reason. A multi-select used to run one deletion per document, so
 * a failure part-way left a prefix of the selection gone; it is now a single repository call, and
 * the atomicity of that call is what the store's own test proves.
 */
class DeleteDocumentUseCaseTest {
    private lateinit var documentsRepository: DocumentsRepository
    private lateinit var ocrScheduler: OcrScheduler
    private lateinit var useCase: DeleteDocumentUseCase

    @Before
    fun setUp() {
        documentsRepository = mock()
        ocrScheduler = mock()
        useCase = DeleteDocumentUseCase(documentsRepository, ocrScheduler)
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
}
