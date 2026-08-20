package com.rafaelpaula.beamdocs.documents.ui.postscan

import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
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
import com.rafaelpaula.beamdocs.documents.ui.contract.PreSaveHeaderRecognitionSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PostScanReviewSessionViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var repository: RecordingPendingScanSessionRepository
    private lateinit var previewLoader: RecordingStagedPdfPreviewLoader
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
        previewLoader = RecordingStagedPdfPreviewLoader()
        finalizeScheduler = RecordingFinalizeScheduler()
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
        assertEquals(listOf("staged.pdf"), previewLoader.renderedRefs)
        assertEquals(emptyList<String>(), finalizeScheduler.enqueuedSessionIds)
        assertTrue(viewModel.uiState.value.preview is PostScanReviewSessionPreview.Ready)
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
        assertTrue(viewModel.uiState.value.preview is PostScanReviewSessionPreview.Ready)
        assertEquals(listOf("session-1"), finalizeScheduler.enqueuedSessionIds)
        assertEquals(listOf("staged.pdf"), previewLoader.renderedRefs)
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
        assertTrue(viewModel.uiState.value.preview is PostScanReviewSessionPreview.Ready)
        assertEquals(listOf("staged.pdf"), previewLoader.renderedRefs)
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
        assertTrue(viewModel.uiState.value.preview is PostScanReviewSessionPreview.Ready)
        assertEquals(listOf("staged.pdf"), previewLoader.renderedRefs)
        assertEquals(listOf("session-1"), finalizeScheduler.enqueuedSessionIds)
    }

    @Test
    fun `missing session exposes not found error`() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.loadSession("missing")
        advanceUntilIdle()

        assertEquals(PostScanReviewSessionError.NotFound, viewModel.uiState.value.error)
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
                mode = PostScanReviewSessionMode.Loading,
                preview = PostScanReviewSessionPreview.Empty
            ).canExposeSessionSurfaceForNavigation()
        )
        assertEquals(
            false,
            PostScanReviewSessionUiState(
                mode = PostScanReviewSessionMode.Finalizing,
                preview = PostScanReviewSessionPreview.Loading
            ).canExposeSessionSurfaceForNavigation()
        )
        assertEquals(
            false,
            PostScanReviewSessionUiState(
                mode = PostScanReviewSessionMode.Finalizing,
                preview = PostScanReviewSessionPreview.Ready(bitmap = null)
            ).canExposeSessionSurfaceForNavigation()
        )
        assertEquals(
            false,
            PostScanReviewSessionUiState(
                mode = PostScanReviewSessionMode.Finalized,
                preview = PostScanReviewSessionPreview.Ready(bitmap = null)
            ).canExposeSessionSurfaceForNavigation()
        )
        assertEquals(
            true,
            PostScanReviewSessionUiState(
                mode = PostScanReviewSessionMode.FinalizeFailed,
                preview = PostScanReviewSessionPreview.Ready(bitmap = null)
            ).canExposeSessionSurfaceForNavigation()
        )
        assertEquals(
            true,
            PostScanReviewSessionUiState(
                error = PostScanReviewSessionError.NotFound
            ).canExposeSessionSurfaceForNavigation()
        )
    }

    private fun viewModel(
        previewLoader: StagedPdfPreviewLoader = this.previewLoader
    ) = PostScanReviewSessionViewModel(
        pendingScanSessionRepository = repository,
        stagedPdfPreviewLoader = previewLoader,
        finalizeScheduler = finalizeScheduler,
        finalizeWorkMonitor = workMonitor,
        finalizedDocumentVerifier = documentVerifier,
        discardPendingScanSession = discarder,
        completePendingScanSessionReview = completer,
        stagedPreSaveHeaderRecognition = stagedRecognition
    )

    private fun readySession(sessionId: String): PendingScanSession =
        PendingScanSession(
            sessionId = sessionId,
            sourceType = PendingScanSessionSourceType.SCAN,
            stagedPdfRef = "spdf:staged",
            stagedPdf = StagedPdfRef(ArtifactId("22222222-2222-4222-8222-222222222222")),
            stagedPdfPath = "staged.pdf",
            displayName = "Scan.pdf",
            pageCount = 1,
            requiresSignature = false,
            status = PendingScanSessionStatus.READY_FOR_REVIEW,
            createdAt = 1L,
            updatedAt = 1L
        )
}

private class RecordingFinalizeScheduler : PendingScanSessionFinalizeScheduler {
    val enqueuedSessionIds = mutableListOf<String>()

    override fun enqueue(sessionId: String) {
        enqueuedSessionIds += sessionId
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

private class RecordingStagedPdfPreviewLoader : StagedPdfPreviewLoader {
    val renderedRefs = mutableListOf<String?>()

    override suspend fun renderFirstPage(stagedPdfPath: String?): StagedPdfPreviewResult {
        renderedRefs += stagedPdfPath
        return StagedPdfPreviewResult.Ready(bitmap = null)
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

    override suspend fun attachFinalizedArtifacts(
        sessionId: String,
        documentId: Long,
        thumbnail: DocumentThumbnailRef?,
        updatedAt: Long
    ) = Unit

    override suspend fun markFinalized(
        sessionId: String,
        documentId: Long,
        updatedAt: Long
    ) = Unit

    override suspend fun deleteSession(sessionId: String) = Unit

    override suspend fun cleanupExpiredSessions(nowMillis: Long): PendingScanSessionCleanupResult =
        PendingScanSessionCleanupResult(deletedSessionCount = 0)
}
