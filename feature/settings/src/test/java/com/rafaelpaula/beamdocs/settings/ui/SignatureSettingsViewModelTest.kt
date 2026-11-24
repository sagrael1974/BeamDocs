package com.rafaelpaula.beamdocs.settings.ui

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.core.platform.signatures.SignatureSource
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOutput
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOutputCleaner
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOutputCleanup
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerResultFixtures
import com.rafaelpaula.beamdocs.settings.usecase.LoadSavedSignatureBitmapUseCase
import com.rafaelpaula.beamdocs.signatures.domain.model.DrawnSignature
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureInkColor
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureStroke
import com.rafaelpaula.beamdocs.signatures.domain.model.StrokePoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/**
 * Settings › My signature.
 *
 * The decode dispatcher belongs to [LoadSavedSignatureBitmapUseCase], so the test can hand it the
 * scheduler's dispatcher and drain the state with `advanceUntilIdle()`. While the ViewModel wrapped
 * this flow in `flowOn(Dispatchers.IO)` the scheduler could not reach it and the assertion had to
 * wait on real time instead.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SignatureSettingsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var signatureRepository: SavedSignatureRepository
    private lateinit var savedSignatureFlow: MutableStateFlow<SignatureItem?>
    private val cleaner = RecordingScannerOutputCleaner()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        savedSignatureFlow = MutableStateFlow(null)
        signatureRepository = mock {
            on { savedSignatureFlow }.thenReturn(this@SignatureSettingsViewModelTest.savedSignatureFlow)
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `signature state follows the saved signature on the test scheduler`() = runTestWithDispatcher {
        val viewModel = createViewModel()
        backgroundScope.launch { viewModel.signatureSettingsState.collect() }

        savedSignatureFlow.value = SignatureItem(ref = "signature-ref", createdAt = 42L)
        advanceUntilIdle()

        assertEquals(
            SignatureItem(ref = "signature-ref", createdAt = 42L),
            viewModel.signatureSettingsState.value.savedSignature
        )
        assertEquals(false, viewModel.signatureSettingsState.value.isImportingSignature)
    }

    @Test
    fun `a failed import reports the error and clears the spinner`() = runTestWithDispatcher {
        whenever(signatureRepository.saveAsDefault(any())).thenReturn(null)
        val viewModel = createViewModel()
        backgroundScope.launch { viewModel.signatureSettingsState.collect() }

        viewModel.saveSignatureFromImage(OperationalUri.from(mock<android.net.Uri>()))
        advanceUntilIdle()

        assertEquals(
            SignatureSettingsEvent.ShowError(com.rafaelpaula.beamdocs.core.ui.R.string.signature_error_save),
            viewModel.events.first()
        )
        assertEquals(false, viewModel.signatureSettingsState.value.isImportingSignature)
    }

    /** Image and PDF imports differ only in the source they hand the repository. */
    @Test
    fun `a pdf import goes to the repository as a pdf source`() = runTestWithDispatcher {
        val viewModel = createViewModel()
        val uri = OperationalUri.from(mock<android.net.Uri>())

        viewModel.saveSignatureFromPdf(ScannerResultFixtures.pdfReady(uri, 1).output)
        advanceUntilIdle()

        verify(signatureRepository).saveAsDefault(SignatureSource.Pdf(uri))
    }

    /** SEC2i: the scanner's plaintext PDF goes only once the signature is saved. */
    @Test
    fun `a saved scanned signature discards that scanner output`() = runTestWithDispatcher {
        whenever(signatureRepository.saveAsDefault(any())).thenReturn(SignatureItem(ref = "saved", createdAt = 1L))
        val viewModel = createViewModel()
        val scan = ScannerResultFixtures.pdfReady(OperationalUri.from(mock<android.net.Uri>()), 1)

        viewModel.saveSignatureFromPdf(scan.output)
        advanceUntilIdle()

        assertSame(scan.uri, cleaner.discarded.single().uri)
    }

    @Test
    fun `a scanned signature that fails to save keeps the scanner output`() = runTestWithDispatcher {
        whenever(signatureRepository.saveAsDefault(any())).thenReturn(null)
        val viewModel = createViewModel()

        viewModel.saveSignatureFromPdf(ScannerResultFixtures.pdfReady(OperationalUri.from(mock<android.net.Uri>()), 1).output)
        advanceUntilIdle()

        assertTrue(cleaner.discarded.isEmpty())
    }

    @Test
    fun `a saved picked image is never discarded`() = runTestWithDispatcher {
        whenever(signatureRepository.saveAsDefault(any())).thenReturn(SignatureItem(ref = "saved", createdAt = 1L))
        val viewModel = createViewModel()

        viewModel.saveSignatureFromImage(OperationalUri.from(mock<android.net.Uri>()))
        advanceUntilIdle()

        assertTrue(cleaner.discarded.isEmpty())
    }

    @Test
    fun `a confirmed drawing goes to the repository as the new default`() = runTestWithDispatcher {
        val viewModel = createViewModel()
        val drawn = DrawnSignature(
            strokes = listOf(
                SignatureStroke(
                    listOf(
                        StrokePoint(0.1f, 0.5f, 1f, 0L),
                        StrokePoint(0.5f, 0.4f, 1f, 16L),
                        StrokePoint(0.9f, 0.5f, 1f, 32L)
                    )
                )
            ),
            aspectRatio = 2f,
            inkColor = SignatureInkColor.Black
        )

        viewModel.saveDrawnSignature(drawn)
        advanceUntilIdle()

        verify(signatureRepository).saveAsDefault(SignatureSource.Drawn(drawn))
    }

    @Test
    fun `deleting the signature delegates to the repository`() = runTestWithDispatcher {
        val viewModel = createViewModel()

        viewModel.deleteSignature()
        advanceUntilIdle()

        verify(signatureRepository).deleteDefaultSignature()
    }

    private fun runTestWithDispatcher(block: suspend kotlinx.coroutines.test.TestScope.() -> Unit) =
        runTest(dispatcher, testBody = block)

    private fun createViewModel(): SignatureSettingsViewModel =
        SignatureSettingsViewModel(
            signatureRepository = signatureRepository,
            loadSavedSignatureBitmap = LoadSavedSignatureBitmapUseCase(
                signatureRepository = signatureRepository,
                dispatchers = CoroutineDispatchers(
                    main = dispatcher,
                    io = dispatcher,
                    default = dispatcher
                )
            ),
            scannerOutputCleaner = cleaner
        )
}

private class RecordingScannerOutputCleaner : ScannerOutputCleaner {
    val discarded = mutableListOf<ScannerOutput>()

    override suspend fun discard(output: ScannerOutput): ScannerOutputCleanup {
        discarded += output
        return ScannerOutputCleanup.REMOVED
    }
}
