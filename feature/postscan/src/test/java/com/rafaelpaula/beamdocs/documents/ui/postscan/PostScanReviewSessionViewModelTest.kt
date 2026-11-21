package com.rafaelpaula.beamdocs.documents.ui.postscan

import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.file.PdfViewerPageRenderError
import com.rafaelpaula.beamdocs.core.file.PdfViewerPageRenderResult
import com.rafaelpaula.beamdocs.core.file.PdfViewerSession
import com.rafaelpaula.beamdocs.core.file.PdfViewerSessionError
import com.rafaelpaula.beamdocs.core.file.PdfViewerSessionGateway
import com.rafaelpaula.beamdocs.core.file.PdfViewerSessionOpenResult
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.documents.domain.model.StagedPreviewSource
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerPageSlot
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionFinalizeScheduler
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionFinalizeWorkMonitor
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionFinalizeWorkState
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSession
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionSourceType
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.StagedPdfRef
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionResult
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionStatus
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionCleanupResult
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.FinalizedPendingScanDocumentVerifier
import com.rafaelpaula.beamdocs.documents.ui.contract.PreSaveHeaderRecognitionSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PostScanReviewSessionViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var repository: RecordingPendingScanSessionRepository
    private lateinit var trace: MutableList<String>
    private lateinit var previewGateway: RecordingPdfViewerSessionGateway
    private lateinit var previewOwner: PostScanPreviewSessionOwner
    private lateinit var finalizeScheduler: RecordingFinalizeScheduler
    private lateinit var workMonitor: RecordingFinalizeWorkMonitor
    private lateinit var documentVerifier: RecordingFinalizedDocumentVerifier
    private lateinit var discarder: RecordingDiscarder
    private lateinit var completer: RecordingCompleter
    private lateinit var stagedRecognition: RecordingStagedPreSaveHeaderRecognitionUseCase

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        repository = RecordingPendingScanSessionRepository()
        trace = mutableListOf()
        previewGateway = RecordingPdfViewerSessionGateway(trace)
        previewOwner = PostScanPreviewSessionOwner(
            gateway = previewGateway,
            dispatchers = CoroutineDispatchers(main = dispatcher, io = dispatcher, default = dispatcher)
        )
        finalizeScheduler = RecordingFinalizeScheduler(trace)
        workMonitor = RecordingFinalizeWorkMonitor()
        documentVerifier = RecordingFinalizedDocumentVerifier()
        discarder = RecordingDiscarder()
        completer = RecordingCompleter()
        stagedRecognition = RecordingStagedPreSaveHeaderRecognitionUseCase()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `load session with running work marks active and exposes finalizing state`() = runTest(dispatcher) {
        workMonitor.state = PendingScanSessionFinalizeWorkState.Running
        repository.emit(readySession("session-1").copy(status = PendingScanSessionStatus.FINALIZING))
        val viewModel = viewModel()

        viewModel.loadSession("session-1")
        advanceUntilIdle()

        assertEquals(PostScanReviewSessionMode.Finalizing, viewModel.uiState.value.mode)
        assertEquals("session-1", viewModel.uiState.value.session?.sessionId)
        assertEquals("session-1", repository.lastActiveSessionId)
        assertEquals(listOf("staged.pdf"), previewGateway.openedPaths)
        assertEquals(emptyList<String>(), finalizeScheduler.enqueuedSessionIds)
        assertTrue(viewModel.uiState.value.preview.hasSettledPage())
        assertNotNull(repository.lastOpenedAt)
        assertTrue((repository.activeLeaseUntil ?: 0L) > (repository.lastOpenedAt ?: Long.MAX_VALUE))
    }

    @Test
    fun `fresh ready session enqueues finalization even when stale work state is active`() = runTest(dispatcher) {
        workMonitor.state = PendingScanSessionFinalizeWorkState.Running
        repository.emit(readySession("session-1"))
        val viewModel = viewModel()

        viewModel.loadSession("session-1")
        advanceUntilIdle()

        assertEquals(PostScanReviewSessionMode.ReadyForReview, viewModel.uiState.value.mode)
        assertEquals(listOf("session-1"), finalizeScheduler.enqueuedSessionIds)
        assertEquals(emptyList<Pair<PendingScanSessionStatus, String?>>(), repository.statusUpdates)
    }

    @Test
    fun `ready session starts staged pre save header recognition once`() = runTest(dispatcher) {
        repository.emit(readySession("session-1"))
        val viewModel = viewModel()

        viewModel.loadSession("session-1")
        advanceUntilIdle()
        repository.emit(readySession("session-1").copy(status = PendingScanSessionStatus.FINALIZING))
        advanceUntilIdle()

        assertEquals(listOf("session-1"), stagedRecognition.sessionIds)
        assertEquals(PreSaveHeaderRecognitionStatus.NO_SIGNAL, viewModel.uiState.value.preSaveHeaderRecognition.status)
        assertEquals(PreSaveHeaderRecognitionSource.STAGED, viewModel.uiState.value.preSaveHeaderRecognition.source)
    }

    @Test
    fun `stale staged pre save header result is ignored after session changes`() = runTest(dispatcher) {
        stagedRecognition.result = null
        val firstResult = CompletableDeferred<PreSaveHeaderRecognitionResult>()
        stagedRecognition.pendingResults += firstResult
        repository.emit(readySession("session-1"))
        repository.emit(readySession("session-2").copy(stagedPdfRef = "spdf:staged-2", stagedPdfPath = "staged-2.pdf"))
        val viewModel = viewModel()

        viewModel.loadSession("session-1")
        advanceUntilIdle()
        viewModel.loadSession("session-2")
        advanceUntilIdle()
        firstResult.complete(PreSaveHeaderRecognitionResult(status = PreSaveHeaderRecognitionStatus.READY))
        advanceUntilIdle()

        assertEquals("session-2", viewModel.uiState.value.session?.sessionId)
        assertEquals(PreSaveHeaderRecognitionStatus.RUNNING, viewModel.uiState.value.preSaveHeaderRecognition.status)
    }

    @Test
    fun `missing work without document id enqueues one automatic recovery retry`() = runTest(dispatcher) {
        workMonitor.state = PendingScanSessionFinalizeWorkState.Missing
        repository.emit(readySession("session-1").copy(status = PendingScanSessionStatus.FINALIZING))
        val viewModel = viewModel()

        viewModel.loadSession("session-1")
        advanceUntilIdle()

        assertEquals(PostScanReviewSessionMode.Finalizing, viewModel.uiState.value.mode)
        assertEquals(listOf("session-1"), finalizeScheduler.enqueuedSessionIds)
        assertEquals(
            listOf(PendingScanSessionStatus.FINALIZING to "recovery_retry_enqueued"),
            repository.statusUpdates
        )
    }

    @Test
    fun `missing work after persisted recovery retry marks finalize failed`() = runTest(dispatcher) {
        workMonitor.state = PendingScanSessionFinalizeWorkState.Missing
        repository.emit(
            readySession("session-1").copy(
                status = PendingScanSessionStatus.FINALIZING,
                errorCode = "recovery_retry_enqueued"
            )
        )
        val viewModel = viewModel()

        viewModel.loadSession("session-1")
        advanceUntilIdle()

        assertEquals(PostScanReviewSessionMode.FinalizeFailed, viewModel.uiState.value.mode)
        assertEquals(emptyList<String>(), finalizeScheduler.enqueuedSessionIds)
        assertEquals(
            listOf(PendingScanSessionStatus.FINALIZE_FAILED to "recovery_retry_missing"),
            repository.statusUpdates
        )
    }

    @Test
    fun `finalized session keeps handoff preview before full review handoff`() = runTest(dispatcher) {
        documentVerifier.existingDocumentIds += 42L
        repository.emit(readySession("session-1"))
        val viewModel = viewModel()

        viewModel.loadSession("session-1")
        advanceUntilIdle()
        repository.emit(
            readySession("session-1").copy(
                status = PendingScanSessionStatus.FINALIZED,
                documentId = 42L
            )
        )
        advanceUntilIdle()

        assertEquals(PostScanReviewSessionMode.Finalized, viewModel.uiState.value.mode)
        assertTrue(viewModel.uiState.value.preview.hasSettledPage())
        assertEquals(listOf("session-1"), finalizeScheduler.enqueuedSessionIds)
        assertEquals(listOf("staged.pdf"), previewGateway.openedPaths)
    }

    @Test
    fun `finalize failed session renders staged preview for recovery screen`() = runTest(dispatcher) {
        repository.emit(
            readySession("session-1").copy(status = PendingScanSessionStatus.FINALIZE_FAILED)
        )
        val viewModel = viewModel()

        viewModel.loadSession("session-1")
        advanceUntilIdle()

        assertEquals(PostScanReviewSessionMode.FinalizeFailed, viewModel.uiState.value.mode)
        assertTrue(viewModel.uiState.value.preview.hasSettledPage())
        assertEquals(listOf("staged.pdf"), previewGateway.openedPaths)
    }

    @Test
    fun `retry from finalize failed keeps staged preview during handoff`() = runTest(dispatcher) {
        repository.emit(
            readySession("session-1").copy(status = PendingScanSessionStatus.FINALIZE_FAILED)
        )
        val viewModel = viewModel()
        viewModel.loadSession("session-1")
        advanceUntilIdle()

        viewModel.retryFinalization()
        advanceUntilIdle()

        assertEquals(PostScanReviewSessionMode.Finalizing, viewModel.uiState.value.mode)
        assertTrue(viewModel.uiState.value.preview.hasSettledPage())
        assertEquals(listOf("staged.pdf"), previewGateway.openedPaths)
        assertEquals(listOf("session-1"), finalizeScheduler.enqueuedSessionIds)
    }

    @Test
    fun `missing session exposes not found error`() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.loadSession("missing")
        advanceUntilIdle()

        assertEquals(PostScanReviewSessionError.NotFound, viewModel.uiState.value.error)
    }

    /**
     * A DISCARDED row is being released - by a discard, or by retention cleanup that claimed it -
     * so entering it must not run recovery, which would enqueue finalization or rewrite its status
     * while its files are deleted.
     */
    @Test
    fun `a discarded session reads as gone and is never recovered`() = runTest(dispatcher) {
        workMonitor.state = PendingScanSessionFinalizeWorkState.Missing
        repository.emit(readySession("session-1").copy(status = PendingScanSessionStatus.DISCARDED))
        repository.emit(
            readySession("orphan").copy(status = PendingScanSessionStatus.DISCARDED, documentId = 42L)
        )
        val viewModel = viewModel()

        viewModel.loadSession("session-1")
        advanceUntilIdle()
        assertEquals(PostScanReviewSessionError.NotFound, viewModel.uiState.value.error)

        viewModel.loadSession("orphan")
        advanceUntilIdle()
        assertEquals(PostScanReviewSessionError.NotFound, viewModel.uiState.value.error)

        assertEquals(emptyList<String>(), finalizeScheduler.enqueuedSessionIds)
        assertEquals(emptyList<Pair<PendingScanSessionStatus, String?>>(), repository.statusUpdates)
    }

    /**
     * A session that names a document whose row is gone can never finalize again: the worker
     * skips a session that already names a document. Offering a retry would loop, and handing
     * the id on would open a document that does not exist. FINALIZE_FAILED with
     * `recovery_document_missing` is what earlier builds left behind for the same case.
     */
    @Test
    fun `a session whose document row is gone reads as gone and offers no retry`() = runTest(dispatcher) {
        workMonitor.state = PendingScanSessionFinalizeWorkState.Missing
        repository.emit(
            readySession("finalized").copy(status = PendingScanSessionStatus.FINALIZED, documentId = 42L)
        )
        repository.emit(
            readySession("finalizing").copy(status = PendingScanSessionStatus.FINALIZING, documentId = 43L)
        )
        repository.emit(
            readySession("failed").copy(
                status = PendingScanSessionStatus.FINALIZE_FAILED,
                documentId = 44L,
                errorCode = "recovery_document_missing"
            )
        )
        val viewModel = viewModel()
        val events = mutableListOf<PostScanReviewSessionEvent>()
        backgroundScope.launch { viewModel.events.collect { events += it } }

        listOf("finalized", "finalizing", "failed").forEach { sessionId ->
            viewModel.loadSession(sessionId)
            advanceUntilIdle()
            assertEquals(sessionId, PostScanReviewSessionError.NotFound, viewModel.uiState.value.error)
            assertNull(sessionId, viewModel.uiState.value.session)
        }

        assertEquals(emptyList<PostScanReviewSessionEvent>(), events)
        assertEquals(emptyList<String>(), finalizeScheduler.enqueuedSessionIds)
        assertEquals(emptyList<Pair<PendingScanSessionStatus, String?>>(), repository.statusUpdates)
    }

    @Test
    fun `finalized session emits document id once for full review handoff`() = runTest(dispatcher) {
        documentVerifier.existingDocumentIds += 42L
        repository.emit(
            readySession("session-1").copy(
                status = PendingScanSessionStatus.FINALIZED,
                documentId = 42L
            )
        )
        val viewModel = viewModel()

        viewModel.loadSession("session-1")
        advanceUntilIdle()

        assertEquals(PostScanReviewSessionEvent.Finalized(42L), viewModel.events.first())
        repository.emit(
            readySession("session-1").copy(
                status = PendingScanSessionStatus.FINALIZED,
                documentId = 42L
            )
        )
        advanceUntilIdle()
        assertEquals(PostScanReviewSessionMode.Finalized, viewModel.uiState.value.mode)
    }

    @Test
    fun `discard session delegates once and emits discarded`() = runTest(dispatcher) {
        workMonitor.state = PendingScanSessionFinalizeWorkState.Running
        repository.emit(readySession("session-1"))
        val viewModel = viewModel()
        viewModel.loadSession("session-1")
        advanceUntilIdle()

        viewModel.discardSession()
        viewModel.discardSession()
        advanceUntilIdle()

        assertEquals(listOf("session-1"), discarder.sessionIds)
        assertEquals(PostScanReviewSessionEvent.Discarded, viewModel.events.first())
    }

    @Test
    fun `missing session during discard does not expose file missing error`() = runTest(dispatcher) {
        val discardResult = CompletableDeferred<DiscardPendingScanSessionResult>()
        discarder.pendingResult = discardResult
        repository.emit(readySession("session-1"))
        val viewModel = viewModel()
        viewModel.loadSession("session-1")
        advanceUntilIdle()

        viewModel.discardSession()
        runCurrent()
        repository.remove("session-1")
        runCurrent()

        assertEquals(null, viewModel.uiState.value.error)
        assertTrue(viewModel.uiState.value.isDiscarding)

        discardResult.complete(DiscardPendingScanSessionResult.Discarded)
        advanceUntilIdle()

        assertEquals(PostScanReviewSessionEvent.Discarded, viewModel.events.first())
    }

    @Test
    fun `complete finalized review cleans session before callback`() = runTest(dispatcher) {
        workMonitor.state = PendingScanSessionFinalizeWorkState.Running
        repository.emit(readySession("session-1"))
        val viewModel = viewModel()
        var completed = false
        viewModel.loadSession("session-1")
        advanceUntilIdle()

        viewModel.completeFinalizedReview { completed = true }
        advanceUntilIdle()

        assertEquals(listOf("session-1"), completer.sessionIds)
        assertTrue(completed)
    }

    @Test
    fun `manual retry from finalize failed enqueues finalization again`() = runTest(dispatcher) {
        repository.emit(readySession("session-1").copy(status = PendingScanSessionStatus.FINALIZE_FAILED))
        val viewModel = viewModel()
        viewModel.loadSession("session-1")
        advanceUntilIdle()

        viewModel.retryFinalization()
        advanceUntilIdle()

        assertEquals(listOf("session-1"), finalizeScheduler.enqueuedSessionIds)
        assertEquals(
            listOf(PendingScanSessionStatus.FINALIZING to null),
            repository.statusUpdates
        )
    }

    @Test
    fun `session route is exposed only for terminal session errors before finalized review`() {
        assertEquals(
            false,
            PostScanReviewSessionUiState(
                mode = PostScanReviewSessionMode.Loading
            ).canExposeSessionSurfaceForNavigation()
        )
        assertEquals(
            false,
            PostScanReviewSessionUiState(
                mode = PostScanReviewSessionMode.Finalizing
            ).canExposeSessionSurfaceForNavigation()
        )
        assertEquals(
            false,
            PostScanReviewSessionUiState(
                mode = PostScanReviewSessionMode.Finalizing
            ).canExposeSessionSurfaceForNavigation()
        )
        assertEquals(
            false,
            PostScanReviewSessionUiState(
                mode = PostScanReviewSessionMode.Finalized
            ).canExposeSessionSurfaceForNavigation()
        )
        assertEquals(
            true,
            PostScanReviewSessionUiState(
                mode = PostScanReviewSessionMode.FinalizeFailed
            ).canExposeSessionSurfaceForNavigation()
        )
        assertEquals(
            true,
            PostScanReviewSessionUiState(
                error = PostScanReviewSessionError.NotFound
            ).canExposeSessionSurfaceForNavigation()
        )
    }

    /**
     * The seam, seen from outside: the descriptor is gone before the work is queued. Without it the
     * finalize worker can start promoting a file the preview still holds open.
     */
    @Test
    fun `a manual retry closes the staged preview before it enqueues`() = runTest(dispatcher) {
        repository.emit(readySession("session-1").copy(status = PendingScanSessionStatus.FINALIZE_FAILED))
        val viewModel = viewModel()
        viewModel.loadSession("session-1")
        advanceUntilIdle()
        assertEquals(listOf("open"), trace)

        viewModel.retryFinalization()
        advanceUntilIdle()

        assertEquals(listOf("open", "close", "enqueue"), trace)
    }

    /** The automatic recovery path goes through the same seam, in the same order. */
    @Test
    fun `an automatic recovery closes the staged preview before it enqueues`() = runTest(dispatcher) {
        workMonitor.state = PendingScanSessionFinalizeWorkState.Missing
        repository.emit(readySession("session-1").copy(status = PendingScanSessionStatus.FINALIZE_FAILED))
        val viewModel = viewModel()
        viewModel.loadSession("session-1")
        advanceUntilIdle()
        repository.emit(readySession("session-1").copy(status = PendingScanSessionStatus.FINALIZING))
        advanceUntilIdle()

        assertEquals("close", trace[trace.indexOf("enqueue") - 1])
        assertEquals(listOf("session-1"), finalizeScheduler.enqueuedSessionIds)
    }

    /**
     * The enqueue that precedes the first render must not suppress it. Nothing is open yet at that
     * point, so the seam has nothing to close and the preview follows immediately.
     */
    @Test
    fun `normal entry still opens the staged preview after enqueuing`() = runTest(dispatcher) {
        repository.emit(readySession("session-1"))
        val viewModel = viewModel()

        viewModel.loadSession("session-1")
        advanceUntilIdle()

        assertEquals(listOf("enqueue", "open"), trace)
        assertEquals(listOf("staged.pdf"), previewGateway.openedPaths)
    }

    /**
     * Coming back while finalization runs: page one is read once and nothing is held. Re-opening a
     * held session here would leave a descriptor on a file the worker is promoting.
     */
    @Test
    fun `re-entry during finalization reads the stable source once and holds nothing`() = runTest(dispatcher) {
        repository.emit(readySession("session-1").copy(status = PendingScanSessionStatus.FINALIZING))
        workMonitor.state = PendingScanSessionFinalizeWorkState.Running
        val viewModel = viewModel()

        viewModel.loadSession("session-1")
        advanceUntilIdle()

        assertEquals(listOf("staged.pdf"), previewGateway.openedPaths)
        assertEquals(1, previewGateway.sessions.single().closeCount)
        assertEquals(emptyList<String>(), finalizeScheduler.enqueuedSessionIds)
    }

    /**
     * A legacy staged path is encrypted in place, so finalization deletes the very file a preview
     * would read. It is not opened at all, and the screen waits rather than showing an error.
     */
    @Test
    fun `re-entry during finalization never reads a consumable source`() = runTest(dispatcher) {
        repository.emit(
            readySession("session-1").copy(
                status = PendingScanSessionStatus.FINALIZING,
                stagedPreviewSource = StagedPreviewSource.Consumable("staged.pdf")
            )
        )
        workMonitor.state = PendingScanSessionFinalizeWorkState.Running
        val viewModel = viewModel()

        viewModel.loadSession("session-1")
        advanceUntilIdle()

        assertEquals(emptyList<String>(), previewGateway.openedPaths)
        assertEquals(null, viewModel.uiState.value.preview.viewerError)
        assertTrue(viewModel.uiState.value.preview.slots.values.none { it is PdfViewerPageSlot.Error })
    }

    /** No staged file at all is an error, not a wait: retrying would never produce one. */
    @Test
    fun `an unavailable source is shown as an error`() = runTest(dispatcher) {
        repository.emit(
            readySession("session-1").copy(
                stagedPdfPath = null,
                stagedPreviewSource = StagedPreviewSource.Unavailable
            )
        )
        val viewModel = viewModel()

        viewModel.loadSession("session-1")
        advanceUntilIdle()

        assertEquals(emptyList<String>(), previewGateway.openedPaths)
        assertEquals(
            PdfViewerSessionError.SOURCE_UNAVAILABLE,
            viewModel.uiState.value.preview.viewerError
        )
    }

    /**
     * The first-entry guard fires once per session; it must never be what stops a user-initiated
     * retry, or a failed finalization could not be recovered from at all.
     */
    @Test
    fun `failure then manual retry enqueues again and reaches finalized`() = runTest(dispatcher) {
        repository.emit(readySession("session-1"))
        val viewModel = viewModel()
        viewModel.loadSession("session-1")
        advanceUntilIdle()
        repository.emit(readySession("session-1").copy(status = PendingScanSessionStatus.FINALIZE_FAILED))
        advanceUntilIdle()
        assertEquals(listOf("session-1"), finalizeScheduler.enqueuedSessionIds)

        viewModel.retryFinalization()
        advanceUntilIdle()
        documentVerifier.existingDocumentIds += 42L
        repository.emit(
            readySession("session-1").copy(
                status = PendingScanSessionStatus.FINALIZED,
                documentId = 42L
            )
        )
        advanceUntilIdle()

        assertEquals(listOf("session-1", "session-1"), finalizeScheduler.enqueuedSessionIds)
        assertEquals(PostScanReviewSessionMode.Finalized, viewModel.uiState.value.mode)
    }

    /** The page the user was on survives the source going away, clamped to what is left. */
    @Test
    fun `the visible page survives finalization and is clamped to the page count`() = runTest(dispatcher) {
        previewGateway.pageCount = 3
        repository.emit(readySession("session-1").copy(pageCount = 3))
        val viewModel = viewModel()
        viewModel.loadSession("session-1")
        advanceUntilIdle()

        viewModel.onVisiblePageChanged(2, POST_SCAN_PREVIEW_RENDER_WIDTH)
        advanceUntilIdle()
        assertEquals(2, viewModel.uiState.value.preview.visiblePage)

        repository.emit(
            readySession("session-1").copy(status = PendingScanSessionStatus.FINALIZING, pageCount = 3)
        )
        workMonitor.state = PendingScanSessionFinalizeWorkState.Running
        advanceUntilIdle()

        assertEquals(2, viewModel.uiState.value.preview.visiblePage)
        assertEquals(1, previewGateway.sessions.single().closeCount)
    }

    /**
     * A one-shot read closes its own descriptor, so there is no session left for a retry to render
     * on. The retry therefore goes back through the availability rule and opens a fresh allowed
     * session - otherwise pressing "try again" on the failed page did nothing at all.
     */
    @Test
    fun `retry after a failed one-shot render opens the source again`() = runTest(dispatcher) {
        repository.emit(readySession("session-1").copy(status = PendingScanSessionStatus.FINALIZING))
        workMonitor.state = PendingScanSessionFinalizeWorkState.Running
        val viewModel = viewModel()
        viewModel.loadSession("session-1")
        advanceUntilIdle()
        assertEquals(listOf("staged.pdf"), previewGateway.openedPaths)
        assertTrue(viewModel.uiState.value.preview.hasSettledPage())

        viewModel.retryPreviewPage(0, POST_SCAN_PREVIEW_RENDER_WIDTH)
        advanceUntilIdle()

        assertEquals(listOf("staged.pdf", "staged.pdf"), previewGateway.openedPaths)
        // Still a one-shot: the retry re-asked, it did not upgrade itself to a held session.
        assertTrue(previewGateway.sessions.all { it.closeCount == 1 })
    }

    /**
     * The retry re-asks rather than reopening whatever was there last, so a source that has since
     * become unreadable is reported, not read.
     */
    @Test
    fun `retry re-asks availability and does not reopen a source that is gone`() = runTest(dispatcher) {
        repository.emit(readySession("session-1").copy(status = PendingScanSessionStatus.FINALIZING))
        workMonitor.state = PendingScanSessionFinalizeWorkState.Running
        val viewModel = viewModel()
        viewModel.loadSession("session-1")
        advanceUntilIdle()

        repository.emit(
            readySession("session-1").copy(
                status = PendingScanSessionStatus.FINALIZING,
                stagedPdfPath = null,
                stagedPreviewSource = StagedPreviewSource.Unavailable
            )
        )
        advanceUntilIdle()
        viewModel.retryPreviewPage(0, POST_SCAN_PREVIEW_RENDER_WIDTH)
        advanceUntilIdle()

        assertEquals(listOf("staged.pdf"), previewGateway.openedPaths)
        assertEquals(
            PdfViewerSessionError.SOURCE_UNAVAILABLE,
            viewModel.uiState.value.preview.viewerError
        )
    }

    /** With a session still open the retry is just another render - no second descriptor. */
    @Test
    fun `retry on a held session renders again without reopening`() = runTest(dispatcher) {
        repository.emit(readySession("session-1").copy(status = PendingScanSessionStatus.FINALIZE_FAILED))
        val viewModel = viewModel()
        viewModel.loadSession("session-1")
        advanceUntilIdle()
        assertEquals(listOf("staged.pdf"), previewGateway.openedPaths)

        viewModel.retryPreviewPage(0, POST_SCAN_PREVIEW_RENDER_WIDTH)
        advanceUntilIdle()

        assertEquals(listOf("staged.pdf"), previewGateway.openedPaths)
        assertEquals(2, previewGateway.sessions.single().renderCount)
    }

    private fun viewModel() = PostScanReviewSessionViewModel(
        pendingScanSessionRepository = repository,
        stagedPreview = previewOwner,
        finalization = PostScanSessionFinalization(
            sessions = repository,
            scheduler = finalizeScheduler,
            workMonitor = workMonitor,
            finalizedDocumentVerifier = documentVerifier,
            clock = SystemDefaultZoneClock
        ),
        discardPendingScanSession = discarder,
        completePendingScanSessionReview = completer,
        stagedPreSaveHeaderRecognition = stagedRecognition,
        clock = SystemDefaultZoneClock
    )

    private fun readySession(sessionId: String): PendingScanSession =
        PendingScanSession(
            sessionId = sessionId,
            sourceType = PendingScanSessionSourceType.SCAN,
            stagedPdfRef = "spdf:staged",
            stagedPdf = StagedPdfRef(ArtifactId("22222222-2222-4222-8222-222222222222")),
            stagedPdfPath = "staged.pdf",
            stagedPreviewSource = StagedPreviewSource.Stable("staged.pdf"),
            displayName = "Scan.pdf",
            pageCount = 1,
            requiresSignature = false,
            status = PendingScanSessionStatus.READY_FOR_REVIEW,
            createdAt = 1L,
            updatedAt = 1L
        )
}

