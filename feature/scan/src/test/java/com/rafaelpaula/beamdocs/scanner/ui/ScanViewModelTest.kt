package com.rafaelpaula.beamdocs.scanner.ui

import android.net.Uri
import com.rafaelpaula.beamdocs.core.analytics.AnalyticsTracker
import com.rafaelpaula.beamdocs.core.billing.ProAccessManager
import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.documents.domain.usecase.CheckDocumentCreationCapacityUseCase
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerResult
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerResultFixtures
import com.rafaelpaula.beamdocs.scanner.usecase.CommitScannedDocumentRequest
import com.rafaelpaula.beamdocs.scanner.usecase.CreatePendingScanSessionResult
import com.rafaelpaula.beamdocs.scanner.usecase.CreatePendingScanSessionUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.check
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class ScanViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var pdfFileManager: PdfFileManager
    private lateinit var createSessionUseCase: CreatePendingScanSessionUseCase
    private lateinit var proAccessManager: ProAccessManager
    private lateinit var documentsRepository: DocumentQueries
    private lateinit var analytics: AnalyticsTracker
    private lateinit var proFlow: MutableStateFlow<Boolean>

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        pdfFileManager = mock()
        createSessionUseCase = mock()
        proFlow = MutableStateFlow(false)
        proAccessManager = mock {
            on { isProUnlockedFlow }.thenReturn(proFlow)
        }
        documentsRepository = mock()
        analytics = mock()
        whenever(documentsRepository.getDocumentCount()).thenReturn(MutableStateFlow(0))
        whenever(pdfFileManager.generateFileName(false)).thenReturn("Scan.pdf")
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `start scan emits only a clean launcher effect`() = runViewModelTest {
        val viewModel = createViewModel()
        val effects = collectEffects(viewModel)

        viewModel.startScan()
        advanceUntilIdle()

        assertEquals(listOf(ScanUiEffect.LaunchScanner(pageLimit = 30)), effects)
        assertEquals(ScanUiState.Scanning, viewModel.uiState.value)
        verify(analytics).trackScanStarted(any())
    }

    @Test
    fun `double start is blocked while scanner is launching`() = runViewModelTest {
        val viewModel = createViewModel()
        val effects = collectEffects(viewModel)

        viewModel.startScan()
        viewModel.startScan()
        advanceUntilIdle()

        assertEquals(1, effects.size)
        verify(analytics, times(1)).trackScanStarted(any())
    }

    @Test
    fun `scan does not launch when free capacity is full`() = runViewModelTest {
        whenever(documentsRepository.getDocumentCount()).thenReturn(MutableStateFlow(60))
        val viewModel = createViewModel()
        val effects = collectEffects(viewModel)

        viewModel.startScan()
        advanceUntilIdle()

        assertEquals(emptyList<ScanUiEffect>(), effects)
        assertEquals(ScanUiState.Error(ScanError.DocumentLimitReached), viewModel.uiState.value)
        verify(analytics, never()).trackScanStarted(any())
    }

    @Test
    fun `blocked double start during saving does not duplicate analytics`() = runViewModelTest {
        val uri = mock<Uri>()
        lateinit var viewModel: ScanViewModel
        whenever(createSessionUseCase.invoke(any())).thenAnswer {
            viewModel.startScan()
            CreatePendingScanSessionResult.Success(sessionId = "session-42", pageCount = 1)
        }
        viewModel = createViewModel()
        collectEffects(viewModel)

        viewModel.startScan()
        viewModel.onScannerResult(ScannerResultFixtures.pdfReady(OperationalUri.from(uri), 1))
        advanceUntilIdle()

        verify(analytics, times(1)).trackScanStarted(any())
        assertEquals(ScanUiState.ReviewSessionReady("session-42"), viewModel.uiState.value)
    }

    @Test
    fun `guard resets after cancel`() = runViewModelTest {
        val viewModel = createViewModel()
        val effects = collectEffects(viewModel)

        viewModel.startScan()
        viewModel.onScannerResult(ScannerResult.Cancelled)
        advanceUntilIdle()
        viewModel.startScan()
        advanceUntilIdle()

        assertEquals(2, effects.size)
        assertEquals(ScanUiState.Scanning, viewModel.uiState.value)
    }

    @Test
    fun `guard resets after scanner unavailable`() = runViewModelTest {
        val viewModel = createViewModel()
        val effects = collectEffects(viewModel)

        viewModel.startScan()
        viewModel.onScannerResult(ScannerResult.ScannerUnavailable)
        advanceUntilIdle()
        viewModel.startScan()
        advanceUntilIdle()

        assertEquals(2, effects.size)
        assertEquals(ScanUiState.Scanning, viewModel.uiState.value)
    }

    @Test
    fun `guard resets after parse failure`() = runViewModelTest {
        val viewModel = createViewModel()
        val effects = collectEffects(viewModel)

        viewModel.startScan()
        advanceUntilIdle()
        val flowId = argumentCaptor<String>()
        verify(analytics).trackScanStarted(flowId.capture())
        // Also the result of a scanner start that failed after its launch returned.
        viewModel.onScannerResult(ScannerResult.ScanFailed)
        advanceUntilIdle()

        assertEquals(ScanUiState.Error(ScanError.ScanFailed), viewModel.uiState.value)
        verify(analytics, times(1)).trackPdfSaveFailed(eq(flowId.firstValue), eq("scan_failed"))
        verify(analytics, never()).trackScanCancelled(any())
        verify(createSessionUseCase, never()).invoke(any())

        viewModel.startScan()
        advanceUntilIdle()

        assertEquals(2, effects.size)
        assertEquals(ScanUiState.Scanning, viewModel.uiState.value)
    }

    @Test
    fun `guard resets after save failure`() = runViewModelTest {
        val uri = mock<Uri>()
        val viewModel = createViewModel()
        val effects = collectEffects(viewModel)
        whenever(createSessionUseCase.invoke(any())).thenReturn(
            CreatePendingScanSessionResult.Failure(
                error = ScanError.SaveFailed,
                analyticsKey = "save_io_error"
            )
        )

        viewModel.startScan()
        viewModel.onScannerResult(ScannerResultFixtures.pdfReady(OperationalUri.from(uri), 1))
        advanceUntilIdle()
        viewModel.startScan()
        advanceUntilIdle()

        assertEquals(2, effects.size)
        assertEquals(ScanUiState.Scanning, viewModel.uiState.value)
    }

    @Test
    fun `guard resets after save success`() = runViewModelTest {
        val uri = mock<Uri>()
        val viewModel = createViewModel()
        val effects = collectEffects(viewModel)
        whenever(createSessionUseCase.invoke(any())).thenReturn(
            CreatePendingScanSessionResult.Success(sessionId = "session-42", pageCount = 1)
        )

        viewModel.startScan()
        viewModel.onScannerResult(ScannerResultFixtures.pdfReady(OperationalUri.from(uri), 1))
        advanceUntilIdle()
        viewModel.startScan()
        advanceUntilIdle()

        assertEquals(2, effects.size)
        assertEquals(ScanUiState.Scanning, viewModel.uiState.value)
    }

    @Test
    fun `cancel does not commit pending document or show error`() = runViewModelTest {
        val viewModel = createViewModel()
        collectEffects(viewModel)

        viewModel.startScan()
        viewModel.onScannerResult(ScannerResult.Cancelled)
        advanceUntilIdle()

        verify(createSessionUseCase, never()).invoke(any())
        assertEquals(ScanUiState.Cancelled, viewModel.uiState.value)
    }

    @Test
    fun `scan success maps use case result to review session state`() = runViewModelTest {
        val uri = mock<Uri>()
        val viewModel = createViewModel()
        collectEffects(viewModel)
        whenever(createSessionUseCase.invoke(any())).thenReturn(
            CreatePendingScanSessionResult.Success(sessionId = "session-42", pageCount = 1)
        )

        viewModel.startScan()
        viewModel.onScannerResult(ScannerResultFixtures.pdfReady(OperationalUri.from(uri), 1))
        advanceUntilIdle()

        assertEquals(ScanUiState.ReviewSessionReady("session-42"), viewModel.uiState.value)
        verify(analytics).trackPdfSaved(any(), eq(1))
    }

    @Test
    fun `import success maps use case result to import review session state`() = runViewModelTest {
        val uri = mock<Uri>()
        val viewModel = createViewModel()
        whenever(createSessionUseCase.invoke(any())).thenReturn(
            CreatePendingScanSessionResult.Success(sessionId = "session-import", pageCount = 1)
        )

        viewModel.importPdf(OperationalUri.from(uri))
        advanceUntilIdle()

        assertEquals(ScanUiState.ImportReviewSessionReady("session-import"), viewModel.uiState.value)
    }

    @Test
    fun `use case failure maps to error state and analytics key`() = runViewModelTest {
        val uri = mock<Uri>()
        val viewModel = createViewModel()
        collectEffects(viewModel)
        whenever(createSessionUseCase.invoke(any())).thenReturn(
            CreatePendingScanSessionResult.Failure(
                error = ScanError.PdfUnreadable,
                analyticsKey = "pdf_validation_unreadable"
            )
        )

        viewModel.startScan()
        viewModel.onScannerResult(ScannerResultFixtures.pdfReady(OperationalUri.from(uri), 1))
        advanceUntilIdle()

        assertEquals(ScanUiState.Error(ScanError.PdfUnreadable), viewModel.uiState.value)
        verify(analytics).trackPdfSaveFailed(any(), eq("pdf_validation_unreadable"))
    }

    @Test
    fun `scan commit request keeps quota and source data at use case boundary`() = runViewModelTest {
        val uri = mock<Uri>()
        val viewModel = createViewModel()
        collectEffects(viewModel)
        whenever(createSessionUseCase.invoke(any())).thenReturn(
            CreatePendingScanSessionResult.Success(sessionId = "session-42", pageCount = 2)
        )

        viewModel.startScan()
        viewModel.onScannerResult(ScannerResultFixtures.pdfReady(OperationalUri.from(uri), 2))
        advanceUntilIdle()

        verify(createSessionUseCase).invoke(
            check<CommitScannedDocumentRequest> { request ->
                assertEquals("Scan", request.requestedName)
                assertEquals("Scan.pdf", request.fallbackFileName)
                assertEquals(2, request.reportedPageCount)
                assertEquals("scan", request.sourceType)
                assertEquals(false, request.requiresSignature)
            }
        )
    }

    private fun runViewModelTest(block: suspend TestScope.() -> Unit) =
        runTest(dispatcher, testBody = block)

    private fun TestScope.collectEffects(viewModel: ScanViewModel): MutableList<ScanUiEffect> {
        val effects = mutableListOf<ScanUiEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiEffects.toList(effects)
        }
        return effects
    }

    private fun createViewModel(): ScanViewModel =
        ScanViewModel(
            pdfFileManager = pdfFileManager,
            createPendingScanSessionUseCase = createSessionUseCase,
            proAccessManager = proAccessManager,
            checkDocumentCreationCapacity = CheckDocumentCreationCapacityUseCase(
                documentsRepository = documentsRepository,
                proAccessManager = proAccessManager
            ),
            analytics = analytics,
            scannerOutputCleaner = RecordingScannerOutputCleaner()
        )
}
