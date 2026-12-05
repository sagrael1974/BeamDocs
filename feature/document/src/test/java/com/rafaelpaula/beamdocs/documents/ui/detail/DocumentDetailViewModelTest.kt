package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.documents.domain.repository.CommittedPageLayout
import com.rafaelpaula.beamdocs.documents.domain.repository.CommittedPageLayoutQuery
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCommands
import com.rafaelpaula.beamdocs.documents.domain.model.LatestScanSummary
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import kotlin.coroutines.cancellation.CancellationException
import timber.log.Timber
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentOcrState
import com.rafaelpaula.beamdocs.documents.domain.repository.OcrRequestState
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfAccess
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfPurpose
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingDocuments
import com.rafaelpaula.beamdocs.documents.domain.repository.SelectedDocumentPdf
import kotlinx.coroutines.flow.map
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentDeletion

import com.rafaelpaula.beamdocs.documents.domain.naming.SuggestedNameBasis
import com.rafaelpaula.beamdocs.core.analytics.AnalyticsTracker
import com.rafaelpaula.beamdocs.core.billing.ProAccessManager
import com.rafaelpaula.beamdocs.documents.domain.usecase.CheckDocumentCreationCapacityUseCase
import com.rafaelpaula.beamdocs.core.billing.ProUpgradeResult
import com.rafaelpaula.beamdocs.core.billing.ProUpgradeSource
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.SecureTextArtifactKind
import com.rafaelpaula.beamdocs.core.preferences.DocumentSettingsRepository
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.domain.intelligence.CorrectionMemorySignalFingerprint
import com.rafaelpaula.beamdocs.documents.domain.intelligence.CorrectionMemoryTypeBoost
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentDueDateCandidateDetector
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.OcrTextEntityReader
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowEvent
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsRecorder
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderConfidenceBand
import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionResult
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionStatus
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognizer
import com.rafaelpaula.beamdocs.documents.domain.reminders.DeleteDocumentReminderUseCase
import com.rafaelpaula.beamdocs.documents.domain.reminders.ReminderScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.A4CopyOutcome
import com.rafaelpaula.beamdocs.documents.domain.repository.A4CopyRejection
import com.rafaelpaula.beamdocs.folders.domain.repository.CorrectionMemoryFolderSuggestion
import com.rafaelpaula.beamdocs.folders.domain.repository.CorrectionMemoryRepository
import com.rafaelpaula.beamdocs.folders.domain.repository.CorrectionMemoryTitleSignal
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentA4CopyWriter
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationLimit
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRemindersRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.DeleteDocumentUseCase
import com.rafaelpaula.beamdocs.documents.domain.usecase.EnqueueDocumentOcrUseCase
import com.rafaelpaula.beamdocs.folders.domain.repository.FoldersRepository
import com.rafaelpaula.beamdocs.folders.domain.usecase.RecordFolderLearningUseCase
import com.rafaelpaula.beamdocs.folders.domain.usecase.ResolveTargetFolderUseCase
import com.rafaelpaula.beamdocs.folders.domain.usecase.SavePostScanReviewUseCase
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrArtifactWrite
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderNotificationState
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailEvent
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.contract.PreSaveHeaderRecognitionSeed
import com.rafaelpaula.beamdocs.documents.ui.contract.PreSaveHeaderRecognitionSource
import com.rafaelpaula.beamdocs.documents.ui.contract.SmartOutcome
import com.rafaelpaula.beamdocs.documents.ui.contract.SmartPolicyReason
import com.rafaelpaula.beamdocs.documents.ui.contract.SmartSuggestionFingerprint
import com.rafaelpaula.beamdocs.documents.ui.contract.SmartSuggestionUiInput
import com.rafaelpaula.beamdocs.documents.ui.contract.SmartSuggestionUiPolicy
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock

@OptIn(ExperimentalCoroutinesApi::class)
class DocumentDetailViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `duplicate post scan save is ignored while first save is in flight`() = runTest(dispatcher) {
        val document = DocumentItem(
            id = 7L,
            fileName = "Scan.pdf",
            fileUri = "secure/scan.bdpdf",
            thumbnailUri = "secure/scan.bdthumb",
            createdAt = 1L,
            pageCount = 3,
            sourceType = SOURCE_TYPE_SCAN,
            isPending = true
        )
        val documentsRepository = FakeDocumentsRepository(document)
        val settingsRepository = FakeDocumentSettingsRepository()
        val ocrScheduler = FakeOcrScheduler()
        val viewModel = createViewModel(
            documentsRepository = documentsRepository,
            settingsRepository = settingsRepository,
            ocrScheduler = ocrScheduler
        )

        viewModel.loadDocument(7L)
        runCurrent()

        val action = DocumentDetailAction.SavePostScanReview(
            name = "Scan",
            folderId = null,
            requiresSignature = false
        )
        viewModel.onAction(action)
        runCurrent()
        viewModel.onAction(action)
        runCurrent()

        assertEquals(1, documentsRepository.commitPendingDocumentCalls)
        assertEquals(0, settingsRepository.incrementScanCountCalls)

        documentsRepository.allowCommit.complete(Unit)
        runCurrent()