private class RecordingFinalizeScheduler(
    private val trace: MutableList<String> = mutableListOf()
) : PendingScanSessionFinalizeScheduler {
    val enqueuedSessionIds = mutableListOf<String>()

    override fun enqueue(sessionId: String) {
        enqueuedSessionIds += sessionId
        trace += "enqueue"
    }

    override fun cancel(sessionId: String) = Unit
}

private class RecordingFinalizeWorkMonitor : PendingScanSessionFinalizeWorkMonitor {
    var state: PendingScanSessionFinalizeWorkState = PendingScanSessionFinalizeWorkState.Missing

    override suspend fun getState(sessionId: String): PendingScanSessionFinalizeWorkState = state
}

private class RecordingFinalizedDocumentVerifier : FinalizedPendingScanDocumentVerifier {
    val existingDocumentIds = mutableSetOf<Long>()

    override suspend fun exists(documentId: Long): Boolean =
        documentId in existingDocumentIds
}

private class RecordingDiscarder : PendingScanSessionDiscarder {
    val sessionIds = mutableListOf<String>()
    var result: DiscardPendingScanSessionResult = DiscardPendingScanSessionResult.Discarded
    var pendingResult: CompletableDeferred<DiscardPendingScanSessionResult>? = null

    override suspend fun invoke(sessionId: String): DiscardPendingScanSessionResult {
        sessionIds += sessionId
        pendingResult?.let { return it.await() }
        return result
    }
}

