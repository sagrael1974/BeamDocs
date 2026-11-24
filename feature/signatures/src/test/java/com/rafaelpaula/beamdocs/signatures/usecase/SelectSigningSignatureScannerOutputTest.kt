package com.rafaelpaula.beamdocs.signatures.usecase

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOutput
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOutputCleaner
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOutputCleanup
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerResultFixtures
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

/** SEC2i: a scanned signature's ML Kit PDF goes once the signature is selected, and only then. */
class SelectSigningSignatureScannerOutputTest {
    private val repository: SavedSignatureRepository = mock()
    private val cleaner = RecordingScannerOutputCleaner()
    private val useCase = SelectSigningSignatureUseCase(repository, cleaner)
    private val item = SignatureItem("cache/transient.png", 1L)

    @Test
    fun `a selected scanned signature discards that scanner output`() = runTest {
        whenever(repository.prepareTransient(any())).thenReturn(item)
        whenever(repository.loadSignatureBytes(any())).thenReturn(byteArrayOf(1))
        val scan = ScannerResultFixtures.pdfReady(OperationalUri.from(mock()), 1)

        val result = withDecodedPreview { useCase(SelectSigningSignatureRequest.Pdf(scan.output)) }

        assertTrue(result is SelectSigningSignatureResult.Selected)
        assertSame(scan.uri, cleaner.discarded.single().uri)
    }

    @Test
    fun `a scanned signature that cannot be prepared keeps the scanner output`() = runTest {
        whenever(repository.prepareTransient(any())).thenReturn(null)

        val result = useCase(SelectSigningSignatureRequest.Pdf(ScannerResultFixtures.pdfReady(OperationalUri.from(mock()), 1).output))

        assertSame(SelectSigningSignatureResult.Missing, result)
        assertTrue(cleaner.discarded.isEmpty())
    }

    @Test
    fun `a picked image is never discarded`() = runTest {
        whenever(repository.prepareTransient(any())).thenReturn(item)
        whenever(repository.loadSignatureBytes(any())).thenReturn(byteArrayOf(1))

        val result = withDecodedPreview { useCase(SelectSigningSignatureRequest.Image(OperationalUri.from(mock()))) }

        assertTrue(result is SelectSigningSignatureResult.Selected)
        assertTrue(cleaner.discarded.isEmpty())
    }

    @Test
    fun `a failed cleanup still selects the signature`() = runTest {
        cleaner.outcome = ScannerOutputCleanup.FAILED
        whenever(repository.prepareTransient(any())).thenReturn(item)
        whenever(repository.loadSignatureBytes(any())).thenReturn(byteArrayOf(1))

        val result = withDecodedPreview {
            useCase(SelectSigningSignatureRequest.Pdf(ScannerResultFixtures.pdfReady(OperationalUri.from(mock()), 1).output))
        }

        assertTrue(result is SelectSigningSignatureResult.Selected)
    }

    @Test
    fun `a cancellation during the cleanup still returns the prepared selection`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val slowCleaner = object : ScannerOutputCleaner {
            override suspend fun discard(output: ScannerOutput): ScannerOutputCleanup {
                gate.await()
                return ScannerOutputCleanup.REMOVED
            }
        }
        whenever(repository.prepareTransient(any())).thenReturn(item)
        whenever(repository.loadSignatureBytes(any())).thenReturn(byteArrayOf(1))
        var result: SelectSigningSignatureResult? = null

        withDecodedPreview {
            val job = launch(UnconfinedTestDispatcher(testScheduler)) {
                result = SelectSigningSignatureUseCase(repository, slowCleaner)(
                    SelectSigningSignatureRequest.Pdf(ScannerResultFixtures.pdfReady(OperationalUri.from(mock()), 1).output)
                )
            }
            job.cancel()
            gate.complete(Unit)
            job.join()
        }

        assertTrue(result is SelectSigningSignatureResult.Selected)
    }

    private inline fun <T> withDecodedPreview(block: () -> T): T =
        mockStatic(BitmapFactory::class.java).use { factory ->
            factory.`when`<Bitmap?> { BitmapFactory.decodeByteArray(anyOrNull(), any(), any()) }
                .thenReturn(mock<Bitmap>())
            block()
        }
}

internal class RecordingScannerOutputCleaner : ScannerOutputCleaner {
    val discarded = mutableListOf<ScannerOutput>()
    var outcome: ScannerOutputCleanup = ScannerOutputCleanup.REMOVED

    override suspend fun discard(output: ScannerOutput): ScannerOutputCleanup {
        discarded += output
        return outcome
    }
}