        assertEquals(1, documentsRepository.commitPendingDocumentCalls)
        assertEquals(1, settingsRepository.incrementScanCountCalls)
        assertEquals(listOf(OcrStatus.PENDING), documentsRepository.ocrStatuses)
        assertEquals(listOf(7L), ocrScheduler.enqueuedDocumentIds)
        assertEquals(DocumentDetailEvent.PostScanReviewSaved, viewModel.events.first())
    }

    @Test
    fun `sharing the original reads its own purpose once and ordinary share keeps the current file`() = runTest(dispatcher) {
        val purposes = mutableListOf<DocumentPdfPurpose>()
        val viewModel = createViewModel(
            documentsRepository = FakeDocumentsRepository(editedDocument()),
            settingsRepository = FakeDocumentSettingsRepository(),
            pdfPathFor = { _, purpose -> purposes += purpose; "secure/original.bdpdf" }
        )
        viewModel.loadDocument(7L)
        runCurrent()
        val loaded = (viewModel.uiState.value as DocumentDetailUiState.Success).document
        assertTrue(loaded.hasOriginal)

        viewModel.onAction(DocumentDetailAction.ShareOriginalClick)
        runCurrent()
        val shared = viewModel.events.first() as DocumentDetailEvent.ShareDocument
        assertEquals("secure/original.bdpdf", shared.uiModel.pdfPath)
        assertEquals(listOf(DocumentPdfPurpose.ORIGINAL_SHARE), purposes)

        // The original's path lived in that one event only.
        assertEquals("secure/current.bdpdf", (viewModel.uiState.value as DocumentDetailUiState.Success).document.pdfPath)
        viewModel.onAction(DocumentDetailAction.ShareClick)
        runCurrent()
        assertEquals("secure/current.bdpdf", (viewModel.events.first() as DocumentDetailEvent.ShareDocument).uiModel.pdfPath)
        assertEquals(listOf(DocumentPdfPurpose.ORIGINAL_SHARE), purposes)
    }

    @Test
    fun `an original that cannot be read is reported instead of sharing the current file`() = runTest(dispatcher) {
        val viewModel = createViewModel(
            documentsRepository = FakeDocumentsRepository(editedDocument()),
            settingsRepository = FakeDocumentSettingsRepository()
        )
        viewModel.loadDocument(7L)
        runCurrent()

        viewModel.onAction(DocumentDetailAction.ShareOriginalClick)
        runCurrent()

        assertEquals(
            DocumentDetailEvent.ShowError(com.rafaelpaula.beamdocs.core.ui.R.string.error_file_missing),
            viewModel.events.first()
        )
    }

    @Test
    fun `a document never saved by Fill and sign offers no original`() = runTest(dispatcher) {
        val viewModel = createViewModel(
            documentsRepository = FakeDocumentsRepository(editedDocument().copy(revision = 0)),
            settingsRepository = FakeDocumentSettingsRepository()
        )
        viewModel.loadDocument(7L)
        runCurrent()

        assertFalse((viewModel.uiState.value as DocumentDetailUiState.Success).document.hasOriginal)
    }

    private fun editedDocument() = DocumentItem(
        id = 7L,
        fileName = "Form.pdf",
        thumbnailUri = null,
        createdAt = 1L,
        pageCount = 1,
        pdfPath = "secure/current.bdpdf",
        revision = 2
    )

    @Test
    fun `unavailable document emitted by repository renders file not found`() = runTest(dispatcher) {
        val document = DocumentItem(
            id = 7L,
            fileName = "Missing.pdf",
            fileUri = "secure/missing.bdpdf",
            thumbnailUri = null,
            createdAt = 1L,
            pageCount = 1,
            isFileAvailable = false
        )
        val viewModel = createViewModel(
            documentsRepository = FakeDocumentsRepository(document),
            settingsRepository = FakeDocumentSettingsRepository()
        )

        viewModel.loadDocument(7L)
        runCurrent()

        assertEquals(DocumentDetailUiState.FileNotFound, viewModel.uiState.value)
    }

    // Detail deleting its own document: BeamDocs_App_Flow.md -> Document Detail, invariants I1-I6.

    @Test
    fun `own delete keeps the document and drops every action while the row is gone before the result`() = runTest(dispatcher) {
        val h = deleteHarness()
        val tail = CompletableDeferred<Unit>()
        h.repository.holdTail = tail

        h.viewModel.onAction(DocumentDetailAction.DeleteClick)
        runCurrent()

        assertDeletingDocument("row gone before the delete result", h.viewModel.uiState.value)
        h.viewModel.onAction(DocumentDetailAction.ShareClick)
        h.viewModel.onAction(DocumentDetailAction.RenameConfirm("Synthetic other"))
        h.viewModel.onAction(DocumentDetailAction.BackClick)
        h.viewModel.onAction(DocumentDetailAction.DeleteClick)
        runCurrent()
        assertEquals("events while deleting", emptyList<DocumentDetailEvent>(), h.events)
        assertEquals("renames while deleting", emptyList<RenameCall>(), h.repository.renameCalls)
        assertEquals("delete calls while deleting", listOf(7L), h.repository.deleteCalls)

        tail.complete(Unit)
        runCurrent()

        assertEquals("events after the delete", listOf(DocumentDetailEvent.NavigateBack), h.events)
        assertEquals("delete calls", listOf(7L), h.repository.deleteCalls)
        assertNoFileNotFound(h.states)
    }

    @Test
    fun `own delete keeps the document when the row is gone only after NavigateBack`() = runTest(dispatcher) {
        val h = deleteHarness()
        val rowGone = CompletableDeferred<Unit>()
        h.repository.rowGoneGate = rowGone

        h.viewModel.onAction(DocumentDetailAction.DeleteClick)
        runCurrent()
        assertEquals("events after the delete", listOf(DocumentDetailEvent.NavigateBack), h.events)

        rowGone.complete(Unit)
        runCurrent()
        h.viewModel.onAction(DocumentDetailAction.DeleteClick)
        runCurrent()

        assertDeletingDocument("row gone after NavigateBack", h.viewModel.uiState.value)
        assertEquals("delete calls", listOf(7L), h.repository.deleteCalls)
        assertEquals("events", listOf(DocumentDetailEvent.NavigateBack), h.events)
        assertNoFileNotFound(h.states)
    }

    @Test
    fun `failed own delete reports once, stays and accepts actions again`() = runTest(dispatcher) {
        val h = deleteHarness()
        h.repository.failBeforeCommit = IllegalStateException("synthetic delete failure")

        h.viewModel.onAction(DocumentDetailAction.DeleteClick)
        runCurrent()

        assertEquals("events", listOf(DeleteFailed), h.events)
        assertIdleDocument("after a delete that failed before the row commit", 7L, h.viewModel.uiState.value)
        h.viewModel.onAction(DocumentDetailAction.ShareClick)
        runCurrent()
        assertTrue("share after a failed delete: ${h.events}", h.events.last() is DocumentDetailEvent.ShareDocument)

        h.repository.liveRow(7L).value = null
        runCurrent()
        assertEquals(DocumentDetailUiState.FileNotFound, h.viewModel.uiState.value)
    }

    @Test
    fun `own delete failing after the row is gone reports once and shows file not found`() = runTest(dispatcher) {
        val h = deleteHarness()
        h.repository.failAfterCommit = IllegalStateException("synthetic tail failure")

        h.viewModel.onAction(DocumentDetailAction.DeleteClick)
        runCurrent()

        assertEquals("events", listOf(DeleteFailed), h.events)
        assertEquals(DocumentDetailUiState.FileNotFound, h.viewModel.uiState.value)
    }

    @Test
    fun `failed own delete follows the newest document state, not an earlier missing row`() = runTest(dispatcher) {
        val h = deleteHarness()
        val commit = CompletableDeferred<Unit>()
        h.repository.holdBeforeCommit = commit
        h.viewModel.onAction(DocumentDetailAction.DeleteClick)
        runCurrent()
        h.repository.liveRow(7L).value = null
        runCurrent()
        h.repository.liveRow(7L).value = deletableDocument(7L)
        runCurrent()

        h.repository.failBeforeCommit = IllegalStateException("synthetic delete failure")
        commit.complete(Unit)
        runCurrent()

        assertIdleDocument("after a failed delete whose row came back", 7L, h.viewModel.uiState.value)
        assertEquals("events", listOf(DeleteFailed), h.events)
    }

    @Test
    fun `a finished delete of a document no longer observed neither leaves nor blocks the other document`() =
        assertOtherDocumentIgnoresTheFirstDelete(fails = false)

    @Test
    fun `a failed delete of a document no longer observed neither reports nor blocks the other document`() =
        assertOtherDocumentIgnoresTheFirstDelete(fails = true)

    private fun assertOtherDocumentIgnoresTheFirstDelete(fails: Boolean) = runTest(dispatcher) {
        val h = deleteHarness(ids = listOf(7L, 8L))
        val commit = CompletableDeferred<Unit>()
        h.repository.holdBeforeCommit = commit
        h.viewModel.onAction(DocumentDetailAction.DeleteClick)
        runCurrent()
        h.viewModel.loadDocument(8L)
        runCurrent()

        if (fails) h.repository.failBeforeCommit = IllegalStateException("synthetic delete failure")
        commit.complete(Unit)
        runCurrent()

        assertIdleDocument("the other document after the first delete ended", 8L, h.viewModel.uiState.value)
        assertEquals("events from the first delete", emptyList<DocumentDetailEvent>(), h.events)
        h.viewModel.onAction(DocumentDetailAction.ShareClick)
        runCurrent()
        assertEquals(8L, (h.events.single() as DocumentDetailEvent.ShareDocument).uiModel.id)
    }

    @Test
    fun `a finished delete of a document no longer observed keeps the delete of the shown document`() = runTest(dispatcher) {
        val h = deleteHarness(ids = listOf(7L, 8L))
        val commitFirst = CompletableDeferred<Unit>()
        val commitShown = CompletableDeferred<Unit>()
        h.repository.holdBeforeCommitById[7L] = commitFirst
        h.repository.holdBeforeCommitById[8L] = commitShown
        h.viewModel.onAction(DocumentDetailAction.DeleteClick)
        runCurrent()
        h.viewModel.loadDocument(8L)
        runCurrent()
        h.viewModel.onAction(DocumentDetailAction.DeleteClick)
        runCurrent()

        commitFirst.complete(Unit)
        runCurrent()
        assertDeletingDocument("after the first delete finished", h.viewModel.uiState.value, id = 8L)
        h.repository.liveRow(8L).value = null
        runCurrent()
        assertDeletingDocument("shown row gone before its own delete result", h.viewModel.uiState.value, id = 8L)
        h.viewModel.onAction(DocumentDetailAction.ShareClick)
        runCurrent()
        assertEquals("events before the shown delete ended", emptyList<DocumentDetailEvent>(), h.events)

        commitShown.complete(Unit)
        runCurrent()

        assertEquals("delete calls", listOf(7L, 8L), h.repository.deleteCalls)
        assertEquals("events", listOf(DocumentDetailEvent.NavigateBack), h.events)
        assertNoFileNotFound(h.states)
    }

    @Test
    fun `own delete cancelled before the row commit reports nothing and the next instance sees the document`() = runTest(dispatcher) {
        val h = deleteHarness()
        h.repository.holdBeforeCommit = CompletableDeferred()
        h.viewModel.onAction(DocumentDetailAction.DeleteClick)
        runCurrent()

        h.viewModel.viewModelScope.cancel()
        runCurrent()

        assertEquals("events", emptyList<DocumentDetailEvent>(), h.events)
        assertEquals("row", deletableDocument(7L), h.repository.liveRow(7L).value)
        assertFalse("tail started", h.repository.tailFinished)
        assertIdleDocument("next instance", 7L, nextInstanceState(h.repository))
    }

    @Test
    fun `own delete cancelled during the file tail finishes the tail, reports nothing and the next instance sees file not found`() = runTest(dispatcher) {
        val h = deleteHarness()
        val tail = CompletableDeferred<Unit>()
        h.repository.holdTail = tail
        h.viewModel.onAction(DocumentDetailAction.DeleteClick)
        runCurrent()

        h.viewModel.viewModelScope.cancel()
        runCurrent()
        assertFalse("tail finished before its release", h.repository.tailFinished)
        tail.complete(Unit)
        runCurrent()

        assertTrue("tail finished", h.repository.tailFinished)
        assertEquals("events", emptyList<DocumentDetailEvent>(), h.events)
        assertEquals(DocumentDetailUiState.FileNotFound, nextInstanceState(h.repository))
    }

    @Test
    fun `a row missing on entry shows file not found and the orphan delete removes the opened id`() = runTest(dispatcher) {
        val h = deleteHarness(missing = true)
        assertEquals(DocumentDetailUiState.FileNotFound, h.viewModel.uiState.value)

        h.viewModel.onAction(DocumentDetailAction.DeleteOrphanClick)
        runCurrent()

        assertEquals("delete calls", listOf(7L), h.repository.deleteCalls)
        assertEquals("events", listOf(DocumentDetailEvent.NavigateBack), h.events)
    }

    @Test
    fun `a row gone without a local delete shows file not found and the orphan delete removes the opened id`() = runTest(dispatcher) {
        val h = deleteHarness()
        h.repository.liveRow(7L).value = null
        runCurrent()
        assertEquals(DocumentDetailUiState.FileNotFound, h.viewModel.uiState.value)

        h.viewModel.onAction(DocumentDetailAction.DeleteOrphanClick)
        runCurrent()

        assertEquals("delete calls", listOf(7L), h.repository.deleteCalls)
        assertEquals("events", listOf(DocumentDetailEvent.NavigateBack), h.events)
    }

    private class DeleteHarness(
        val viewModel: DocumentDetailViewModel,
        val repository: FakeDocumentsRepository,
        val states: List<DocumentDetailUiState>,
        val events: List<DocumentDetailEvent>
    )

    private fun TestScope.deleteHarness(ids: List<Long> = listOf(7L), missing: Boolean = false): DeleteHarness {
        val repository = FakeDocumentsRepository(deletableDocument(ids.first()))
        repository.liveRows = ids.associateWith { id ->
            MutableStateFlow(deletableDocument(id).takeUnless { missing })
        }
        val viewModel = createViewModel(repository, FakeDocumentSettingsRepository())
        val states = mutableListOf<DocumentDetailUiState>()
        val events = mutableListOf<DocumentDetailEvent>()
        backgroundScope.launch(dispatcher) { viewModel.uiState.collect { states += it } }
        backgroundScope.launch(dispatcher) { viewModel.events.collect { events += it } }
        viewModel.loadDocument(ids.first())
        runCurrent()
        return DeleteHarness(viewModel, repository, states, events)
    }

    private fun TestScope.nextInstanceState(repository: FakeDocumentsRepository): DocumentDetailUiState {
        val next = createViewModel(repository, FakeDocumentSettingsRepository())
        next.loadDocument(7L)
        runCurrent()
        return next.uiState.value
    }

    private fun deletableDocument(id: Long) = DocumentItem(
        id = id,
        fileName = "Synthetic $id.pdf",
        thumbnailUri = null,
        createdAt = 1L,
        pageCount = 1,
        pdfPath = "secure/synthetic-$id.bdpdf"
    )

    private fun assertDeletingDocument(situation: String, state: DocumentDetailUiState, id: Long = 7L) {
        assertTrue(
            "$situation: Detail must keep document $id with the deleting flag, was $state",
            state is DocumentDetailUiState.Success && state.document.id == id && state.isDeleting
        )
    }

    private fun assertIdleDocument(situation: String, id: Long, state: DocumentDetailUiState) {
        assertTrue(
            "$situation: Detail must show document $id without the deleting flag, was $state",
            state is DocumentDetailUiState.Success && state.document.id == id && !state.isDeleting
        )
    }

    private fun assertNoFileNotFound(states: List<DocumentDetailUiState>) {
        assertFalse(
            "FileNotFound published during an own delete: ${states.map { it::class.simpleName }}",
            DocumentDetailUiState.FileNotFound in states
        )
    }

    @Test
    fun `post scan save does not wait for pre save header recognition`() = runTest(dispatcher) {
        val document = DocumentItem(
            id = 7L,
            fileName = "Scan.pdf",
            fileUri = "secure/scan.bdpdf",
            pdfPath = "secure/scan.bdpdf",
            pdfRef = PENDING_PDF_REF,
            thumbnailUri = "secure/scan.bdthumb",
            createdAt = 1L,
            pageCount = 1,
            sourceType = SOURCE_TYPE_SCAN,
            isPending = true
        )
        val documentsRepository = FakeDocumentsRepository(document)
        val settingsRepository = FakeDocumentSettingsRepository()
        val recognitionUseCase = BlockingPreSaveHeaderRecognizer()
        val viewModel = createViewModel(
            documentsRepository = documentsRepository,
            settingsRepository = settingsRepository,
            preSaveHeaderRecognizer = recognitionUseCase
        )

        viewModel.loadDocument(7L)
        runCurrent()
        viewModel.onAction(DocumentDetailAction.StartPreSaveHeaderRecognition)
        runCurrent()

        assertEquals(PreSaveHeaderRecognitionStatus.RUNNING, viewModel.preSaveHeaderRecognition.value.status)
        assertEquals(1, recognitionUseCase.calls)

        viewModel.onAction(
            DocumentDetailAction.SavePostScanReview(
                name = "Scan",
                folderId = null,
                requiresSignature = false
            )
        )
        runCurrent()

        assertEquals(1, documentsRepository.commitPendingDocumentCalls)
    }

    @Test
    fun `post scan save succeeds when delayed learning fails`() = runTest(dispatcher) {
        val document = DocumentItem(
            id = 7L,
            fileName = "Scan.pdf",
            fileUri = "secure/scan.bdpdf",
            thumbnailUri = "secure/scan.bdthumb",
            createdAt = 1L,
            pageCount = 1,
            sourceType = SOURCE_TYPE_SCAN,
            isPending = true
        )
        val documentsRepository = FakeDocumentsRepository(document).also { it.allowCommit.complete(Unit) }
        val viewModel = createViewModel(
            documentsRepository = documentsRepository,
            settingsRepository = FakeDocumentSettingsRepository(),
            correctionMemoryRepository = FakeCorrectionMemoryRepository(throwOnTitleCorrection = true)
        )

        viewModel.loadDocument(7L)
        runCurrent()
        viewModel.onAction(
            DocumentDetailAction.SavePostScanReview(
                name = "Edited scan",
                folderId = null,
                requiresSignature = false,
                nameOutcome = SmartOutcome.CORRECTED
            )
        )
        runCurrent()

        assertEquals(DocumentDetailEvent.PostScanReviewSaved, viewModel.events.first())
    }

    @Test
    fun `pre save header recognition is skipped without an artifact ref`() = runTest(dispatcher) {
        val document = DocumentItem(
            id = 7L,
            fileName = "Scan.pdf",
            fileUri = "pdf:11111111-1111-4111-8111-111111111111",
            pdfPath = null,
            thumbnailUri = "secure/scan.bdthumb",
            createdAt = 1L,
            pageCount = 1,
            sourceType = SOURCE_TYPE_SCAN,
            isPending = true
        )
        val recognitionUseCase = FakePreSaveHeaderRecognizer()
        val viewModel = createViewModel(
            documentsRepository = FakeDocumentsRepository(document),
            settingsRepository = FakeDocumentSettingsRepository(),
            preSaveHeaderRecognizer = recognitionUseCase
        )

        viewModel.loadDocument(7L)
        runCurrent()
        viewModel.onAction(DocumentDetailAction.StartPreSaveHeaderRecognition)
        runCurrent()

        assertEquals(emptyList<ArtifactRef>(), recognitionUseCase.calls)
        assertEquals(PreSaveHeaderRecognitionStatus.IDLE, viewModel.preSaveHeaderRecognition.value.status)
    }

    @Test
    fun `staged pre save header seed applies without opening final pdf`() = runTest(dispatcher) {
        val document = DocumentItem(
            id = 7L,
            fileName = "Scan.pdf",
            fileUri = "secure/scan.bdpdf",
            pdfPath = "secure/scan.bdpdf",
            pdfRef = PENDING_PDF_REF,
            thumbnailUri = "secure/scan.bdthumb",
            createdAt = 1L,
            pageCount = 1,
            sourceType = SOURCE_TYPE_SCAN,
            isPending = true
        )
        val recognitionUseCase = FakePreSaveHeaderRecognizer()
        val documentStore = FakeSecureDocumentStore()
        val viewModel = createViewModel(
            documentsRepository = FakeDocumentsRepository(document),
            settingsRepository = FakeDocumentSettingsRepository(),
            preSaveHeaderRecognizer = recognitionUseCase,
            documentStore = documentStore
        )

        viewModel.loadDocument(7L)
        runCurrent()
        viewModel.onAction(
            DocumentDetailAction.SeedPreSaveHeaderRecognition(
                PreSaveHeaderRecognitionSeed(
                    sessionId = "session-1",
                    documentId = 7L,
                    status = PreSaveHeaderRecognitionStatus.READY,
                    result = PreSaveHeaderRecognitionResult(
                        status = PreSaveHeaderRecognitionStatus.READY,
                        safeSuggestedName = "Referral",
                        confidenceBand = PreSaveHeaderConfidenceBand.HIGH
                    ),
                    source = PreSaveHeaderRecognitionSource.STAGED
                )
            )
        )
        runCurrent()
        viewModel.onAction(DocumentDetailAction.StartPreSaveHeaderRecognition)
        runCurrent()

        assertEquals(PreSaveHeaderRecognitionStatus.READY, viewModel.preSaveHeaderRecognition.value.status)
        assertEquals(PreSaveHeaderRecognitionSource.STAGED, viewModel.preSaveHeaderRecognition.value.source)
        assertEquals(emptyList<ArtifactRef>(), recognitionUseCase.calls)
    }

    @Test
    fun `staged pre save header seed with mismatched document id is ignored`() = runTest(dispatcher) {
        val document = DocumentItem(
            id = 7L,
            fileName = "Scan.pdf",
            fileUri = "secure/scan.bdpdf",
            thumbnailUri = "secure/scan.bdthumb",
            createdAt = 1L,
            pageCount = 1,
            sourceType = SOURCE_TYPE_SCAN,
            isPending = true
        )
        val viewModel = createViewModel(
            documentsRepository = FakeDocumentsRepository(document),
            settingsRepository = FakeDocumentSettingsRepository()
        )

        viewModel.loadDocument(7L)
        runCurrent()
        viewModel.onAction(
            DocumentDetailAction.SeedPreSaveHeaderRecognition(
                PreSaveHeaderRecognitionSeed(
                    sessionId = "session-1",
                    documentId = 99L,
                    status = PreSaveHeaderRecognitionStatus.READY,
                    result = PreSaveHeaderRecognitionResult(status = PreSaveHeaderRecognitionStatus.READY),
                    source = PreSaveHeaderRecognitionSource.STAGED
                )
            )
        )
        runCurrent()

        assertEquals(PreSaveHeaderRecognitionStatus.IDLE, viewModel.preSaveHeaderRecognition.value.status)
    }

    @Test
    fun `detail success is emitted before ocr layout enrichment finishes`() = runTest(dispatcher) {
        val document = DocumentItem(
            id = 7L,
            fileName = "Slow scan.pdf",
            fileUri = "secure/slow-scan.bdpdf",
            thumbnailUri = "secure/slow-scan.bdthumb",
            createdAt = 1L,
            pageCount = 8,
            sourceType = SOURCE_TYPE_SCAN,
            ocrStatus = OcrStatus.DONE,
            extractedText = "Due date 2099-01-10"
        )
        val layoutJson = CompletableDeferred<String?>()
        val documentsRepository = FakeDocumentsRepository(
            document = document,
            readyOcrLayoutJson = layoutJson
        )
        val viewModel = createViewModel(
            documentsRepository = documentsRepository,
            settingsRepository = FakeDocumentSettingsRepository()
        )

        viewModel.loadDocument(7L)
        runCurrent()

        val initialState = viewModel.uiState.value as DocumentDetailUiState.Success
        assertNull(initialState.document.ocrLayoutJson)
        assertEquals(1, documentsRepository.readyOcrLayoutJsonRequests)

        layoutJson.complete("""{"pages":[]}""")
        runCurrent()

        val enrichedState = viewModel.uiState.value as DocumentDetailUiState.Success
        assertEquals("""{"pages":[]}""", enrichedState.document.ocrLayoutJson)
    }

    @Test
    fun `manual rename uses one atomic rename without a separate source update`() = runTest(dispatcher) {
        val document = DocumentItem(
            id = 7L,
            fileName = "Scan.pdf",
            fileUri = "secure/scan.bdpdf",
            thumbnailUri = "secure/scan.bdthumb",
            createdAt = 1L,
            pageCount = 1,
            suggestedName = "Smart name",
            ocrStatus = OcrStatus.DONE
        )
        val documentsRepository = FakeDocumentsRepository(document)
        val viewModel = createViewModel(
            documentsRepository = documentsRepository,
            settingsRepository = FakeDocumentSettingsRepository()
        )

        viewModel.loadDocument(7L)
        runCurrent()
        viewModel.onAction(DocumentDetailAction.RenameConfirm("Smart name"))
        runCurrent()

        assertEquals(
            listOf(RenameCall(7L, "Smart name", DocumentNameSource.USER)),
            documentsRepository.renameCalls
        )
    }

    @Test
    fun `manual rename saves a lowercase name with a capital first letter`() = runTest(dispatcher) {
        val document = DocumentItem(
            id = 7L,
            fileName = "Scan.pdf",
            fileUri = "secure/scan.bdpdf",
            thumbnailUri = "secure/scan.bdthumb",
            createdAt = 1L,
            pageCount = 1
        )
        val documentsRepository = FakeDocumentsRepository(document)
        val viewModel = createViewModel(
            documentsRepository = documentsRepository,
            settingsRepository = FakeDocumentSettingsRepository()
        )

        viewModel.loadDocument(7L)
        runCurrent()
        viewModel.onAction(DocumentDetailAction.RenameConfirm("bilet PKP"))
        runCurrent()

        assertEquals(
            listOf(RenameCall(7L, "Bilet PKP", DocumentNameSource.USER)),
            documentsRepository.renameCalls
        )
    }

    @Test
    fun `changing document type writes only the manual type and records type correction`() = runTest(dispatcher) {
        val document = DocumentItem(
            id = 7L,
            fileName = "Receipt.pdf",
            fileUri = "secure/receipt.bdpdf",
            thumbnailUri = "secure/receipt.bdthumb",
            createdAt = 1L,
            pageCount = 1,
            ocrStatus = OcrStatus.DONE,
            category = "receipt",
            suggestedName = "Receipt",
            analysisType = "RECEIPT",
            analysisIssuer = "issuer-key",
            analysisDate = "2026-07-05",
            analysisConfidence = 0.72f,
            analysisSignalFingerprint = "candidate-fingerprint",
            namingFinalPrivacyBand = PrivacySafetyBand.HIGH,
            namingSuppressedFieldCount = 1
        )
        val documentsRepository = FakeDocumentsRepository(document)
        val correctionMemoryRepository = FakeCorrectionMemoryRepository()
        val viewModel = createViewModel(
            documentsRepository = documentsRepository,
            settingsRepository = FakeDocumentSettingsRepository(),
            correctionMemoryRepository = correctionMemoryRepository
        )

        viewModel.loadDocument(7L)
        runCurrent()
        viewModel.onAction(DocumentDetailAction.ChangeDocumentType(DocumentType.INSURANCE))
        runCurrent()

        assertEquals(
            listOf(
                ManualTypeUpdateCall(id = 7L, documentType = DocumentType.INSURANCE)
            ),
            documentsRepository.manualTypeUpdates
        )
        assertEquals(
            listOf(
                DocumentTypeCorrectionCall(
                    analysisType = "RECEIPT",
                    issuer = "issuer-key",
                    signalFingerprint = CorrectionMemorySignalFingerprint("candidate-fingerprint"),
                    correctedType = DocumentType.INSURANCE,
                    confidence = 0.72f
                )
            ),
            correctionMemoryRepository.recordedDocumentTypeCorrections
        )
        assertEquals(
            DocumentDetailEvent.ShowMessage(com.rafaelpaula.beamdocs.core.ui.R.string.document_type_picker_saved),
            viewModel.events.first()
        )
    }

    @Test
    fun `forget correction memory action removes learned issuer patterns`() = runTest(dispatcher) {
        val document = DocumentItem(
            id = 7L,
            fileName = "Invoice.pdf",
            fileUri = "secure/invoice.bdpdf",
            thumbnailUri = "secure/invoice.bdthumb",
            createdAt = 1L,
            pageCount = 1,
            ocrStatus = OcrStatus.DONE,
            category = "invoice",
            analysisType = "INVOICE",
            analysisIssuer = "ACME",
            analysisConfidence = 0.72f
        )
        val correctionMemoryRepository = FakeCorrectionMemoryRepository().apply {
            hasCorrectionsForIssuer = true
        }
        val viewModel = createViewModel(
            documentsRepository = FakeDocumentsRepository(document),
            settingsRepository = FakeDocumentSettingsRepository(),
            correctionMemoryRepository = correctionMemoryRepository
        )

        viewModel.loadDocument(7L)
        runCurrent()

        val state = viewModel.uiState.value as DocumentDetailUiState.Success
        assertEquals(true, state.document.hasCorrectionMemoryForIssuer)

        viewModel.onAction(DocumentDetailAction.ForgetCorrectionMemoryForIssuer)
        runCurrent()

        assertEquals(listOf("ACME"), correctionMemoryRepository.forgottenIssuers)
        assertEquals(
            DocumentDetailEvent.ShowMessage(com.rafaelpaula.beamdocs.core.ui.R.string.correction_memory_forget_issuer_done),
            viewModel.events.first()
        )
    }

    @Test
    fun `other category does not resolve existing other folder as preferred folder`() = runTest(dispatcher) {
        val document = DocumentItem(
            id = 7L,
            fileName = "Scan.pdf",
            fileUri = "secure/scan.bdpdf",
            thumbnailUri = "secure/scan.bdthumb",
            createdAt = 1L,
            pageCount = 1,
            ocrStatus = OcrStatus.DONE,
            category = "other",
            analysisType = "OTHER",
            analysisConfidence = 0.91f
        )
        val foldersRepository = FakeFoldersRepository(
            folders = listOf(FolderItem(id = 4L, name = "Inne", createdAt = 1L))
        )
        val viewModel = createViewModel(
            documentsRepository = FakeDocumentsRepository(document),
            settingsRepository = FakeDocumentSettingsRepository(),
            foldersRepository = foldersRepository
        )

        viewModel.loadDocument(7L)
        runCurrent()

        val state = viewModel.uiState.value as DocumentDetailUiState.Success
        assertNull(state.document.preferredFolderName)
        assertEquals(emptyList<String>(), foldersRepository.preferredCategoryLookups)
    }

    @Test
    fun `invoice folder follows the shared decision for one and for several alias folders`() = runTest(dispatcher) {
        val document = DocumentItem(
            id = 7L,
            fileName = "Scan.pdf",
            fileUri = "secure/scan.bdpdf",
            thumbnailUri = "secure/scan.bdthumb",
            createdAt = 1L,
            pageCount = 1,
            ocrStatus = OcrStatus.DONE,
            category = "invoice",
            analysisType = "INVOICE",
            analysisConfidence = 0.91f
        )
        suspend fun folderState(folders: List<FolderItem>): DocumentDetailUiModel {
            val viewModel = createViewModel(
                documentsRepository = FakeDocumentsRepository(document),
                settingsRepository = FakeDocumentSettingsRepository(),
                foldersRepository = FakeFoldersRepository(folders = folders)
            )
            viewModel.loadDocument(7L)
            runCurrent()
            return (viewModel.uiState.value as DocumentDetailUiState.Success).document
        }

        val single = folderState(listOf(FolderItem(id = 4L, name = "Facturas", createdAt = 1L)))
        assertEquals("Facturas", single.preferredFolderName)
        // The alias folder travels by ID for accepting it, but is no learning signal.
        assertEquals(4L, single.suggestedFolderId)
        assertNull(single.preferredFolderId)
        assertNull(single.preferredFolderMemoryRuleId)
        assertNull(single.proposedNewFolderCategoryKey)

        val several = folderState(
            listOf(
                FolderItem(id = 4L, name = "Facturas", createdAt = 1L),
                FolderItem(id = 5L, name = "Faktury", createdAt = 1L)
            )
        )
        assertNull(several.preferredFolderName)
        assertNull(several.suggestedFolderId)
        assertNull(several.proposedNewFolderCategoryKey)

        val none = folderState(emptyList())
        assertNull(none.preferredFolderName)
        assertNull(none.suggestedFolderId)
        assertEquals("invoice", none.proposedNewFolderCategoryKey)
    }

    @Test
    fun `legacy proposed other folder is ignored by post scan save policy`() = runTest(dispatcher) {
        val document = DocumentItem(
            id = 7L,
            fileName = "Scan.pdf",
            fileUri = "secure/scan.bdpdf",
            thumbnailUri = "secure/scan.bdthumb",
            createdAt = 1L,
            pageCount = 1,
            ocrStatus = OcrStatus.DONE,
            category = "other",
            analysisType = "OTHER",
            analysisConfidence = 0.91f,
            isPending = false
        )
        val documentsRepository = FakeDocumentsRepository(document)
        val foldersRepository = FakeFoldersRepository(
            folders = listOf(FolderItem(id = 4L, name = "Inne", createdAt = 1L))
        )
        val correctionMemoryRepository = FakeCorrectionMemoryRepository()
        val viewModel = createViewModel(
            documentsRepository = documentsRepository,
            settingsRepository = FakeDocumentSettingsRepository(),
            foldersRepository = foldersRepository,
            correctionMemoryRepository = correctionMemoryRepository
        )

        viewModel.loadDocument(7L)
        runCurrent()
        viewModel.onAction(
            DocumentDetailAction.SavePostScanReview(
                name = "Scan",
                folderId = null,
                requiresSignature = false,
                proposedFolderName = "Inne"
            )
        )
        runCurrent()

        assertEquals(listOf(null), documentsRepository.movedFolderIds)
        assertEquals(emptyList<Pair<String?, Long?>>(), foldersRepository.recordedFolderPreferences)
        assertEquals(emptyList<Long?>(), correctionMemoryRepository.recordedFolderCorrections)
    }

    @Test
    fun `post scan without proposed folder does not resolve existing category folder`() = runTest(dispatcher) {
        val document = DocumentItem(
            id = 7L,
            fileName = "Invoice.pdf",
            fileUri = "secure/invoice.bdpdf",
            thumbnailUri = "secure/invoice.bdthumb",
            createdAt = 1L,
            pageCount = 1,
            ocrStatus = OcrStatus.DONE,
            category = "invoice",
            analysisType = "INVOICE",
            analysisConfidence = 0.91f,
            isPending = false
        )
        val documentsRepository = FakeDocumentsRepository(document)
        val foldersRepository = FakeFoldersRepository(
            folders = listOf(FolderItem(id = 4L, name = "Faktury", createdAt = 1L))
        )
        val correctionMemoryRepository = FakeCorrectionMemoryRepository()
        val viewModel = createViewModel(
            documentsRepository = documentsRepository,
            settingsRepository = FakeDocumentSettingsRepository(),
            foldersRepository = foldersRepository,
            correctionMemoryRepository = correctionMemoryRepository
        )

        viewModel.loadDocument(7L)
        runCurrent()
        viewModel.onAction(
            DocumentDetailAction.SavePostScanReview(
                name = "Invoice",
                folderId = null,
                requiresSignature = false,
                proposedFolderName = null
            )
        )
        runCurrent()

        assertEquals(listOf(null), documentsRepository.movedFolderIds)
        assertEquals(emptyList<Pair<String?, Long?>>(), foldersRepository.recordedFolderPreferences)
        assertEquals(emptyList<Long?>(), correctionMemoryRepository.recordedFolderCorrections)
    }

    @Test
    fun `confirmed high confidence folder suggestion saves its selected folder`() = runTest(dispatcher) {
        val document = DocumentItem(
            id = 7L,
            fileName = "Invoice.pdf",
            fileUri = "secure/invoice.bdpdf",
            thumbnailUri = "secure/invoice.bdthumb",
            createdAt = 1L,
            pageCount = 1,
            ocrStatus = OcrStatus.DONE,
            category = "invoice",
            analysisType = "INVOICE",
            analysisConfidence = 0.91f,
            isPending = false
        )
        val documentsRepository = FakeDocumentsRepository(document)
        val foldersRepository = FakeFoldersRepository(
            folders = listOf(FolderItem(id = 8L, name = "Faktury", createdAt = 1L))
        )
        val correctionMemoryRepository = FakeCorrectionMemoryRepository()
        val viewModel = createViewModel(
            documentsRepository = documentsRepository,
            settingsRepository = FakeDocumentSettingsRepository(),
            foldersRepository = foldersRepository,
            correctionMemoryRepository = correctionMemoryRepository
        )

        viewModel.loadDocument(7L)
        runCurrent()
        viewModel.onAction(
            DocumentDetailAction.SavePostScanReview(
                name = "Invoice",
                folderId = 8L,
                requiresSignature = false,
                proposedFolderName = null
            )
        )
        runCurrent()

        assertEquals(listOf(8L), documentsRepository.movedFolderIds)
        assertEquals(listOf("invoice" to 8L), foldersRepository.recordedFolderPreferences)
        assertEquals(listOf(8L), correctionMemoryRepository.recordedFolderCorrections)
    }

    @Test
    fun `manual post scan folder selection is not overwritten by smart proposed folder`() = runTest(dispatcher) {
        val document = DocumentItem(
            id = 7L,
            fileName = "Invoice.pdf",
            fileUri = "secure/invoice.bdpdf",
            thumbnailUri = "secure/invoice.bdthumb",
            createdAt = 1L,
            pageCount = 1,
            ocrStatus = OcrStatus.DONE,
            category = "invoice",
            analysisType = "INVOICE",
            analysisConfidence = 0.91f,
            isPending = false
        )
        val documentsRepository = FakeDocumentsRepository(document)
        val foldersRepository = FakeFoldersRepository(
            folders = listOf(
                FolderItem(id = 8L, name = "Faktury", createdAt = 1L),
                FolderItem(id = 12L, name = "Manual folder", createdAt = 2L)
            )
        )
        val correctionMemoryRepository = FakeCorrectionMemoryRepository()
        val viewModel = createViewModel(
            documentsRepository = documentsRepository,
            settingsRepository = FakeDocumentSettingsRepository(),
            foldersRepository = foldersRepository,
            correctionMemoryRepository = correctionMemoryRepository
        )

        viewModel.loadDocument(7L)
        runCurrent()
        viewModel.onAction(
            DocumentDetailAction.SavePostScanReview(
                name = "Invoice",
                folderId = 12L,
                requiresSignature = false,
                proposedFolderName = "Faktury"
            )
        )
        runCurrent()

        assertEquals(listOf(12L), documentsRepository.movedFolderIds)
        assertEquals(emptyList<String>(), foldersRepository.createdFolderNames)
        assertEquals(listOf("invoice" to 12L), foldersRepository.recordedFolderPreferences)
        assertEquals(listOf(12L), correctionMemoryRepository.recordedFolderCorrections)
    }

    @Test
    fun `post scan manual name change saves user name source`() = runTest(dispatcher) {
        val document = DocumentItem(
            id = 7L,
            fileName = "Scan.pdf",
            fileUri = "secure/scan.bdpdf",
            thumbnailUri = "secure/scan.bdthumb",
            createdAt = 1L,
            pageCount = 1,
            isPending = false
        )
        val documentsRepository = FakeDocumentsRepository(document)
        val viewModel = createViewModel(
            documentsRepository = documentsRepository,
            settingsRepository = FakeDocumentSettingsRepository()
        )

        viewModel.loadDocument(7L)
        runCurrent()
        viewModel.onAction(
            DocumentDetailAction.SavePostScanReview(
                name = "Manual title",
                folderId = null,
                requiresSignature = false
            )
        )
        runCurrent()

        assertEquals(
            listOf(RenameCall(7L, "Manual title", DocumentNameSource.USER)),
            documentsRepository.renameCalls
        )
    }

    @Test
    fun `post scan smart applied name and folder save handled fingerprints`() = runTest(dispatcher) {
        val document = DocumentItem(
            id = 7L,
            fileName = "Scan.pdf",
            fileUri = "secure/scan.bdpdf",
            thumbnailUri = "secure/scan.bdthumb",
            createdAt = 1L,
            pageCount = 1,
            suggestedName = "Invoice 2026",
            category = "invoice",
            analysisType = "INVOICE",
            analysisConfidence = 0.91f,
            ocrStatus = OcrStatus.DONE,
            isPending = false
        )
        val documentsRepository = FakeDocumentsRepository(document)
        val settingsRepository = FakeDocumentSettingsRepository()
        val foldersRepository = FakeFoldersRepository(
            folders = listOf(FolderItem(id = 8L, name = "Invoices", createdAt = 1L))
        )
        val viewModel = createViewModel(
            documentsRepository = documentsRepository,
            settingsRepository = settingsRepository,
            foldersRepository = foldersRepository
        )

        viewModel.loadDocument(7L)
        runCurrent()
        viewModel.onAction(
            DocumentDetailAction.SavePostScanReview(
                name = "Invoice 2026",
                folderId = 8L,
                requiresSignature = false,
                visibleSuggestedName = "Invoice 2026",
                folderSuggestionName = "Invoices",
                nameOutcome = SmartOutcome.CONFIRMED,
                folderOutcome = SmartOutcome.CONFIRMED
            )
        )
        runCurrent()

        assertEquals(
            listOf(RenameCall(7L, "Invoice 2026", DocumentNameSource.SMART_APPLIED)),
            documentsRepository.renameCalls
        )
        assertEquals(listOf(8L), documentsRepository.movedFolderIds)
        assertEquals(
            setOf(
                SmartSuggestionFingerprint.forName("Invoice 2026", 0.91f).storageKey(),
                SmartSuggestionFingerprint.forFolder("Invoices", 0.91f).storageKey()
            ),
            settingsRepository.acceptedSmartKeys[7L].orEmpty()
        )
        assertEquals(
            listOf(Triple(7L, "invoice", null as String?)),
            documentsRepository.smartMetadataUpdates
        )
    }

    @Test
    fun `apply smart name renames, clears suggestion and records accepted fingerprint`() = runTest(dispatcher) {
        val document = DocumentItem(
            id = 7L,
            fileName = "Scan.pdf",
            fileUri = "secure/scan.bdpdf",
            thumbnailUri = "secure/scan.bdthumb",
            createdAt = 1L,
            pageCount = 1,
            folderId = 8L,
            suggestedName = "Invoice 2026",
            category = "invoice",
            analysisType = "INVOICE",
            analysisConfidence = 0.91f,
            ocrStatus = OcrStatus.DONE
        )
        val documentsRepository = FakeDocumentsRepository(document)
        val settingsRepository = FakeDocumentSettingsRepository()
        val viewModel = createViewModel(
            documentsRepository = documentsRepository,
            settingsRepository = settingsRepository
        )

        viewModel.loadDocument(7L)
        runCurrent()
        viewModel.onAction(
            DocumentDetailAction.ApplySmartEditedSuggestion(
                name = "Invoice 2026",
                category = "invoice",
                folderName = null
            )
        )
        runCurrent()

        assertEquals(
            listOf(RenameCall(7L, "Invoice 2026", DocumentNameSource.SMART_APPLIED)),
            documentsRepository.renameCalls
        )
        assertEquals(
            listOf(Triple(7L, "invoice", null as String?)),
            documentsRepository.smartMetadataUpdates
        )
        assertEquals(emptyList<Long?>(), documentsRepository.movedFolderIds)
        assertEquals(
            setOf(
                SmartSuggestionFingerprint.forName("Invoice 2026", 0.91f).storageKey()
            ),
            settingsRepository.acceptedSmartKeys[7L].orEmpty()
        )
    }

    @Test
    fun `manual folder move leaves Smart metadata untouched`() = runTest(dispatcher) {
        val document = DocumentItem(
            id = 7L,
            fileName = "Invoice.pdf",
            fileUri = "secure/invoice.bdpdf",
            thumbnailUri = "secure/invoice.bdthumb",
            createdAt = 1L,
            pageCount = 1,
            folderId = null,
            suggestedName = "Invoice 2026",
            category = "invoice",
            analysisType = "INVOICE",
            analysisConfidence = 0.91f,
            ocrStatus = OcrStatus.DONE
        )
        val documentsRepository = FakeDocumentsRepository(document)
        val foldersRepository = FakeFoldersRepository(
            folders = listOf(FolderItem(id = 8L, name = "Invoices", createdAt = 1L))
        )
        val settingsRepository = FakeDocumentSettingsRepository()
        val viewModel = createViewModel(
            documentsRepository = documentsRepository,
            settingsRepository = settingsRepository,
            foldersRepository = foldersRepository
        )

        viewModel.loadDocument(7L)
        runCurrent()
        viewModel.onAction(DocumentDetailAction.MoveToFolder(folderId = 8L))
        runCurrent()

        assertEquals(listOf(8L), documentsRepository.movedFolderIds)
        assertEquals(emptyList<RenameCall>(), documentsRepository.renameCalls)
        assertEquals(
            emptyList<Triple<Long, String?, String?>>(),
            documentsRepository.smartMetadataUpdates
        )
        assertEquals(listOf("invoice" to 8L), foldersRepository.recordedFolderPreferences)
        assertEquals(emptySet<String>(), settingsRepository.acceptedSmartKeys[7L].orEmpty())
    }

    @Test
    fun `apply smart folder with confirmed category keeps name suggestion alive`() = runTest(dispatcher) {
        val document = DocumentItem(
            id = 7L,
            fileName = "Scan.pdf",
            fileUri = "secure/scan.bdpdf",
            thumbnailUri = "secure/scan.bdthumb",
            createdAt = 1L,
            pageCount = 1,
            folderId = null,
            suggestedName = "Invoice 2026",
            category = "other",
            analysisType = "OTHER",
            analysisConfidence = 0.91f,
            ocrStatus = OcrStatus.DONE
        )
        val documentsRepository = FakeDocumentsRepository(document)
        val foldersRepository = FakeFoldersRepository(
            folders = listOf(FolderItem(id = 8L, name = "Invoices", createdAt = 1L))
        )
        val viewModel = createViewModel(
            documentsRepository = documentsRepository,
            settingsRepository = FakeDocumentSettingsRepository(),
            foldersRepository = foldersRepository
        )

        viewModel.loadDocument(7L)
        runCurrent()
        viewModel.onAction(
            DocumentDetailAction.ApplySmartEditedSuggestion(
                name = "Scan",
                category = "invoice",
                folderName = "Invoices"
            )
        )
        runCurrent()

        assertEquals(listOf(8L), documentsRepository.movedFolderIds)
        assertEquals(listOf(Triple(7L, "invoice", null as String?)), documentsRepository.smartMetadataUpdates)
    }

    @Test
    fun `ignore smart suggestion persists name and folder fingerprints and keeps category`() = runTest(dispatcher) {
        val document = DocumentItem(
            id = 7L,
            fileName = "Scan.pdf",
            fileUri = "secure/scan.bdpdf",
            thumbnailUri = "secure/scan.bdthumb",
            createdAt = 1L,
            pageCount = 1,
            suggestedName = "Invoice 2026",
            category = "invoice",
            analysisType = "INVOICE",
            analysisConfidence = 0.91f,
            ocrStatus = OcrStatus.DONE
        )
        val documentsRepository = FakeDocumentsRepository(document)
        val settingsRepository = FakeDocumentSettingsRepository()
        val invoicesFolder = FolderItem(id = 8L, name = "Invoices", createdAt = 1L)
        val foldersRepository = FakeFoldersRepository(
            folders = listOf(invoicesFolder),
            preferredByCategory = mapOf("invoice" to invoicesFolder)
        )
        val viewModel = createViewModel(
            documentsRepository = documentsRepository,
            settingsRepository = settingsRepository,
            foldersRepository = foldersRepository
        )

        viewModel.loadDocument(7L)
        runCurrent()
        viewModel.onAction(DocumentDetailAction.IgnoreSmartSuggestion("Invoices"))
        runCurrent()

        assertEquals(
            setOf(
                SmartSuggestionFingerprint.forName("Invoice 2026", 0.91f).storageKey(),
                SmartSuggestionFingerprint.forFolder("Invoices", 0.91f).storageKey()
            ),
            settingsRepository.ignoredSmartKeys[7L].orEmpty()
        )
        assertEquals(
            listOf(Triple(7L, "invoice", null as String?)),
            documentsRepository.smartMetadataUpdates
        )
        assertEquals(emptyList<RenameCall>(), documentsRepository.renameCalls)
        assertEquals(emptyList<Long?>(), documentsRepository.movedFolderIds)
    }

    @Test
    fun `ignored detail suggestion fingerprints hide same name and folder proposal`() = runTest(dispatcher) {
        val document = DocumentItem(
            id = 7L,
            fileName = "Scan.pdf",
            fileUri = "secure/scan.bdpdf",
            thumbnailUri = "secure/scan.bdthumb",
            createdAt = 1L,
            pageCount = 1,
            suggestedName = "Invoice 2026",
            category = "invoice",
            analysisType = "INVOICE",
            analysisConfidence = 0.91f,
            ocrStatus = OcrStatus.DONE
        )
        val settingsRepository = FakeDocumentSettingsRepository()
        val invoicesFolder = FolderItem(id = 8L, name = "Invoices", createdAt = 1L)
        val viewModel = createViewModel(
            documentsRepository = FakeDocumentsRepository(document),
            settingsRepository = settingsRepository,
            foldersRepository = FakeFoldersRepository(
                folders = listOf(invoicesFolder),
                preferredByCategory = mapOf("invoice" to invoicesFolder)
            )
        )

        viewModel.loadDocument(7L)
        runCurrent()
        viewModel.onAction(DocumentDetailAction.IgnoreSmartSuggestion("Invoices"))
        runCurrent()

        val decision = SmartSuggestionUiPolicy.evaluate(
            SmartSuggestionUiInput(
                ocrDone = true,
                analysisConfidence = 0.91f,
                suggestedName = "Invoice 2026",
                currentName = "Scan",
                proposedFolderName = "Invoices",
                currentFolderId = null,
                category = "invoice",
                ignoredFingerprintKeys = settingsRepository.ignoredSmartKeys[7L].orEmpty()
            )
        )
        assertTrue(
            (viewModel.uiState.value as DocumentDetailUiState.Success).isSmartSuggestionHandled
        )
        assertFalse(decision.shouldShow)
        assertEquals(SmartPolicyReason.PreviouslyIgnored, decision.name.reason)
        assertEquals(SmartPolicyReason.PreviouslyIgnored, decision.folder.reason)
    }

    @Test
    fun `save with name outcomes records the right fingerprint and shadow event per outcome`() =
        runTest(dispatcher) {
            data class Case(
                val outcome: SmartOutcome,
                val accepted: Boolean,
                val event: SmartNamingShadowEvent
            )
            val cases = listOf(
                Case(SmartOutcome.CONFIRMED, accepted = true, SmartNamingShadowEvent.APPLIED),
                Case(SmartOutcome.AUTO_APPLIED_UNREVIEWED, accepted = true, SmartNamingShadowEvent.AUTO_APPLIED),
                Case(SmartOutcome.IGNORED_IMPLICIT, accepted = false, SmartNamingShadowEvent.AUTO_IGNORED),
                Case(SmartOutcome.CORRECTED, accepted = false, SmartNamingShadowEvent.EDITED),
                Case(SmartOutcome.REJECTED, accepted = false, SmartNamingShadowEvent.IGNORED)
            )
            val nameKey = SmartSuggestionFingerprint.forName("Invoice 2026", 0.91f).storageKey()

            for (case in cases) {
                val document = DocumentItem(
                    id = 7L,
                    fileName = "Scan.pdf",
                    fileUri = "secure/scan.bdpdf",
                    thumbnailUri = "secure/scan.bdthumb",
                    createdAt = 1L,
                    pageCount = 1,
                    suggestedName = "Invoice 2026",
                    category = "invoice",
                    analysisType = "INVOICE",
                    analysisConfidence = 0.91f,
                    ocrStatus = OcrStatus.DONE,
                    isPending = false
                )
                val settingsRepository = FakeDocumentSettingsRepository()
                val recorder = SmartNamingShadowStatsRecorder()
                val viewModel = createViewModel(
                    documentsRepository = FakeDocumentsRepository(document),
                    settingsRepository = settingsRepository,
                    smartNamingShadowStatsRecorder = recorder
                )
                viewModel.loadDocument(7L)
                runCurrent()
                viewModel.onAction(
                    DocumentDetailAction.SavePostScanReview(
                        name = "Invoice 2026",
                        folderId = null,
                        requiresSignature = false,
                        visibleSuggestedName = "Invoice 2026",
                        nameOutcome = case.outcome
                    )
                )
                runCurrent()

                val accepted = settingsRepository.acceptedSmartKeys[7L].orEmpty()
                val ignored = settingsRepository.ignoredSmartKeys[7L].orEmpty()
                if (case.accepted) {
                    assertEquals("accepted for ${case.outcome}", setOf(nameKey), accepted)
                    assertEquals("no ignored for ${case.outcome}", emptySet<String>(), ignored)
                } else {
                    assertEquals("ignored for ${case.outcome}", setOf(nameKey), ignored)
                    assertEquals("no accepted for ${case.outcome}", emptySet<String>(), accepted)
                }
                assertEquals(
                    "event count for ${case.outcome}",
                    1,
                    recorder.snapshot().eventCounts[case.event]
                )
            }
        }

    @Test
    fun `save with confirmed name and corrected folder records disjoint fingerprints`() =
        runTest(dispatcher) {
            val document = DocumentItem(
                id = 7L,
                fileName = "Scan.pdf",
                fileUri = "secure/scan.bdpdf",
                thumbnailUri = "secure/scan.bdthumb",
                createdAt = 1L,
                pageCount = 1,
                suggestedName = "Invoice 2026",
                category = "invoice",
                analysisType = "INVOICE",
                analysisConfidence = 0.91f,
                ocrStatus = OcrStatus.DONE,
                isPending = false
            )
            val settingsRepository = FakeDocumentSettingsRepository()
            val viewModel = createViewModel(
                documentsRepository = FakeDocumentsRepository(document),
                settingsRepository = settingsRepository,
                foldersRepository = FakeFoldersRepository(
                    folders = listOf(FolderItem(id = 8L, name = "Invoices", createdAt = 1L))
                )
            )
            viewModel.loadDocument(7L)
            runCurrent()
            viewModel.onAction(
                DocumentDetailAction.SavePostScanReview(
                    name = "Invoice 2026",
                    folderId = null,
                    requiresSignature = false,
                    folderSuggestionName = "Invoices",
                    visibleSuggestedName = "Invoice 2026",
                    nameOutcome = SmartOutcome.CONFIRMED,
                    folderOutcome = SmartOutcome.CORRECTED
                )
            )
            runCurrent()

            assertEquals(
                setOf(SmartSuggestionFingerprint.forName("Invoice 2026", 0.91f).storageKey()),
                settingsRepository.acceptedSmartKeys[7L].orEmpty()
            )
            assertEquals(
                setOf(SmartSuggestionFingerprint.forFolder("Invoices", 0.91f).storageKey()),
                settingsRepository.ignoredSmartKeys[7L].orEmpty()
            )
        }

    @Test
    fun `ignore records fingerprints for both suggested name and learned title proposal`() = runTest(dispatcher) {
        // F10: PostScan shows learnedTitleProposal, Detail shows doc.suggestedName.
        // Ignoring one must hide the other, so both keys have to be persisted.
        val document = DocumentItem(
            id = 7L,
            fileName = "Scan.pdf",
            fileUri = "secure/scan.bdpdf",
            thumbnailUri = "secure/scan.bdthumb",
            createdAt = 1L,
            pageCount = 1,
            suggestedName = "Invoice 2026",
            category = "invoice",
            analysisType = "INVOICE",
            analysisConfidence = 0.91f,
            ocrStatus = OcrStatus.DONE
        )
        val documentsRepository = FakeDocumentsRepository(document)
        val settingsRepository = FakeDocumentSettingsRepository()
        val viewModel = createViewModel(
            documentsRepository = documentsRepository,
            settingsRepository = settingsRepository
        )

        viewModel.loadDocument(7L)
        runCurrent()
        viewModel.onAction(
            DocumentDetailAction.IgnoreSmartSuggestion(suggestedName = "Rechnung 2026")
        )
        runCurrent()

        assertEquals(
            setOf(
                SmartSuggestionFingerprint.forName("Rechnung 2026", 0.91f).storageKey(),
                SmartSuggestionFingerprint.forName("Invoice 2026", 0.91f).storageKey()
            ),
            settingsRepository.ignoredSmartKeys[7L].orEmpty()
        )
    }

    @Test
    fun `enrichment exposes handled fingerprint keys on ui model`() = runTest(dispatcher) {
        val document = DocumentItem(
            id = 7L,
            fileName = "Scan.pdf",
            fileUri = "secure/scan.bdpdf",
            thumbnailUri = "secure/scan.bdthumb",
            createdAt = 1L,
            pageCount = 1,
            suggestedName = "Invoice 2026",
            category = "invoice",
            analysisType = "INVOICE",
            analysisConfidence = 0.91f,
            ocrStatus = OcrStatus.DONE
        )
        val settingsRepository = FakeDocumentSettingsRepository()
        val ignoredKey = SmartSuggestionFingerprint.forName("Invoice 2026", 0.91f).storageKey()
        val acceptedKey = SmartSuggestionFingerprint.forFolder("Invoices", 0.91f).storageKey()
        settingsRepository.recordSmartSuggestionIgnored(7L, ignoredKey)
        settingsRepository.recordSmartSuggestionAccepted(7L, acceptedKey)
        val viewModel = createViewModel(
            documentsRepository = FakeDocumentsRepository(document),
            settingsRepository = settingsRepository
        )

        viewModel.loadDocument(7L)
        runCurrent()

        val state = viewModel.uiState.value as DocumentDetailUiState.Success
        assertEquals(setOf(ignoredKey), state.document.ignoredSmartFingerprintKeys)
        assertEquals(setOf(acceptedKey), state.document.acceptedSmartFingerprintKeys)
    }

    @Test
    fun `apply smart edited suggestion confirms name folder and category as one set`() = runTest(dispatcher) {
        val document = DocumentItem(
            id = 7L,
            fileName = "Scan.pdf",
            fileUri = "secure/scan.bdpdf",
            thumbnailUri = "secure/scan.bdthumb",
            createdAt = 1L,
            pageCount = 1,
            folderId = null,
            suggestedName = "Invoice 2026",
            category = "invoice",
            analysisType = "INVOICE",
            analysisConfidence = 0.91f,
            ocrStatus = OcrStatus.DONE
        )
        val documentsRepository = FakeDocumentsRepository(document)
        val foldersRepository = FakeFoldersRepository(
            folders = listOf(FolderItem(id = 8L, name = "Invoices", createdAt = 1L))
        )
        val settingsRepository = FakeDocumentSettingsRepository()
        val viewModel = createViewModel(
            documentsRepository = documentsRepository,
            settingsRepository = settingsRepository,
            foldersRepository = foldersRepository
        )

        viewModel.loadDocument(7L)
        runCurrent()
        viewModel.onAction(
            DocumentDetailAction.ApplySmartEditedSuggestion(
                name = "Invoice 2026 edited",
                category = "invoice",
                folderName = "Invoices"
            )
        )
        runCurrent()

        assertEquals(
            listOf(RenameCall(7L, "Invoice 2026 edited", DocumentNameSource.USER)),
            documentsRepository.renameCalls
        )
        assertEquals(
            listOf(Triple(7L, "invoice", null as String?)),
            documentsRepository.smartMetadataUpdates
        )
        assertEquals(listOf(8L), documentsRepository.movedFolderIds)
        assertEquals(listOf("invoice" to 8L), foldersRepository.recordedFolderPreferences)
        assertEquals(
            setOf(
                SmartSuggestionFingerprint.forName("Invoice 2026", 0.91f).storageKey(),
                SmartSuggestionFingerprint.forFolder("Invoices", 0.91f).storageKey()
            ),
            settingsRepository.acceptedSmartKeys[7L].orEmpty()
        )
        assertTrue(
            (viewModel.uiState.value as DocumentDetailUiState.Success).isSmartSuggestionHandled
        )
    }

    @Test
    fun `apply smart edited suggestion with no folder records visible folder proposal as handled`() = runTest(dispatcher) {
        val document = DocumentItem(
            id = 7L,
            fileName = "Scan.pdf",
            fileUri = "secure/scan.bdpdf",
            thumbnailUri = "secure/scan.bdthumb",
            createdAt = 1L,
            pageCount = 1,
            folderId = null,
            suggestedName = "Invoice 2026",
            category = "invoice",
            analysisType = "INVOICE",
            analysisConfidence = 0.91f,
            ocrStatus = OcrStatus.DONE
        )
        val documentsRepository = FakeDocumentsRepository(document)
        val settingsRepository = FakeDocumentSettingsRepository()
        val viewModel = createViewModel(
            documentsRepository = documentsRepository,
            settingsRepository = settingsRepository
        )

        viewModel.loadDocument(7L)
        runCurrent()
        viewModel.onAction(
            DocumentDetailAction.ApplySmartEditedSuggestion(
                name = "Invoice 2026",
                category = "invoice",
                folderName = null,
                visibleProposedFolderName = "Invoices"
            )
        )
        runCurrent()

        assertEquals(emptyList<Long?>(), documentsRepository.movedFolderIds)
        assertEquals(
            setOf(
                SmartSuggestionFingerprint.forName("Invoice 2026", 0.91f).storageKey(),
                SmartSuggestionFingerprint.forFolder("Invoices", 0.91f).storageKey()
            ),
            settingsRepository.acceptedSmartKeys[7L].orEmpty()
        )
        assertEquals(
            listOf(Triple(7L, "invoice", null as String?)),
            documentsRepository.smartMetadataUpdates
        )
    }

    @Test
    fun `adding detail reminder stores reminder and schedules committed document`() = runTest(dispatcher) {
        val document = DocumentItem(
            id = 7L,
            fileName = "Invoice.pdf",
            fileUri = "secure/invoice.bdpdf",
            thumbnailUri = "secure/invoice.bdthumb",
            createdAt = 1L,
            pageCount = 1
        )
        val remindersRepository = FakeDocumentRemindersRepository()
        val reminderScheduler = FakeReminderScheduler()
        val viewModel = createViewModel(
            documentsRepository = FakeDocumentsRepository(document),
            settingsRepository = FakeDocumentSettingsRepository(),
            remindersRepository = remindersRepository,
            reminderScheduler = reminderScheduler
        )

        viewModel.loadDocument(7L)
        runCurrent()
        viewModel.onAction(
            DocumentDetailAction.AddDocumentReminder(
                title = "Invoice",
                dueDate = "2026-07-05",
                reminderTime = "18:30",
                reminderOption = DocumentReminderOption.ONE_DAY,
                source = DocumentReminderSource.MANUAL,
                notification = ReminderNotificationState.Available
            )
        )
        runCurrent()

        val savedReminder = remindersRepository.upserted.single()
        assertEquals(7L, savedReminder.documentId)
        assertEquals("Invoice", savedReminder.title)
        assertEquals("2026-07-05", savedReminder.dueDate)
        assertEquals("18:30", savedReminder.reminderTime)
        assertEquals(DocumentReminderOption.ONE_DAY, savedReminder.reminderOption)
        assertEquals(listOf(savedReminder.reminderId), reminderScheduler.scheduledReminderIds)
        assertEquals(DocumentDetailEvent.ReminderSaved(ReminderNotificationState.Available), viewModel.events.first())
    }

    @Test
    fun `editing detail reminder reuses reminder id and created time`() = runTest(dispatcher) {
        val document = DocumentItem(
            id = 7L,
            fileName = "Invoice.pdf",
            fileUri = "secure/invoice.bdpdf",
            thumbnailUri = "secure/invoice.bdthumb",
            createdAt = 1L,
            pageCount = 1
        )
        val existingReminder = DocumentReminder(
            reminderId = "reminder-1",
            documentId = 7L,
            title = "Invoice",
            dueDate = "2026-07-05",
            reminderOption = DocumentReminderOption.ONE_DAY,
            source = DocumentReminderSource.MANUAL,
            createdAt = 123L,
            updatedAt = 456L
        )
        val remindersRepository = FakeDocumentRemindersRepository(
            initialReminders = listOf(existingReminder)
        )
        val reminderScheduler = FakeReminderScheduler()
        val viewModel = createViewModel(
            documentsRepository = FakeDocumentsRepository(document),
            settingsRepository = FakeDocumentSettingsRepository(),
            remindersRepository = remindersRepository,
            reminderScheduler = reminderScheduler
        )

        viewModel.loadDocument(7L)
        runCurrent()
        viewModel.onAction(
            DocumentDetailAction.AddDocumentReminder(
                existingReminderId = "reminder-1",
                title = "Invoice",
                dueDate = "2026-07-06",
                reminderTime = null,
                reminderOption = DocumentReminderOption.SAME_DAY,
                source = DocumentReminderSource.MANUAL,
                notification = ReminderNotificationState.Available
            )
        )
        runCurrent()

        val savedReminder = remindersRepository.upserted.single()
        assertEquals("reminder-1", savedReminder.reminderId)
        assertEquals(123L, savedReminder.createdAt)
        assertEquals("2026-07-06", savedReminder.dueDate)
        assertEquals(DocumentReminderOption.SAME_DAY, savedReminder.reminderOption)
        assertEquals(listOf("reminder-1"), reminderScheduler.scheduledReminderIds)
    }

    @Test
    fun `deleting detail reminder removes reminder and cancels schedule`() = runTest(dispatcher) {
        val document = DocumentItem(
            id = 7L,
            fileName = "Invoice.pdf",
            fileUri = "secure/invoice.bdpdf",
            thumbnailUri = "secure/invoice.bdthumb",
            createdAt = 1L,
            pageCount = 1
        )
        val remindersRepository = FakeDocumentRemindersRepository()
        val reminderScheduler = FakeReminderScheduler()
        val viewModel = createViewModel(
            documentsRepository = FakeDocumentsRepository(document),
            settingsRepository = FakeDocumentSettingsRepository(),
            remindersRepository = remindersRepository,
            reminderScheduler = reminderScheduler
        )

        viewModel.loadDocument(7L)
        runCurrent()
        viewModel.onAction(DocumentDetailAction.DeleteDocumentReminder("reminder-1"))
        runCurrent()

        assertEquals(listOf("reminder-1"), remindersRepository.deletedReminderIds)
        assertEquals(listOf("reminder-1"), reminderScheduler.cancelledReminderIds)
        assertEquals(
            DocumentDetailEvent.ShowMessage(com.rafaelpaula.beamdocs.core.ui.R.string.reminder_deleted),
            viewModel.events.first()
        )
    }

    /** Page tools R3c AC5: only a document with OCR JSON and an edited revision is looked up. */
    @Test
    fun `the page layout is not looked up without OCR JSON or an edited revision`() = runTest(dispatcher) {
        listOf(
            ocrDocument(revision = 3, ocrStatus = OcrStatus.PENDING) to SYNTHETIC_LAYOUT_JSON,
            ocrDocument(revision = 3) to " ",
            ocrDocument(revision = 0) to SYNTHETIC_LAYOUT_JSON
        ).forEach { (document, layoutJson) ->
            val query = RecordingPageLayoutQuery()

            val enriched = enrichedDocument(document, layoutJson, query)

            assertEquals("${document.ocrStatus} ${document.revision}", emptyList<Any>(), query.requests)
            assertEquals(CommittedPageLayout.Source, enriched.ocrPageLayout)
        }
    }

    @Test
    fun `an edited revision with OCR JSON is looked up once and its layout reaches the model`() = runTest(dispatcher) {
        val layout = CommittedPageLayout.Applied(requireNotNull(PageLayout.of((7 downTo 0).toList(), List(8) { 0 })))
        val query = RecordingPageLayoutQuery { layout }

        val enriched = enrichedDocument(ocrDocument(revision = 3), SYNTHETIC_LAYOUT_JSON, query)

        assertEquals(listOf(Triple(7L, 3L, 8)), query.requests)
        assertEquals(layout, enriched.ocrPageLayout)
    }

    /** A reset keeps a non-zero revision without an editing payload: the query answers the source. */
    @Test
    fun `a reset revision is looked up and keeps the source-order labels`() = runTest(dispatcher) {
        val query = RecordingPageLayoutQuery { CommittedPageLayout.Source }

        val enriched = enrichedDocument(ocrDocument(revision = 2), SYNTHETIC_LAYOUT_JSON, query)

        assertEquals(listOf(Triple(7L, 2L, 8)), query.requests)
        // Source labels are the one-argument notice (OcrCoverageNoticeTest, AC2).
        assertEquals(CommittedPageLayout.Source, enriched.ocrPageLayout)
    }

    /** AC6: a failed lookup leaves the order unknown, keeps the rest and logs nothing about it. */
    @Test
    fun `a failing page layout lookup is unknown and the rest of the enrichment is intact`() = runTest(dispatcher) {
        val logs = RecordingTree()
        Timber.plant(logs)
        try {
            val query = RecordingPageLayoutQuery { throw IllegalStateException(SENSITIVE_MARKER) }

            val enriched = enrichedDocument(ocrDocument(revision = 3), SYNTHETIC_LAYOUT_JSON, query)

            assertEquals(CommittedPageLayout.Unknown, enriched.ocrPageLayout)
            assertEquals(SYNTHETIC_LAYOUT_JSON, enriched.ocrLayoutJson)
            assertEquals("Due date 2099-01-10", enriched.extractedText)
            assertEquals("2099-01-10", enriched.dueDateCandidate?.dueDate)
            assertTrue(logs.lines.none { it.contains(SENSITIVE_MARKER) })
        } finally {
            Timber.uproot(logs)
        }
    }

    @Test
    fun `a cancelled page layout lookup propagates`() = runTest(dispatcher) {
        val loader = enrichmentLoader(
            documentsRepository = FakeDocumentsRepository(
                document = ocrDocument(revision = 3),
                readyOcrLayoutJson = CompletableDeferred<String?>(SYNTHETIC_LAYOUT_JSON)
            ),
            settingsRepository = FakeDocumentSettingsRepository(),
            pageLayoutQuery = RecordingPageLayoutQuery { throw CancellationException("synthetic") }
        )

        val failure = runCatching { loader.load(ocrDocument(revision = 3)) }.exceptionOrNull()

        assertTrue("$failure", failure is CancellationException)
    }

    private fun ocrDocument(revision: Long, ocrStatus: OcrStatus = OcrStatus.DONE) = DocumentItem(
        id = 7L,
        fileName = "Synthetic.pdf",
        fileUri = "secure/synthetic.bdpdf",
        thumbnailUri = null,
        createdAt = 1L,
        pageCount = 8,
        sourceType = SOURCE_TYPE_SCAN,
        ocrStatus = ocrStatus,
        extractedText = "Due date 2099-01-10",
        revision = revision
    )

    private fun kotlinx.coroutines.test.TestScope.enrichedDocument(
        document: DocumentItem,
        layoutJson: String,
        query: CommittedPageLayoutQuery
    ): DocumentDetailUiModel {
        val viewModel = createViewModel(
            documentsRepository = FakeDocumentsRepository(
                document = document,
                readyOcrLayoutJson = CompletableDeferred<String?>(layoutJson)
            ),
            settingsRepository = FakeDocumentSettingsRepository(),
            pageLayoutQuery = query
        )
        viewModel.loadDocument(document.id)
        runCurrent()
        return (viewModel.uiState.value as DocumentDetailUiState.Success).document
    }

    private fun enrichmentLoader(
        documentsRepository: FakeDocumentsRepository,
        settingsRepository: DocumentSettingsRepository,
        pageLayoutQuery: CommittedPageLayoutQuery,
        foldersRepository: FoldersRepository = FakeFoldersRepository(),
        correctionMemoryRepository: CorrectionMemoryRepository = FakeCorrectionMemoryRepository(),
        a4CopyWriter: DocumentA4CopyWriter = FakeDocumentA4CopyWriter()
    ) = DocumentDetailEnrichmentLoader(
        documentsRepository = documentsRepository,
        foldersRepository = foldersRepository,
        correctionMemoryRepository = correctionMemoryRepository,
        settingsRepository = settingsRepository,
        dueDateCandidateDetector = DocumentDueDateCandidateDetector(OcrTextEntityReader.default()),
        a4CopyWriter = a4CopyWriter,
        pageLayoutQuery = pageLayoutQuery,
        clock = SystemDefaultZoneClock
    )

    private fun createViewModel(
        documentsRepository: FakeDocumentsRepository,
        settingsRepository: DocumentSettingsRepository,
        ocrScheduler: OcrScheduler = FakeOcrScheduler(),
        preSaveHeaderRecognizer: PreSaveHeaderRecognizer = FakePreSaveHeaderRecognizer(),
        documentStore: FakeSecureDocumentStore = FakeSecureDocumentStore(),
        foldersRepository: FoldersRepository = FakeFoldersRepository(),
        correctionMemoryRepository: CorrectionMemoryRepository = FakeCorrectionMemoryRepository(),
        remindersRepository: DocumentRemindersRepository = FakeDocumentRemindersRepository(),
        reminderScheduler: ReminderScheduler = FakeReminderScheduler(),
        smartNamingShadowStatsRecorder: SmartNamingShadowStatsRecorder = SmartNamingShadowStatsRecorder(),
        proAccessManager: ProAccessManager = FakeProAccessManager(),
        pageLayoutQuery: CommittedPageLayoutQuery = RecordingPageLayoutQuery(),
        pdfPathFor: (Long, DocumentPdfPurpose) -> String? = { _, _ -> null }
    ): DocumentDetailViewModel {
        val resolveTargetFolder = ResolveTargetFolderUseCase(foldersRepository)
        val errorTracker = ErrorTracker(PrivacyLogger())
        val a4CopyWriter = FakeDocumentA4CopyWriter()
        val recordFolderLearning = RecordFolderLearningUseCase(
            documentsRepository = documentsRepository,
            foldersRepository = foldersRepository,
            correctionMemoryRepository = correctionMemoryRepository
        )
        val checkDocumentCreationCapacity = CheckDocumentCreationCapacityUseCase(
            documentsRepository = documentsRepository,
            proAccessManager = proAccessManager
        )
        val dispatchers = CoroutineDispatchers(
            main = dispatcher,
            io = dispatcher,
            default = dispatcher
        )
        val pdfAccess = object : DocumentPdfAccess {
            override suspend fun select(documentId: Long, purpose: DocumentPdfPurpose): SelectedDocumentPdf? {
                assertEquals(DocumentPdfPurpose.SMART, purpose)
                return documentsRepository.getDocument(documentId)?.currentPdfArtifact?.let {
                    SelectedDocumentPdf(it, 0)
                }
            }
            override suspend fun revisionSnapshot(documentId: Long) = null
            override suspend fun pdfPath(documentId: Long, purpose: DocumentPdfPurpose): String? = pdfPathFor(documentId, purpose)
            override suspend fun <T> withPdf(documentId: Long, purpose: DocumentPdfPurpose, block: suspend (File) -> T) = error("not used")
        }
        val pdfCommands = DocumentPdfCommands(
            createA4Copy = CreateA4CopyUseCase(
                documentsRepository = documentsRepository,
                a4CopyWriter = a4CopyWriter,
                enqueueDocumentOcr = EnqueueDocumentOcrUseCase(documentsRepository, mock()),
                checkDocumentCreationCapacity = CheckDocumentCreationCapacityUseCase(
                    documentsRepository = documentsRepository,
                    proAccessManager = proAccessManager
                )
            ),
            preSaveHeaderRecognizer = preSaveHeaderRecognizer,
            pdfAccess = pdfAccess
        )
        val smartOrganization = DocumentSmartOrganizationCommands(
            documentsRepository = documentsRepository,
            correctionMemoryRepository = correctionMemoryRepository,
            settingsRepository = settingsRepository,
            resolveTargetFolder = resolveTargetFolder,
            recordFolderLearning = recordFolderLearning,
            smartNamingShadowStatsRecorder = smartNamingShadowStatsRecorder
        )
        val folderCommands = DocumentDetailFolderCommands(
            foldersRepository = foldersRepository,
            recordFolderLearning = recordFolderLearning
        )
        return DocumentDetailViewModel(
            streams = DocumentDetailStreams(
                repository = documentsRepository,
                remindersRepository = remindersRepository,
                enrichmentLoader = enrichmentLoader(
                    documentsRepository = documentsRepository,
                    settingsRepository = settingsRepository,
                    pageLayoutQuery = pageLayoutQuery,
                    foldersRepository = foldersRepository,
                    correctionMemoryRepository = correctionMemoryRepository,
                    a4CopyWriter = a4CopyWriter
                ),
                settingsRepository = settingsRepository,
                checkDocumentCreationCapacity = checkDocumentCreationCapacity,
                folderCommands = folderCommands,
                dispatchers = dispatchers,
                clock = SystemDefaultZoneClock
            ),
            documentActions = DocumentDetailDocumentActions(
                repository = documentsRepository,
                smartOrganization = smartOrganization,
                pdfCommands = pdfCommands,
                deleteDocument = DeleteDocumentUseCase(documentsRepository, documentsRepository, ocrScheduler),
                errorTracker = errorTracker
            ),
            smartActions = DocumentDetailSmartActions(
                smartOrganization = smartOrganization,
                errorTracker = errorTracker
            ),
            folderActions = DocumentDetailFolderActions(
                folderCommands = folderCommands,
                errorTracker = errorTracker
            ),
            reminderActions = DocumentDetailReminderActions(
                reminderCommands = DocumentReminderCommands(
                    remindersRepository = remindersRepository,
                    reminderScheduler = reminderScheduler,
                    deleteDocumentReminderUseCase = DeleteDocumentReminderUseCase(
                        remindersRepository = remindersRepository,
                        reminderScheduler = reminderScheduler
                    ),
                    clock = SystemDefaultZoneClock
                ),
                errorTracker = errorTracker
            ),
            postScanActions = DocumentDetailPostScanActions(
                postScanReviewCommands = DocumentPostScanReviewCommands(
                    savePostScanReview = SavePostScanReviewUseCase(
                        documentCommands = documentsRepository,
                        pendingDocuments = documentsRepository,
                        remindersRepository = remindersRepository,
                        settingsRepository = settingsRepository,
                        reminderScheduler = reminderScheduler,
                        recordFolderLearning = recordFolderLearning,
                        smartNamingShadowStatsRecorder = smartNamingShadowStatsRecorder
                    ),
                    enqueueDocumentOcr = EnqueueDocumentOcrUseCase(documentsRepository, ocrScheduler),
                    errorTracker = errorTracker
                ),
                smartOrganization = smartOrganization,
                checkDocumentCreationCapacity = checkDocumentCreationCapacity,
                deleteDocument = DeleteDocumentUseCase(documentsRepository, documentsRepository, ocrScheduler),
                errorTracker = errorTracker,
                dispatchers = dispatchers
            ),
            headerRecognition = PreSaveHeaderRecognitionCoordinator(
                pdfCommands = pdfCommands,
                errorTracker = errorTracker,
                privacyLogger = PrivacyLogger(),
                pdfAccess = pdfAccess,
                clock = SystemDefaultZoneClock
            ),
            telemetry = DocumentDetailTelemetry(
                analytics = AnalyticsTracker(),
                errorTracker = errorTracker,
                privacyLogger = PrivacyLogger()
            )
        )
    }
}

