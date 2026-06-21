package com.rafaelpaula.beamdocs.scanner.ui

import android.app.Activity
import android.net.Uri
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.rafaelpaula.beamdocs.core.analytics.AnalyticsTracker
import com.rafaelpaula.beamdocs.core.billing.FeatureManager
import com.rafaelpaula.beamdocs.core.billing.ProAccessManager
import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.core.preferences.DocumentSettingsRepository
import com.rafaelpaula.beamdocs.core.preferences.ScanPageQuota
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerClient
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerResult
import com.rafaelpaula.beamdocs.scanner.usecase.CommitScannedDocumentRequest
import com.rafaelpaula.beamdocs.scanner.usecase.CreatePendingScanSessionResult
import com.rafaelpaula.beamdocs.scanner.usecase.CreatePendingScanSessionUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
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
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class ScanViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var scannerClient: ScannerClient
    private lateinit var pdfFileManager: PdfFileManager
    private lateinit var createSessionUseCase: CreatePendingScanSessionUseCase
    private lateinit var settingsRepository: DocumentSettingsRepository
    private lateinit var proAccessManager: ProAccessManager
    private lateinit var featureManager: FeatureManager
    private lateinit var analytics: AnalyticsTracker
    private lateinit var errorTracker: ErrorTracker
    private lateinit var activity: Activity
    private lateinit var launcher: ActivityResultLauncher<IntentSenderRequest>
    private lateinit var proFlow: MutableStateFlow<Boolean>
    private lateinit var quotaFlow: MutableStateFlow<ScanPageQuota>

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        scannerClient = mock()
        pdfFileManager = mock()
        createSessionUseCase = mock()
        proFlow = MutableStateFlow(false)
        quotaFlow = MutableStateFlow(ScanPageQuota(usedPages = 0))
        settingsRepository = mock {
            on { scanPageQuotaFlow }.thenReturn(quotaFlow)
        }
        proAccessManager = mock {
            on { isProUnlockedFlow }.thenReturn(proFlow)
        }
        featureManager = mock()
        analytics = mock()
        errorTracker = mock()
        activity = mock()
        launcher = mock()
        whenever(featureManager.getScanPageLimitPerSession(any(), any())).thenReturn(1)
        whenever(pdfFileManager.generateFileName(false)).thenReturn("Scan.pdf")
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `double start is blocked while scanner is launching`() = runViewModelTest {
        val viewModel = createViewModel()

        viewModel.startScan(activity, launcher)
        viewModel.startScan(activity, launcher)

        verify(scannerClient, times(1)).startScan(any(), any(), any(), any())
        verify(analytics, times(1)).trackScanStarted(any())
    }

    @Test
    fun `blocked double start during saving does not duplicate analytics`() = runViewModelTest {
        val uri = mock<Uri>()
        lateinit var viewModel: ScanViewModel
        whenever(scannerClient.parseResult(any(), anyOrNull())).thenReturn(ScannerResult.PdfReady(uri, 1))
        whenever(createSessionUseCase.invoke(any())).thenAnswer {
            viewModel.startScan(activity, launcher)
            CreatePendingScanSessionResult.Success(sessionId = "session-42", pageCount = 1)
        }
        viewModel = createViewModel()

        viewModel.startScan(activity, launcher)
        viewModel.handleScanResult(Activity.RESULT_OK, null)
        advanceUntilIdle()

        verify(scannerClient, times(1)).startScan(any(), any(), any(), any())
        verify(analytics, times(1)).trackScanStarted(any())
        assertEquals(ScanUiState.ReviewSessionReady("session-42"), viewModel.uiState.value)
    }

    @Test
    fun `guard resets after cancel`() = runViewModelTest {
        val viewModel = createViewModel()
        whenever(scannerClient.parseResult(any(), anyOrNull())).thenReturn(ScannerResult.Cancelled)

        viewModel.startScan(activity, launcher)
        viewModel.handleScanResult(Activity.RESULT_CANCELED, null)
        advanceUntilIdle()
        viewModel.startScan(activity, launcher)

        verify(scannerClient, times(2)).startScan(any(), any(), any(), any())
        assertEquals(ScanUiState.Scanning, viewModel.uiState.value)
    }

    @Test
    fun `guard resets after start failure`() = runViewModelTest {
        doAnswer { invocation ->
            val onFailure = invocation.getArgument<(ScannerResult.ScannerUnavailable, Throwable) -> Unit>(3)
            onFailure(ScannerResult.ScannerUnavailable, IllegalStateException("scanner unavailable"))
            null
        }.whenever(scannerClient).startScan(any(), any(), any(), any())
        val viewModel = createViewModel()

        viewModel.startScan(activity, launcher)
        viewModel.startScan(activity, launcher)

        verify(scannerClient, times(2)).startScan(any(), any(), any(), any())
        assertEquals(ScanUiState.Error(ScanError.ScannerUnavailable), viewModel.uiState.value)
    }

    @Test
    fun `guard resets after parse failure`() = runViewModelTest {
        val viewModel = createViewModel()
        whenever(scannerClient.parseResult(any(), anyOrNull())).thenReturn(ScannerResult.ScanFailed)

        viewModel.startScan(activity, launcher)
        viewModel.handleScanResult(Activity.RESULT_OK, null)
        advanceUntilIdle()
        viewModel.startScan(activity, launcher)

        verify(scannerClient, times(2)).startScan(any(), any(), any(), any())
        assertEquals(ScanUiState.Scanning, viewModel.uiState.value)
    }

    @Test
    fun `guard resets after save failure`() = runViewModelTest {
        val uri = mock<Uri>()
        val viewModel = createViewModel()
        whenever(scannerClient.parseResult(any(), anyOrNull())).thenReturn(ScannerResult.PdfReady(uri, 1))
        whenever(createSessionUseCase.invoke(any())).thenReturn(
            CreatePendingScanSessionResult.Failure(
                error = ScanError.SaveFailed,
                analyticsKey = "save_io_error"
            )
        )

        viewModel.startScan(activity, launcher)
        viewModel.handleScanResult(Activity.RESULT_OK, null)
        advanceUntilIdle()
        viewModel.startScan(activity, launcher)

        verify(scannerClient, times(2)).startScan(any(), any(), any(), any())
        assertEquals(ScanUiState.Scanning, viewModel.uiState.value)
    }

    @Test
    fun `guard resets after save success`() = runViewModelTest {
        val uri = mock<Uri>()
        val viewModel = createViewModel()
        whenever(scannerClient.parseResult(any(), anyOrNull())).thenReturn(ScannerResult.PdfReady(uri, 1))
        whenever(createSessionUseCase.invoke(any())).thenReturn(
            CreatePendingScanSessionResult.Success(sessionId = "session-42", pageCount = 1)
        )

        viewModel.startScan(activity, launcher)
        viewModel.handleScanResult(Activity.RESULT_OK, null)
        advanceUntilIdle()
        viewModel.startScan(activity, launcher)

        verify(scannerClient, times(2)).startScan(any(), any(), any(), any())
        assertEquals(ScanUiState.Scanning, viewModel.uiState.value)
    }

    @Test
    fun `cancel does not commit pending document or show error`() = runViewModelTest {
        val viewModel = createViewModel()
        whenever(scannerClient.parseResult(any(), anyOrNull())).thenReturn(ScannerResult.Cancelled)

        viewModel.startScan(activity, launcher)
        viewModel.handleScanResult(Activity.RESULT_CANCELED, null)
        advanceUntilIdle()

        verify(createSessionUseCase, never()).invoke(any())
        assertEquals(ScanUiState.Cancelled, viewModel.uiState.value)
    }

    @Test
    fun `scan success maps use case result to review session state`() = runViewModelTest {
        val uri = mock<Uri>()
        val viewModel = createViewModel()
        whenever(scannerClient.parseResult(any(), anyOrNull())).thenReturn(ScannerResult.PdfReady(uri, 1))
        whenever(createSessionUseCase.invoke(any())).thenReturn(
            CreatePendingScanSessionResult.Success(sessionId = "session-42", pageCount = 1)
        )

        viewModel.startScan(activity, launcher)
        viewModel.handleScanResult(Activity.RESULT_OK, null)
        advanceUntilIdle()

        assertEquals(ScanUiState.ReviewSessionReady("session-42"), viewModel.uiState.value)
        verify(analytics).trackPdfSaved(any(), org.mockito.kotlin.eq(1))
    }

    @Test
    fun `import success maps use case result to import review session state`() = runViewModelTest {
        val uri = mock<Uri>()
        val viewModel = createViewModel()
        whenever(createSessionUseCase.invoke(any())).thenReturn(
            CreatePendingScanSessionResult.Success(sessionId = "session-import", pageCount = 1)
        )

        viewModel.importPdf(com.rafaelpaula.beamdocs.core.privacy.OperationalUri.from(uri))
        advanceUntilIdle()

        assertEquals(ScanUiState.ImportReviewSessionReady("session-import"), viewModel.uiState.value)
    }

    @Test
    fun `use case failure maps to error state and analytics key`() = runViewModelTest {
        val uri = mock<Uri>()
        val viewModel = createViewModel()
        whenever(scannerClient.parseResult(any(), anyOrNull())).thenReturn(ScannerResult.PdfReady(uri, 1))
        whenever(createSessionUseCase.invoke(any())).thenReturn(
            CreatePendingScanSessionResult.Failure(
                error = ScanError.PdfUnreadable,
                analyticsKey = "pdf_validation_unreadable"
            )
        )

        viewModel.startScan(activity, launcher)
        viewModel.handleScanResult(Activity.RESULT_OK, null)
        advanceUntilIdle()

        assertEquals(ScanUiState.Error(ScanError.PdfUnreadable), viewModel.uiState.value)
        verify(analytics).trackPdfSaveFailed(any(), org.mockito.kotlin.eq("pdf_validation_unreadable"))
    }

    @Test
    fun `scan commit request keeps quota and source data at use case boundary`() = runViewModelTest {
        val uri = mock<Uri>()
        val viewModel = createViewModel()
        whenever(scannerClient.parseResult(any(), anyOrNull())).thenReturn(ScannerResult.PdfReady(uri, 2))
        whenever(createSessionUseCase.invoke(any())).thenReturn(
            CreatePendingScanSessionResult.Success(sessionId = "session-42", pageCount = 2)
        )

        viewModel.startScan(activity, launcher)
        viewModel.handleScanResult(Activity.RESULT_OK, null)
        advanceUntilIdle()

        verify(createSessionUseCase).invoke(
            org.mockito.kotlin.check<CommitScannedDocumentRequest> { request ->
                assertEquals("Scan", request.requestedName)
                assertEquals("Scan.pdf", request.fallbackFileName)
                assertEquals(2, request.reportedPageCount)
                assertEquals("scan", request.sourceType)
                assertEquals(false, request.requiresSignature)
                assertEquals(false, request.isProUnlocked)
            }
        )
    }

    private fun runViewModelTest(block: suspend kotlinx.coroutines.test.TestScope.() -> Unit) =
        runTest(dispatcher, testBody = block)

    private fun createViewModel(): ScanViewModel =
        ScanViewModel(
            scannerClient = scannerClient,
            pdfFileManager = pdfFileManager,
            createPendingScanSessionUseCase = createSessionUseCase,
            settingsRepository = settingsRepository,
            proAccessManager = proAccessManager,
            featureManager = featureManager,
            analytics = analytics,
            errorTracker = errorTracker
        )
}
