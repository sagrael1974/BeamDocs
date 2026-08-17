package com.rafaelpaula.beamdocs.signatures.usecase

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.SignedPdfOutcome
import com.rafaelpaula.beamdocs.signatures.domain.model.SignedPdfResult
import com.rafaelpaula.beamdocs.signatures.domain.repository.PdfSigningRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class SaveSignedCopyUseCaseTest {
    private val placement = SignaturePlacement(xPercent = 0.3f, yPercent = 0.7f, widthPercent = 0.35f)
    private lateinit var repository: PdfSigningRepository
    private lateinit var useCase: SaveSignedCopyUseCase

    @Before
    fun setUp() {
        repository = mock()
        useCase = SaveSignedCopyUseCase(repository)
    }

    @Test
    fun `missing signature fails before adapter call`() = runTest {
        assertEquals(SaveSignedCopyResult.Failure(SaveSignedCopyError.SignatureMissing), useCase(7L, placement, null))
        verify(repository, never()).createSignedCopy(any(), any(), any())
    }

    @Test
    fun `adapter errors keep their user-facing semantics`() = runTest {
        whenever(repository.createSignedCopy(7L, "signature-ref", placement)).thenReturn(SignedPdfOutcome.TooManyPages)
        assertEquals(SaveSignedCopyResult.Failure(SaveSignedCopyError.TooManyPages), useCase(7L, placement, "signature-ref"))
    }

    @Test
    fun `saved document returns through opaque adapter result`() = runTest {
        val signed = DocumentItem(
            id = 42L,
            fileName = "Contract - signed.pdf",
            fileUri = "stored-ref",
            thumbnailUri = null,
            createdAt = 1L,
            pageCount = 2,
            requiresSignature = false
        )
        whenever(repository.createSignedCopy(7L, "signature-ref", placement))
            .thenReturn(SignedPdfOutcome.Success(SignedPdfResult(signed)))
        assertEquals(SaveSignedCopyResult.Success(signed), useCase(7L, placement, "signature-ref"))
    }
}