private val DeleteFailed = DocumentDetailEvent.ShowError(com.rafaelpaula.beamdocs.core.ui.R.string.error_delete_failed)

private val PENDING_PDF_REF = DocumentPdfRef(ArtifactId("11111111-1111-4111-8111-111111111111"))

private class FakePreSaveHeaderRecognizer(
    private val result: PreSaveHeaderRecognitionResult = PreSaveHeaderRecognitionResult(
        status = PreSaveHeaderRecognitionStatus.NO_SIGNAL
    )
) : PreSaveHeaderRecognizer {
    val calls = mutableListOf<ArtifactRef>()

    override suspend fun recognize(ref: ArtifactRef, createdAtMillis: Long): PreSaveHeaderRecognitionResult {
        calls += ref
        return result
    }
}

private class BlockingPreSaveHeaderRecognizer : PreSaveHeaderRecognizer {
    var calls = 0
        private set

    override suspend fun recognize(ref: ArtifactRef, createdAtMillis: Long): PreSaveHeaderRecognitionResult {
        calls += 1
        awaitCancellation()
    }
}

private data class RenameCall(
    val id: Long,
    val name: String,
    val nameSource: DocumentNameSource
)

private data class ManualTypeUpdateCall(
    val id: Long,
    val documentType: DocumentType
)

