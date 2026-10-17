package com.rafaelpaula.beamdocs.signatures.usecase

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.signatures.domain.model.PlacedStamp
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.SignedPdfOutcome
import com.rafaelpaula.beamdocs.signatures.domain.model.SignedPdfResult
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.rafaelpaula.beamdocs.signatures.domain.model.StampLimits
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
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
    private val signature = PlacedStamp(StampContent.Signature("signature-ref"), placement)
    private lateinit var repository: PdfSigningRepository
    private lateinit var useCase: SaveSignedCopyUseCase

    @Before
    fun setUp() {
        repository = mock()
        useCase = SaveSignedCopyUseCase(repository)
    }

    @Test
    fun `missing signature fails before adapter call`() = runTest {
        assertRefusedWith(SaveSignedCopyError.SignatureMissing, emptyList())
    }

    @Test
    fun `text without a signature is refused before adapter call`() = runTest {
        assertRefusedWith(SaveSignedCopyError.SignatureMissing, listOf(text(pageIndex = 0)))
    }

    @Test
    fun `blank signature ref is refused before adapter call`() = runTest {
        assertRefusedWith(
            SaveSignedCopyError.SignatureMissing,
            listOf(PlacedStamp(StampContent.Signature(" "), placement))
        )
    }

    @Test
    fun `two signatures are refused before adapter call`() = runTest {
        assertRefusedWith(SaveSignedCopyError.SignatureMissing, listOf(signature, signature))
    }

    @Test
    fun `stamps over the per-page limit are refused before adapter call`() = runTest {
        val stamps = listOf(signature) + List(StampLimits.MAX_ADDED_PER_PAGE + 1) { text(pageIndex = 0) }
        assertRefusedWith(SaveSignedCopyError.InvalidPlacement, stamps)
    }

    @Test
    fun `stamps over the document limit are refused before adapter call`() = runTest {
        val stamps = listOf(signature) + List(StampLimits.MAX_ADDED_PER_DOCUMENT + 1) { text(pageIndex = it % 3) }
        assertRefusedWith(SaveSignedCopyError.InvalidPlacement, stamps)
    }

    @Test
    fun `text the dialog could not produce is refused before adapter call`() = runTest {
        listOf("", "  padded ", "two\nlines", "a".repeat(81)).forEach { raw ->
            val stamps = listOf(signature, PlacedStamp(StampContent.Text(raw, TextStampKind.Text), placement))
            assertRefusedWith(SaveSignedCopyError.InvalidPlacement, stamps)
        }
    }

    @Test
    fun `signature with stamps at the limits reaches the adapter in list order`() = runTest {
        val stamps = List(StampLimits.MAX_ADDED_PER_PAGE) { text(pageIndex = 0) } +
            signature +
            List(StampLimits.MAX_ADDED_PER_PAGE) { text(pageIndex = 1) }
        whenever(repository.createSignedCopy(7L, stamps)).thenReturn(SignedPdfOutcome.SaveFailed)

        assertEquals(SaveSignedCopyResult.Failure(SaveSignedCopyError.SaveFailed), useCase(7L, stamps))
        verify(repository).createSignedCopy(7L, stamps)
    }

    @Test
    fun `adapter errors keep their user-facing semantics`() = runTest {
        whenever(repository.createSignedCopy(7L, listOf(signature))).thenReturn(SignedPdfOutcome.TooManyPages)
        assertEquals(SaveSignedCopyResult.Failure(SaveSignedCopyError.TooManyPages), useCase(7L, listOf(signature)))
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
        whenever(repository.createSignedCopy(7L, listOf(signature)))
            .thenReturn(SignedPdfOutcome.Success(SignedPdfResult(signed)))
        assertEquals(SaveSignedCopyResult.Success(signed), useCase(7L, listOf(signature)))
    }

    private suspend fun assertRefusedWith(error: SaveSignedCopyError, stamps: List<PlacedStamp>) {
        assertEquals(SaveSignedCopyResult.Failure(error), useCase(7L, stamps))
        verify(repository, never()).createSignedCopy(any(), any())
    }

    private fun text(pageIndex: Int) = PlacedStamp(
        StampContent.Text("Text", TextStampKind.Text),
        placement.copy(pageIndex = pageIndex)
    )
}