private class RecordingCompleter : PendingScanSessionReviewCompleter {
    val sessionIds = mutableListOf<String>()
    var result: CompletePendingScanSessionReviewResult = CompletePendingScanSessionReviewResult.Completed

    override suspend fun invoke(sessionId: String): CompletePendingScanSessionReviewResult {
        sessionIds += sessionId
        return result
    }
}

/**
 * The staged PDF at the gateway boundary, so the view model runs against the real session owner
 * and the real ordering. A rendered page cannot be produced here - `Bitmap` is a stubbed platform
 * class on the JVM - so the fake settles every page on a render error, which is enough to tell
 * "the surface has an answer" from "it is still waiting".
 */
private class RecordingPdfViewerSessionGateway(
    private val trace: MutableList<String> = mutableListOf()
) : PdfViewerSessionGateway {
    val openedPaths = mutableListOf<String>()
    var pageCount = 1
    var openError: PdfViewerSessionError? = null
    val sessions = mutableListOf<RecordingPdfViewerSession>()

    override suspend fun openSession(
        pdfPath: String,
        purpose: ReadablePdfPurpose
    ): PdfViewerSessionOpenResult {
        openedPaths += pdfPath
        trace += "open"
        openError?.let { return PdfViewerSessionOpenResult.Error(it) }
        return PdfViewerSessionOpenResult.Success(
            RecordingPdfViewerSession(pageCount, trace).also { sessions += it }
        )
    }
}