private data class DocumentTypeCorrectionCall(
    val analysisType: String?,
    val issuer: String?,
    val signalFingerprint: CorrectionMemorySignalFingerprint?,
    val correctedType: DocumentType?,
    val confidence: Float?
)

private class FakeDocumentsRepository(
    private val document: DocumentItem,
    private val readyOcrLayoutJson: CompletableDeferred<String?>? = null
) : DocumentQueries, DocumentCommands, PendingDocuments, DocumentOcrState, DocumentDeletion {
    val allowCommit = CompletableDeferred<Unit>()
    var commitPendingDocumentCalls = 0
        private set
    val ocrStatuses = mutableListOf<OcrStatus>()
    val requiresSignatureUpdates = mutableListOf<Pair<Long, Boolean>>()
    val movedFolderIds = mutableListOf<Long?>()
    val renameCalls = mutableListOf<RenameCall>()
    val manualTypeUpdates = mutableListOf<ManualTypeUpdateCall>()
    val smartMetadataUpdates = mutableListOf<Triple<Long, String?, String?>>()
    var readyOcrLayoutJsonRequests = 0
        private set

    /**
     * Live rows for the deletion tests: when set, each row is a flow the deletion clears, like Room
     * re-emitting a deleted row. [rowGoneGate] holds the first "row gone" emission until the test
     * releases it.
     */
    var liveRows: Map<Long, MutableStateFlow<DocumentItem?>>? = null
    var rowGoneGate: CompletableDeferred<Unit>? = null

    /** The deletion: held before the row commit, failed before or after it, a held file tail. */
    val deleteCalls = mutableListOf<Long>()
    var holdBeforeCommit: CompletableDeferred<Unit>? = null
    val holdBeforeCommitById = mutableMapOf<Long, CompletableDeferred<Unit>>()
    var failBeforeCommit: Exception? = null
    var holdTail: CompletableDeferred<Unit>? = null
    var failAfterCommit: Exception? = null
    var tailFinished = false
        private set

    fun liveRow(id: Long): MutableStateFlow<DocumentItem?> = checkNotNull(liveRows?.get(id))

    override fun getDocuments(): Flow<List<DocumentItem>> = flowOf(listOf(document))
    override suspend fun getDocument(id: Long): DocumentItem? {
        val rows = liveRows ?: return document.takeIf { it.id == id }
        return rows[id]?.value
    }
    override fun getDocumentFlow(id: Long, resolveReadableThumbnail: Boolean): Flow<DocumentItem?> {
        val rows = liveRows ?: return flowOf(document.takeIf { it.id == id })
        val row = rows[id] ?: return flowOf(null)
        return row.transform { value ->
            if (value == null) rowGoneGate?.await()
            emit(value)
        }
    }
    override suspend fun getReadyOcrLayoutJson(id: Long): String? {
        readyOcrLayoutJsonRequests += 1
        return readyOcrLayoutJson?.await()
    }

    override suspend fun renameDocument(id: Long, newName: String) {
        renameDocumentWithNameSource(id, newName, DocumentNameSource.USER)
    }

    override suspend fun renameDocumentWithNameSource(
        id: Long,
        newName: String,
        nameSource: DocumentNameSource
    ) {
        renameCalls += RenameCall(id, newName, nameSource)
    }

    /** Coordinator order: the row commit first (the row flow re-emits), then the file tail. */
    override suspend fun deleteDocument(id: Long) {
        deleteCalls += id
        (holdBeforeCommitById[id] ?: holdBeforeCommit)?.await()
        failBeforeCommit?.let { throw it }
        liveRows?.get(id)?.value = null
        withContext(NonCancellable) {
            holdTail?.await()
            tailFinished = true
        }
        failAfterCommit?.let { throw it }
    }
    override suspend fun deleteDocuments(ids: Collection<Long>) = Unit
    override suspend fun deleteExpiredPendingDraft(id: Long, cutoffMillis: Long): Boolean = false

    override suspend fun commitPendingDocumentWithinLimit(
        id: Long,
        limit: com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationLimit
    ): com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationResult {
        commitPendingDocumentCalls += 1
        allowCommit.await()
        return com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationResult.Committed(id)
    }

    override suspend fun updateOcrStatus(id: Long, text: String?, status: OcrStatus) {
        ocrStatuses += status
    }
    override suspend fun requestOcrIf(
        id: Long,
        shouldRequest: (OcrRequestState?) -> Boolean,
        request: () -> Unit,
        onRequestFailed: (Throwable) -> Unit
    ) {
        val current = getDocument(id)?.let { OcrRequestState(it.ocrStatus, !it.extractedText.isNullOrBlank()) }
        if (!shouldRequest(current)) return
        ocrStatuses += OcrStatus.PENDING
        runCatching(request).onFailure { error ->
            onRequestFailed(error)
            ocrStatuses += OcrStatus.FAILED
        }
    }
    override suspend fun moveDocumentsToFolder(ids: List<Long>, folderId: Long?) {
        movedFolderIds += folderId
    }
    override suspend fun updateRequiresSignature(id: Long, requiresSignature: Boolean) {
        requiresSignatureUpdates += id to requiresSignature
    }
    override suspend fun updateFavorite(id: Long, isFavorite: Boolean) = Unit
    override suspend fun getDocumentCountByFolder(folderId: Long): Int = 0
    override suspend fun updateSmartMetadata(id: Long, category: String?, suggestedName: String?) {
        smartMetadataUpdates += Triple(id, category, suggestedName)
    }

    override suspend fun updateOcrSuccessWithArtifact(
        id: Long,
        text: String,
        category: String?,
        suggestedName: String?,
        analysisType: String?,
        analysisIssuer: String?,
        analysisDate: String?,
        analysisConfidence: Float?,
        analysisSignalFingerprint: String?,
        namingFinalPrivacyBand: PrivacySafetyBand?,
        namingSuppressedFieldCount: Int,
        suggestedNameBasis: SuggestedNameBasis?,
        artifact: OcrArtifactWrite
    ) = Unit

    override suspend fun updateManualDocumentType(id: Long, documentType: DocumentType) {
        manualTypeUpdates += ManualTypeUpdateCall(id, documentType)
    }

    override fun getRecentDocuments(limit: Int): Flow<List<DocumentItem>> =
        getDocuments().map { documents -> documents.take(limit.coerceAtLeast(0)) }
    override fun getDocumentCount(): Flow<Int> = getDocuments().map { documents -> documents.size }
    override fun observeUnfiledCount(): Flow<Int> = throw UnsupportedOperationException("not read by Detail")
    override fun observeLatestScan(): Flow<LatestScanSummary?> = throw UnsupportedOperationException("not read by Detail")
    override suspend fun getDocumentSnapshot(id: Long, resolveReadableThumbnail: Boolean): DocumentItem? =
        getDocument(id)
    override suspend fun resolveReadableThumbnail(thumbnailRef: String?): String? = null
    override suspend fun getPendingDocumentIdForSession(pendingSessionId: String): Long? = null
}

