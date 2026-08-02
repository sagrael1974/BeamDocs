package com.rafaelpaula.beamdocs.signatures.usecase

import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePagePreview
import com.rafaelpaula.beamdocs.signatures.domain.model.SigningUnavailableReason
import com.rafaelpaula.beamdocs.signatures.domain.repository.PdfSigningRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class LoadSigningSessionUseCaseTest {
    private lateinit var documentsRepository: DocumentsRepository
    private lateinit var signatureRepository: SavedSignatureRepository
    private lateinit var pdfSigningRepository: PdfSigningRepository
    private lateinit var useCase: LoadSigningSessionUseCase

    @Before
    fun setUp() {
        documentsRepository = mock()
        signatureRepository = mock()
        pdfSigningRepository = mock()
        useCase = LoadSigningSessionUseCase(
            documentsRepository = documentsRepository,
            signatureRepository = signatureRepository,
            pdfSigningRepository = pdfSigningRepository
        )
    }

    @Test
    fun `missing document short-circuits`() = runTest {
        whenever(documentsRepository.getDocument(1L)).thenReturn(null)

        val result = useCase(1L)

        assertEquals(LoadSigningSessionResult.DocumentMissing, result)
    }

    @Test
    fun `document over the signing page limit is rejected before rendering`() = runTest {
        whenever(documentsRepository.getDocument(1L)).thenReturn(document(pageCount = 45))

        val result = useCase(1L)

        val success = result as LoadSigningSessionResult.Success
        assertEquals(SigningUnavailableReason.TooManyPages(actual = 45, limit = 30), success.unavailableReason)
        assertNull(success.pagePreview)
        verify(pdfSigningRepository, never()).renderFirstPage(any(), any())
    }

    @Test
    fun `oversized document is rejected before rendering`() = runTest {
        whenever(documentsRepository.getDocument(1L))
            .thenReturn(document(pageCount = 5, fileSizeBytes = 60L * 1024L * 1024L))

        val result = useCase(1L)

        val success = result as LoadSigningSessionResult.Success
        assertEquals(SigningUnavailableReason.TooLarge, success.unavailableReason)
        verify(pdfSigningRepository, never()).renderFirstPage(any(), any())
    }

    @Test
    fun `document within the limit renders and stays available`() = runTest {
        whenever(documentsRepository.getDocument(1L)).thenReturn(document(pageCount = 28))
        whenever(signatureRepository.getDefaultSignature()).thenReturn(null)
        whenever(pdfSigningRepository.renderFirstPage(any(), any()))
            .thenReturn(SignaturePagePreview(ByteArray(1)))
        whenever(pdfSigningRepository.findSignatureField(any())).thenReturn(null)

        val result = useCase(1L)

        val success = result as LoadSigningSessionResult.Success
        assertNull(success.unavailableReason)
        verify(pdfSigningRepository).renderFirstPage(any(), any())
    }

    @Test
    fun `unrenderable document within the limit reports unreadable`() = runTest {
        whenever(documentsRepository.getDocument(1L)).thenReturn(document(pageCount = 3))
        whenever(signatureRepository.getDefaultSignature()).thenReturn(null)
        whenever(pdfSigningRepository.renderFirstPage(any(), any())).thenReturn(null)

        val result = useCase(1L)

        val success = result as LoadSigningSessionResult.Success
        assertTrue(success.unavailableReason is SigningUnavailableReason.Unreadable)
    }

    private fun document(pageCount: Int, fileSizeBytes: Long? = null) = DocumentItem(
        id = 1L,
        fileName = "Contract.pdf",
        fileUri = "secure/source.pdf",
        thumbnailUri = null,
        createdAt = 1_000L,
        pageCount = pageCount,
        fileSizeBytes = fileSizeBytes,
        requiresSignature = true
    )
}
