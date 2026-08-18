package com.rafaelpaula.beamdocs.settings.ui

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.core.platform.signatures.SignatureSource
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.settings.usecase.LoadSavedSignatureBitmapUseCase
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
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

        viewModel.saveSignatureFromPdf(uri)
        advanceUntilIdle()

        verify(signatureRepository).saveAsDefault(SignatureSource.Pdf(uri))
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
            )
        )
}