private class FakeOcrScheduler : OcrScheduler {
    val enqueuedDocumentIds = mutableListOf<Long>()
    val cancelledDocumentIds = mutableListOf<Long>()

    override fun enqueue(documentId: Long) {
        enqueuedDocumentIds += documentId
    }

    override fun cancel(documentId: Long) {
        cancelledDocumentIds += documentId
    }
}

private class FakeDocumentSettingsRepository : DocumentSettingsRepository {
    override val scanCountFlow = MutableStateFlow(0)
    var incrementScanCountCalls = 0
        private set
    val ignoredSmartKeys = mutableMapOf<Long, MutableSet<String>>()
    val acceptedSmartKeys = mutableMapOf<Long, MutableSet<String>>()

    override suspend fun incrementScanCount() {
        incrementScanCountCalls += 1
    }

    override suspend fun getIgnoredSmartSuggestionKeys(documentId: Long): Set<String> =
        ignoredSmartKeys[documentId].orEmpty()

    override suspend fun getAcceptedSmartSuggestionKeys(documentId: Long): Set<String> =
        acceptedSmartKeys[documentId].orEmpty()

    override suspend fun recordSmartSuggestionIgnored(documentId: Long, fingerprintKey: String) {
        ignoredSmartKeys.getOrPut(documentId) { mutableSetOf() } += fingerprintKey
    }