private class RecordingPdfViewerSession(
    override val pageCount: Int,
    private val trace: MutableList<String>
) : PdfViewerSession {
    var closeCount = 0
        private set
    var renderCount = 0
        private set

    override suspend fun renderPage(pageIndex: Int, targetWidthPx: Int): PdfViewerPageRenderResult {
        renderCount += 1
        return PdfViewerPageRenderResult.Error(PdfViewerPageRenderError.RENDER_FAILED)
    }

    override fun close() {
        closeCount += 1
        trace += "close"
    }
}

private class RecordingStagedPreSaveHeaderRecognitionUseCase : StagedPreSaveHeaderRecognitionUseCase {
    val sessionIds = mutableListOf<String>()
    val pendingResults = ArrayDeque<CompletableDeferred<PreSaveHeaderRecognitionResult>>()
    var result: PreSaveHeaderRecognitionResult? = PreSaveHeaderRecognitionResult(
        status = PreSaveHeaderRecognitionStatus.NO_SIGNAL
    )

    override suspend fun invoke(
        sessionId: String,
        stagedPdfRef: StagedPdfRef?,
        createdAtMillis: Long
    ): PreSaveHeaderRecognitionResult {
        sessionIds += sessionId
        val pending = pendingResults.removeFirstOrNull()
        if (pending != null) return pending.await()
        return result ?: kotlinx.coroutines.awaitCancellation()
    }
}

