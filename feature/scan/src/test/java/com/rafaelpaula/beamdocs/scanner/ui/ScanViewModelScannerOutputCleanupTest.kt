package com.rafaelpaula.beamdocs.scanner.ui

import android.net.Uri
import com.rafaelpaula.beamdocs.core.analytics.AnalyticsTracker
import com.rafaelpaula.beamdocs.core.billing.ProAccessManager
import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.documents.domain.usecase.CheckDocumentCreationCapacityUseCase
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOutput
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOutputCleaner
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOutputCleanup
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerResultFixtures
import com.rafaelpaula.beamdocs.scanner.usecase.CreatePendingScanSessionResult
import com.rafaelpaula.beamdocs.scanner.usecase.CreatePendingScanSessionUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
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
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/**
 * SEC2i: the ML Kit scanner's plaintext PDF goes only after the review session committed its own
 * copy, only for a scan (never a SAF import), and a failed cleanup never changes the import result.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ScanViewModelScannerOutputCleanupTest {
    private val dispatcher = StandardTestDispatcher()
    private val events = mutableListOf<String>()
    private val cleaner = RecordingScannerOutputCleaner(events)
    private lateinit var createSessionUseCase: CreatePendingScanSessionUseCase
    private lateinit var analytics: AnalyticsTracker
    private lateinit var proAccessManager: ProAccessManager
    private lateinit var documents: DocumentQueries
    private lateinit var pdfFileManager: PdfFileManager

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        createSessionUseCase = mock()
        analytics = mock()
        proAccessManager = mock { on { isProUnlockedFlow }.thenReturn(MutableStateFlow(false)) }
        documents = mock { on { getDocumentCount() }.thenReturn(MutableStateFlow(0)) }
        pdfFileManager = mock { on { generateFileName(false) }.thenReturn("Scan.pdf") }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `scan success discards exactly this result's output after the session committed`() = runViewModelTest {
        commitAnswers(CreatePendingScanSessionResult.Success(sessionId = "session-1", pageCount = 1))
        val result = ScannerResultFixtures.pdfReady(OperationalUri.from(mock<Uri>()), 1)
        val viewModel = createViewModel()

        viewModel.startScan()
        advanceUntilIdle()
        viewModel.onScannerResult(result)
        advanceUntilIdle()

        assertEquals(listOf("commit", "discard"), events)
        assertSame(result.uri, cleaner.discarded.single().uri)
        assertEquals(ScanUiState.ReviewSessionReady("session-1"), viewModel.uiState.value)
    }

    @Test
    fun `scan import failure keeps the scanner output`() = runViewModelTest {
        commitAnswers(CreatePendingScanSessionResult.Failure(ScanError.SaveFailed, "save_io_error"))
        val viewModel = createViewModel()

        viewModel.startScan()
        advanceUntilIdle()
        viewModel.onScannerResult(ScannerResultFixtures.pdfReady(OperationalUri.from(mock<Uri>()), 1))
        advanceUntilIdle()

        assertEquals(listOf("commit"), events)
        assertTrue(cleaner.discarded.isEmpty())
        assertEquals(ScanUiState.Error(ScanError.SaveFailed), viewModel.uiState.value)
    }

    @Test
    fun `failed cleanup after a successful import leaves the import successful`() = runViewModelTest {
        cleaner.outcome = ScannerOutputCleanup.FAILED
        commitAnswers(CreatePendingScanSessionResult.Success(sessionId = "session-2", pageCount = 3))
        val viewModel = createViewModel()

        viewModel.startScan()
        advanceUntilIdle()
        viewModel.onScannerResult(ScannerResultFixtures.pdfReady(OperationalUri.from(mock<Uri>()), 3))
        advanceUntilIdle()

        assertEquals(1, cleaner.discarded.size)
        assertEquals(ScanUiState.ReviewSessionReady("session-2"), viewModel.uiState.value)
        verify(analytics).trackPdfSaved(any(), eq(3))
        verify(analytics, never()).trackPdfSaveFailed(any(), any())
    }

    @Test
    fun `a SAF import is never discarded`() = runViewModelTest {
        commitAnswers(CreatePendingScanSessionResult.Success(sessionId = "session-3", pageCount = 1))
        val viewModel = createViewModel()

        viewModel.importPdf(OperationalUri.from(mock<Uri>()))
        advanceUntilIdle()

        assertEquals(listOf("commit"), events)
        assertTrue(cleaner.discarded.isEmpty())
        assertEquals(ScanUiState.ImportReviewSessionReady("session-3"), viewModel.uiState.value)
    }

    private suspend fun commitAnswers(result: CreatePendingScanSessionResult) {
        whenever(createSessionUseCase.invoke(any())).thenAnswer {
            events += "commit"
            result
        }
    }

    private fun runViewModelTest(block: suspend TestScope.() -> Unit) = runTest(dispatcher, testBody = block)

    private fun createViewModel(): ScanViewModel =
        ScanViewModel(
            pdfFileManager = pdfFileManager,
            createPendingScanSessionUseCase = createSessionUseCase,
            proAccessManager = proAccessManager,
            checkDocumentCreationCapacity = CheckDocumentCreationCapacityUseCase(
                documentsRepository = documents,
                proAccessManager = proAccessManager
            ),
            analytics = analytics,
            scannerOutputCleaner = cleaner
        )
}

/** Records each discard; [events] lets a test see it relative to other calls. */
internal class RecordingScannerOutputCleaner(
    private val events: MutableList<String> = mutableListOf()
) : ScannerOutputCleaner {
    val discarded = mutableListOf<ScannerOutput>()
    var outcome: ScannerOutputCleanup = ScannerOutputCleanup.REMOVED

    override suspend fun discard(output: ScannerOutput): ScannerOutputCleanup {
        events += "discard"
        discarded += output
        return outcome
    }
}