    override suspend fun recordSmartSuggestionAccepted(documentId: Long, fingerprintKey: String) {
        acceptedSmartKeys.getOrPut(documentId) { mutableSetOf() } += fingerprintKey
    }
}

private class FakeDocumentRemindersRepository(
    private val initialReminders: List<DocumentReminder> = emptyList()
) : DocumentRemindersRepository {
    val upserted = mutableListOf<DocumentReminder>()
    var displacedByUpsert: List<String> = emptyList()
    val deletedReminderIds = mutableListOf<String>()

    override fun observeCommittedReminders(): Flow<List<DocumentReminder>> = emptyFlow()
    override suspend fun getCommittedReminders(): List<DocumentReminder> = emptyList()
    override fun observeDocumentReminders(documentId: Long): Flow<List<DocumentReminder>> =
        flowOf(initialReminders.filter { it.documentId == documentId })
    override suspend fun getDocumentReminders(documentId: Long): List<DocumentReminder> =
        initialReminders.filter { it.documentId == documentId }
    override suspend fun getReminder(reminderId: String): DocumentReminder? =
        initialReminders.firstOrNull { it.reminderId == reminderId }
    override suspend fun upsertReminder(reminder: DocumentReminder): List<String> {
        upserted += reminder
        return displacedByUpsert
    }
    override suspend fun commitPendingReminders(documentId: Long) = Unit
    override suspend fun deleteReminder(reminderId: String) {
        deletedReminderIds += reminderId
    }
}

