package com.rafaelpaula.beamdocs.signatures.usecase

import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.core.platform.signatures.SignatureSource
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerResultFixtures
import com.rafaelpaula.beamdocs.signatures.domain.model.DrawnSignature
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureInkColor
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureStroke
import com.rafaelpaula.beamdocs.signatures.domain.model.StrokePoint
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/**
 * The signing-screen selection must never overwrite the saved default: scanning or
 * picking a photo routes to [SavedSignatureRepository.prepareTransient], and only the
 * explicit "use saved" path reads the stored default. (Bitmap preview decoding is an
 * Android static, stubbed to null in plain unit tests, so these assert routing.)
 */
class SelectSigningSignatureUseCaseTest {
    private lateinit var repository: SavedSignatureRepository
    private lateinit var useCase: SelectSigningSignatureUseCase

    private val uri: OperationalUri = mock()
    private val cleaner = RecordingScannerOutputCleaner()

    @Before
    fun setUp() {
        repository = mock()
        useCase = SelectSigningSignatureUseCase(repository, cleaner)
    }

    @Test
    fun `image selection prepares a transient and never touches the saved default`() = runTest {
        whenever(repository.prepareTransient(any())).thenReturn(SignatureItem("cache/transient.png", 1L))

        useCase(SelectSigningSignatureRequest.Image(uri))

        verify(repository).prepareTransient(SignatureSource.Image(uri))
        verify(repository, never()).saveAsDefault(any())
        verify(repository, never()).promoteToDefault(any())
        verify(repository, never()).getDefaultSignature()
    }

    @Test
    fun `pdf selection prepares a transient and never touches the saved default`() = runTest {
        whenever(repository.prepareTransient(any())).thenReturn(SignatureItem("cache/transient.png", 1L))

        useCase(SelectSigningSignatureRequest.Pdf(ScannerResultFixtures.pdfReady(uri, 1).output))

        verify(repository).prepareTransient(SignatureSource.Pdf(uri))
        verify(repository, never()).saveAsDefault(any())
        verify(repository, never()).getDefaultSignature()
    }

    @Test
    fun `drawn selection prepares a transient and never touches the saved default`() = runTest {
        val drawn = DrawnSignature(
            strokes = listOf(SignatureStroke(listOf(StrokePoint(0.1f, 0.2f, 1f, 0L)))),
            aspectRatio = 2f,
            inkColor = SignatureInkColor.Black
        )
        whenever(repository.prepareTransient(any())).thenReturn(SignatureItem("cache/transient.png", 1L))

        useCase(SelectSigningSignatureRequest.Drawn(drawn))

        verify(repository).prepareTransient(SignatureSource.Drawn(drawn))
        verify(repository, never()).saveAsDefault(any())
        verify(repository, never()).getDefaultSignature()
    }

    @Test
    fun `saved selection reads the default and prepares no transient`() = runTest {
        whenever(repository.getDefaultSignature()).thenReturn(SignatureItem("files/default.png", 1L))

        useCase(SelectSigningSignatureRequest.Saved)

        verify(repository).getDefaultSignature()
        verify(repository, never()).prepareTransient(any())
        verify(repository, never()).saveAsDefault(any())
    }

    @Test
    fun `missing signature yields a Missing result`() = runTest {
        whenever(repository.getDefaultSignature()).thenReturn(null)

        val result = useCase(SelectSigningSignatureRequest.Saved)

        assertEquals(SelectSigningSignatureResult.Missing, result)
    }
}