private class RecordingPendingScanSessionRepository : PendingScanSessionRepository {
    private val sessions = MutableStateFlow<Map<String, PendingScanSession>>(emptyMap())
    val statusUpdates = mutableListOf<Pair<PendingScanSessionStatus, String?>>()
    var lastActiveSessionId: String? = null
    var lastOpenedAt: Long? = null
    var activeLeaseUntil: Long? = null

    fun emit(session: PendingScanSession) {
        sessions.value = sessions.value + (session.sessionId to session)
    }

    fun remove(sessionId: String) {
        sessions.value = sessions.value - sessionId
    }

    override suspend fun upsertSession(session: PendingScanSession) {
        emit(session)
    }


    override suspend fun getSession(sessionId: String): PendingScanSession? =
        sessions.value[sessionId]

    override fun observeSession(sessionId: String): Flow<PendingScanSession?> =
        kotlinx.coroutines.flow.flow {
            sessions.collect { emit(it[sessionId]) }
        }

    override suspend fun updateStatus(
        sessionId: String,
        status: PendingScanSessionStatus,
        errorCode: String?,
        updatedAt: Long
    ) {
        statusUpdates += status to errorCode
        sessions.value[sessionId]?.let { session ->
            emit(session.copy(status = status, errorCode = errorCode, updatedAt = updatedAt))
        }
    }

    override suspend fun markSessionActive(
        sessionId: String,
        lastOpenedAt: Long,
        activeLeaseUntil: Long
    ) {
        lastActiveSessionId = sessionId
        this.lastOpenedAt = lastOpenedAt
        this.activeLeaseUntil = activeLeaseUntil
    }


    override suspend fun deleteSession(sessionId: String) = Unit

    override suspend fun cleanupExpiredSessions(nowMillis: Long): PendingScanSessionCleanupResult =
        PendingScanSessionCleanupResult(deletedSessionCount = 0)
}