private class FakeReminderScheduler : ReminderScheduler {
    val scheduledReminderIds = mutableListOf<String>()
    val cancelledReminderIds = mutableListOf<String>()

    override fun schedule(reminder: DocumentReminder) {
        scheduledReminderIds += reminder.reminderId
    }

    override fun cancel(reminderId: String) {
        cancelledReminderIds += reminderId
    }
}

private class FakeFoldersRepository(
    private val folders: List<FolderItem> = emptyList(),
    private val preferredByCategory: Map<String, FolderItem> = emptyMap()
) : FoldersRepository {
    val preferredCategoryLookups = mutableListOf<String>()
    val createdFolderNames = mutableListOf<String>()
    val recordedFolderPreferences = mutableListOf<Pair<String?, Long?>>()

    override fun getFolders(): Flow<List<FolderItem>> = flowOf(folders)
    override suspend fun createFolder(name: String): Long {
        createdFolderNames += name
        return 1L
    }
    override suspend fun deleteFolder(id: Long) = Unit
    override suspend fun deleteFolderKeepingDocuments(id: Long) = Unit
    override suspend fun renameFolder(id: Long, newName: String) = Unit
    override suspend fun setFolderPinned(folderId: Long, pinned: Boolean) = Unit
    override suspend fun getFolderById(id: Long): FolderItem? = null
    override suspend fun recordFolderPreference(category: String?, folderId: Long?) {
        recordedFolderPreferences += category to folderId
    }
    override suspend fun getPreferredFolderForCategory(category: String): FolderItem? {
        preferredCategoryLookups += category
        return preferredByCategory[category]
    }
}

