package com.rafaelpaula.beamdocs.scanner.ui

import android.app.Activity
import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.rafaelpaula.beamdocs.core.analytics.AnalyticsTracker
import com.rafaelpaula.beamdocs.core.billing.FeatureManager
import com.rafaelpaula.beamdocs.core.billing.ProAccessManager
import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.preferences.ScanPageQuota
import com.rafaelpaula.beamdocs.core.preferences.DocumentSettingsRepository
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.scanner.cleanup.PdfScanEnhancer
import com.rafaelpaula.beamdocs.scanner.cleanup.ScanCleanupReason
import com.rafaelpaula.beamdocs.scanner.cleanup.ScanCleanupResult
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerClient
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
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
    private lateinit var documentStore: SecureDocumentStore
    private lateinit var pdfScanEnhancer: PdfScanEnhancer
    private lateinit var repository: DocumentsRepository
    private lateinit var settingsRepository: DocumentSettingsRepository
    private lateinit var proAccessManager: ProAccessManager
    private lateinit var featureManager: FeatureManager
    private lateinit var ocrScheduler: OcrScheduler
    private lateinit var analytics: AnalyticsTracker
    private lateinit var errorTracker: ErrorTracker
    private lateinit var context: Context
    private lateinit var contentResolver: ContentResolver
    private lateinit var activity: Activity
    private lateinit var launcher: ActivityResultLauncher<IntentSenderRequest>
    private lateinit var proFlow: MutableStateFlow<Boolean>
    private lateinit var quotaFlow: MutableStateFlow<ScanPageQuota>

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        scannerClient = mock()
        pdfFileManager = mock()
        documentStore = mock()
        pdfScanEnhancer = mock()
        repository = mock()
        proFlow = MutableStateFlow(false)
        quotaFlow = MutableStateFlow(ScanPageQuota(usedPages = 0))
        settingsRepository = mock {
            on { scanPageQuotaFlow }.thenReturn(quotaFlow)
        }
        proAccessManager = mock {
            on { isProUnlockedFlow }.thenReturn(proFlow)
        }
        featureManager = mock()
        ocrScheduler = mock()
        analytics = mock()
        errorTracker = mock()
        context = mock()
        contentResolver = mock()
        whenever(context.contentResolver).thenReturn(contentResolver)
        activity = mock()
        launcher = mock()
        whenever(featureManager.getScanPageLimitPerSession(any(), any())).thenReturn(1)
        whenever(documentStore.securePdf(any())).thenAnswer { invocation ->
            invocation.arguments[0] as String
        }
        runBlocking {
            whenever(pdfScanEnhancer.enhanceScannedPdf(any())).thenReturn(
                ScanCleanupResult.Skipped(ScanCleanupReason.BitmapTooLarge)
            )
        }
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
        whenever(pdfFileManager.generateFileName(false)).thenReturn("Scan.pdf")
        whenever(documentStore.savePdf(any(), org.mockito.kotlin.eq("Scan.pdf"))).thenAnswer {
            viewModel.startScan(activity, launcher)
            "saved.pdf"
        }
        whenever(documentStore.validatePdf("saved.pdf")).thenReturn(PdfValidationResult.Valid(pageCount = 1, sizeBytes = 10))
        whenever(documentStore.generateThumbnail("saved.pdf")).thenReturn(null)
        whenever(repository.saveDocument(any(), any(), anyOrNull(), any(), any(), any(), any())).thenReturn(42L)
        viewModel = createViewModel()

        viewModel.startScan(activity, launcher)
        viewModel.handleScanResult(Activity.RESULT_OK, null)
        advanceUntilIdle()

        verify(scannerClient, times(1)).startScan(any(), any(), any(), any())
        verify(analytics, times(1)).trackScanStarted(any())
        assertEquals(ScanUiState.Success(42L), viewModel.uiState.value)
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
        whenever(pdfFileManager.generateFileName(false)).thenReturn("Scan.pdf")
        whenever(documentStore.savePdf(any(), org.mockito.kotlin.eq("Scan.pdf"))).thenReturn(null)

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
        whenever(pdfFileManager.generateFileName(false)).thenReturn("Scan.pdf")
        whenever(documentStore.savePdf(any(), org.mockito.kotlin.eq("Scan.pdf"))).thenReturn("saved.pdf")
        whenever(documentStore.validatePdf("saved.pdf")).thenReturn(PdfValidationResult.Valid(pageCount = 1, sizeBytes = 10))
        whenever(documentStore.generateThumbnail("saved.pdf")).thenReturn(null)
        whenever(repository.saveDocument(any(), any(), anyOrNull(), any(), any(), any(), any())).thenReturn(42L)

        viewModel.startScan(activity, launcher)
        viewModel.handleScanResult(Activity.RESULT_OK, null)
        advanceUntilIdle()
        viewModel.startScan(activity, launcher)

        verify(scannerClient, times(2)).startScan(any(), any(), any(), any())
        assertEquals(ScanUiState.Scanning, viewModel.uiState.value)
    }

    @Test
    fun `cancel does not create pending document or show error`() = runViewModelTest {
        val viewModel = createViewModel()
        whenever(scannerClient.parseResult(any(), anyOrNull())).thenReturn(ScannerResult.Cancelled)

        viewModel.startScan(activity, launcher)
        viewModel.handleScanResult(Activity.RESULT_CANCELED, null)
        advanceUntilIdle()

        verify(repository, never()).saveDocument(any(), any(), anyOrNull(), any(), any(), any(), any())
        assertEquals(ScanUiState.Cancelled, viewModel.uiState.value)
    }

    @Test
    fun `scan source uses enhanced pdf path for validation thumbnail and repository`() = runViewModelTest {
        val uri = mock<Uri>()
        val viewModel = createViewModel()
        whenever(scannerClient.parseResult(any(), anyOrNull())).thenReturn(ScannerResult.PdfReady(uri, 1))
        whenever(pdfFileManager.generateFileName(false)).thenReturn("Scan.pdf")
        whenever(documentStore.savePdf(any(), org.mockito.kotlin.eq("Scan.pdf"))).thenReturn("saved.pdf")
        whenever(pdfScanEnhancer.enhanceScannedPdf("saved.pdf")).thenReturn(
            ScanCleanupResult.Enhanced("cleaned.pdf")
        )
        whenever(documentStore.validatePdf("cleaned.pdf")).thenReturn(PdfValidationResult.Valid(pageCount = 1, sizeBytes = 10))
        whenever(documentStore.generateThumbnail("cleaned.pdf")).thenReturn("cleaned.jpg")
        whenever(repository.saveDocument(any(), any(), anyOrNull(), any(), any(), any(), any())).thenReturn(42L)

        viewModel.startScan(activity, launcher)
        viewModel.handleScanResult(Activity.RESULT_OK, null)
        advanceUntilIdle()

        verify(documentStore).validatePdf("cleaned.pdf")
        verify(documentStore).generateThumbnail("cleaned.pdf")
        verify(repository).saveDocument(
            fileName = "Scan.pdf",
            fileUri = "cleaned.pdf",
            thumbnailUri = "cleaned.jpg",
            pageCount = 1,
            requiresSignature = false,
            sourceType = "scan",
            isPending = true
        )
    }

    @Test
    fun `scan source uses original pdf path when cleanup is skipped`() = runViewModelTest {
        val uri = mock<Uri>()
        val viewModel = createViewModel()
        whenever(scannerClient.parseResult(any(), anyOrNull())).thenReturn(ScannerResult.PdfReady(uri, 1))
        whenever(pdfFileManager.generateFileName(false)).thenReturn("Scan.pdf")
        whenever(documentStore.savePdf(any(), org.mockito.kotlin.eq("Scan.pdf"))).thenReturn("saved.pdf")
        whenever(pdfScanEnhancer.enhanceScannedPdf("saved.pdf")).thenReturn(
            ScanCleanupResult.Skipped(ScanCleanupReason.QualityGuardFailed)
        )
        whenever(documentStore.validatePdf("saved.pdf")).thenReturn(PdfValidationResult.Valid(pageCount = 1, sizeBytes = 10))
        whenever(documentStore.generateThumbnail("saved.pdf")).thenReturn(null)
        whenever(repository.saveDocument(any(), any(), anyOrNull(), any(), any(), any(), any())).thenReturn(42L)

        viewModel.startScan(activity, launcher)
        viewModel.handleScanResult(Activity.RESULT_OK, null)
        advanceUntilIdle()

        assertEquals(ScanUiState.Success(42L), viewModel.uiState.value)
        verify(repository).saveDocument(
            fileName = "Scan.pdf",
            fileUri = "saved.pdf",
            thumbnailUri = null,
            pageCount = 1,
            requiresSignature = false,
            sourceType = "scan",
            isPending = true
        )
    }

    @Test
    fun `scan source uses original pdf path when cleanup fails`() = runViewModelTest {
        val uri = mock<Uri>()
        val viewModel = createViewModel()
        whenever(scannerClient.parseResult(any(), anyOrNull())).thenReturn(ScannerResult.PdfReady(uri, 1))
        whenever(pdfFileManager.generateFileName(false)).thenReturn("Scan.pdf")
        whenever(documentStore.savePdf(any(), org.mockito.kotlin.eq("Scan.pdf"))).thenReturn("saved.pdf")
        whenever(pdfScanEnhancer.enhanceScannedPdf("saved.pdf")).thenReturn(
            ScanCleanupResult.Failed(ScanCleanupReason.WriteFailed)
        )
        whenever(documentStore.validatePdf("saved.pdf")).thenReturn(PdfValidationResult.Valid(pageCount = 1, sizeBytes = 10))
        whenever(documentStore.generateThumbnail("saved.pdf")).thenReturn(null)
        whenever(repository.saveDocument(any(), any(), anyOrNull(), any(), any(), any(), any())).thenReturn(42L)

        viewModel.startScan(activity, launcher)
        viewModel.handleScanResult(Activity.RESULT_OK, null)
        advanceUntilIdle()

        assertEquals(ScanUiState.Success(42L), viewModel.uiState.value)
        verify(repository).saveDocument(
            fileName = "Scan.pdf",
            fileUri = "saved.pdf",
            thumbnailUri = null,
            pageCount = 1,
            requiresSignature = false,
            sourceType = "scan",
            isPending = true
        )
    }

    @Test
    fun `import source skips enhancer and uses original saved pdf path`() = runViewModelTest {
        val uri = mock<Uri>()
        val viewModel = createViewModel()
        whenever(contentResolver.getType(uri)).thenReturn("application/pdf")
        whenever(pdfFileManager.generateFileName(false)).thenReturn("Import.pdf")
        whenever(documentStore.savePdf(any(), org.mockito.kotlin.eq("Import.pdf"))).thenReturn("import.pdf")
        whenever(documentStore.validatePdf("import.pdf")).thenReturn(PdfValidationResult.Valid(pageCount = 1, sizeBytes = 10))
        whenever(documentStore.generateThumbnail("import.pdf")).thenReturn(null)
        whenever(repository.saveDocument(any(), any(), anyOrNull(), any(), any(), any(), any())).thenReturn(42L)

        viewModel.importPdf(OperationalUri.from(uri))
        advanceUntilIdle()

        verify(pdfScanEnhancer, never()).enhanceScannedPdf(any())
        verify(repository).saveDocument(
            fileName = "Import.pdf",
            fileUri = "import.pdf",
            thumbnailUri = null,
            pageCount = 1,
            requiresSignature = false,
            sourceType = "import",
            isPending = true
        )
    }

    private fun runViewModelTest(block: suspend kotlinx.coroutines.test.TestScope.() -> Unit) =
        runTest(dispatcher, testBody = block)

    private fun createViewModel(): ScanViewModel =
        ScanViewModel(
            scannerClient = scannerClient,
            pdfFileManager = pdfFileManager,
            documentStore = documentStore,
            pdfScanEnhancer = pdfScanEnhancer,
            repository = repository,
            settingsRepository = settingsRepository,
            proAccessManager = proAccessManager,
            featureManager = featureManager,
            ocrScheduler = ocrScheduler,
            analytics = analytics,
            errorTracker = errorTracker,
            privacyLogger = PrivacyLogger(),
            context = context
        )
}