private class FakeProAccessManager : ProAccessManager {
    override val isProUnlockedFlow = MutableStateFlow(false)
    override suspend fun requestUpgrade(source: ProUpgradeSource): ProUpgradeResult =
        ProUpgradeResult.BillingUnavailable
}

private class FakeCorrectionMemoryRepository(
    private val throwOnTitleCorrection: Boolean = false
) : CorrectionMemoryRepository {
    val recordedFolderCorrections = mutableListOf<Long?>()
    val recordedDocumentTypeCorrections = mutableListOf<DocumentTypeCorrectionCall>()
    val forgottenIssuers = mutableListOf<String?>()
    var hasCorrectionsForIssuer: Boolean = false

    override suspend fun recordCorrection(
        analysisType: String?,
        issuer: String?,
        targetKind: String,
        targetKey: String?,
        confidence: Float?
    ) = Unit

    override suspend fun recordFolderCorrection(
        analysisType: String?,
        issuer: String?,
        folderId: Long?,
        confidence: Float?
    ) {
        recordedFolderCorrections += folderId
    }

    override suspend fun recordTitleCorrection(
        analysisType: String?,
        issuer: String?,
        title: String?,
        confidence: Float?
    ) {
        if (throwOnTitleCorrection) error("learning failed")
    }

    override suspend fun recordDocumentTypeCorrection(
        analysisType: String?,
        issuer: String?,
        signalFingerprint: CorrectionMemorySignalFingerprint?,
        correctedType: DocumentType?,
        confidence: Float?
    ) {
        recordedDocumentTypeCorrections += DocumentTypeCorrectionCall(
            analysisType = analysisType,
            issuer = issuer,
            signalFingerprint = signalFingerprint,
            correctedType = correctedType,
            confidence = confidence
        )
    }

    override suspend fun getPreferredFolderForAnalysis(
        analysisType: String?,
        issuer: String?,
        confidence: Float?
    ): CorrectionMemoryFolderSuggestion? = null

    override suspend fun getTitleMemorySignal(
        analysisType: String?,
        issuer: String?,
        title: String?,
        confidence: Float?,
        analysisDate: String?,
        createdAtMillis: Long?
    ): CorrectionMemoryTitleSignal? = null

    override suspend fun getDocumentTypeBoost(
        analysisType: String?,
        issuer: String?,
        signalFingerprint: CorrectionMemorySignalFingerprint?,
        candidateType: DocumentType?,
        confidence: Float?
    ): CorrectionMemoryTypeBoost? = null

    override suspend fun hasCorrectionsForIssuer(issuer: String?): Boolean = hasCorrectionsForIssuer

    override suspend fun forgetCorrectionsForIssuer(issuer: String?) {
        forgottenIssuers += issuer
    }

    override suspend fun demoteRule(ruleId: String?, reason: String?) = Unit
    override suspend fun pruneWeakRules(now: Long) = Unit
}

private class FakeSecureDocumentStore : SecureDocumentStore {
    override fun saveTextArtifact(documentId: Long, kind: SecureTextArtifactKind, text: String): String? =
        error("text artifact call on a PDF-only test double")

    override fun readTextArtifact(ref: String?): String? = error("text artifact call on a PDF-only test double")

    override fun deleteTextArtifact(ref: String?): Boolean =
        error("text artifact call on a PDF-only test double")

    var readablePdf: File? = null
    override fun savePdf(sourceUri: OperationalUri, fileName: String): String? = null
    override fun <T> withReadablePdf(pdfPath: String, purpose: ReadablePdfPurpose, block: (File) -> T): T? =
        readablePdf?.let(block)

    override suspend fun <T> withReadablePdfSuspending(
        pdfPath: String,
        purpose: ReadablePdfPurpose,
        block: suspend (File) -> T
    ): T? = readablePdf?.let { block(it) }

    override fun createShareablePdfCopy(pdfPath: String, purpose: ReadablePdfPurpose): File? = null
    override fun isSecurePath(path: String): Boolean = true
    override fun exists(path: String): Boolean = true
    override fun validatePdf(pdfPath: String): PdfValidationResult = PdfValidationResult.Valid(1, 1L)
    override fun generateThumbnail(pdfPath: String): String? = null
    override fun createDocumentFile(fileName: String): File = File(fileName)
    override fun deleteArtifact(path: String): Boolean = true
}

/**
 * The detail screen never reaches an A4 copy in these tests; it only has to ask. The real
 * choreography is covered by `A4CopyRegistrarTest` in `:data:documents`.
 */
private class FakeDocumentA4CopyWriter : DocumentA4CopyWriter {
    override suspend fun isA4CopyEligible(document: DocumentItem): Boolean = false

    override suspend fun createA4Copy(
        source: DocumentItem,
        limit: DocumentCreationLimit
    ): A4CopyOutcome = A4CopyOutcome.Rejected(A4CopyRejection.SourceUnavailable)
}

/** Records every page layout lookup Detail makes and answers with [answer]. */
private class RecordingPageLayoutQuery(
    private val answer: () -> CommittedPageLayout = { CommittedPageLayout.Source }
) : CommittedPageLayoutQuery {
    val requests = mutableListOf<Triple<Long, Long, Int>>()

    override suspend fun read(documentId: Long, expectedRevision: Long, pageCount: Int): CommittedPageLayout {
        requests += Triple(documentId, expectedRevision, pageCount)
        return answer()
    }
}

/** Every line anything logged through Timber while planted. */
private class RecordingTree : Timber.Tree() {
    val lines = mutableListOf<String>()

    override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
        lines += listOfNotNull(message, t?.toString())
    }
}

private const val SYNTHETIC_LAYOUT_JSON = """{"layoutVersion":2,"synthetic":true}"""
private const val SENSITIVE_MARKER = "SYNTHETIC-SENSITIVE-MARKER"
