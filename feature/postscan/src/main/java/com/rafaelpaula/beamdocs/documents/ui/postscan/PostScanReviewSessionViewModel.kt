package com.rafaelpaula.beamdocs.documents.ui.postscan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSession
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionResult
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionStatus
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionRepository
import com.rafaelpaula.beamdocs.documents.ui.contract.PreSaveHeaderRecognitionSource
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import javax.inject.Inject
import kotlin.time.TimeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * The pending-scan session while it becomes a document.
 *
 * It coordinates and does not render: [PostScanPreviewSessionOwner] owns the staged PDF and its
 * descriptor, [PostScanSessionFinalization] owns when finalization starts and in what order, and
 * the composable only reports what the user did. The one rule that has to live here is the
 * transition itself - the preview is released before finalization is enqueued, on every path.
 */
@HiltViewModel
class PostScanReviewSessionViewModel @Inject constructor(
    private val pendingScanSessionRepository: PendingScanSessionRepository,
    private val stagedPreview: PostScanPreviewSessionOwner,
    private val finalization: PostScanSessionFinalization,
    private val discardPendingScanSession: PendingScanSessionDiscarder,
    private val completePendingScanSessionReview: PendingScanSessionReviewCompleter,
    private val stagedPreSaveHeaderRecognition: StagedPreSaveHeaderRecognitionUseCase,
    private val clock: Clock
) : ViewModel() {
    private val _uiState = MutableStateFlow(PostScanReviewSessionUiState())
    val uiState: StateFlow<PostScanReviewSessionUiState> = _uiState.asStateFlow()
    private val _events = Channel<PostScanReviewSessionEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var activeSessionId: String? = null
    private var observeJob: Job? = null
    private val consumedFinalizedSessions = mutableSetOf<String>()
    private var preSaveHeaderRecognitionJob: Job? = null
    private var preSaveHeaderRecognitionSessionId: String? = null
    private var openedPreviewKey: String? = null
    private var activeSession: PendingScanSession? = null
    private var isDiscarding = false
    private var discardExitStarted = false

    init {
        viewModelScope.launch {
            stagedPreview.uiState.collect { preview ->
                _uiState.value = _uiState.value.copy(preview = preview)
            }
        }
    }

    fun loadSession(sessionId: String) {
        if (activeSessionId == sessionId) return
        activeSessionId = sessionId
        activeSession = null
        discardExitStarted = false
        observeJob?.cancel()
        cancelStagedPreSaveHeaderRecognition(resetState = true)
        _uiState.value = PostScanReviewSessionUiState(isLoading = true)
        observeJob = viewModelScope.launch {
            markSessionActive(sessionId)
            pendingScanSessionRepository.observeSession(sessionId).collectLatest { session ->
                // A discarded session is being released (a discard or a retention claim), so it
                // reads as gone: recovery must not enqueue or rewrite a session losing its files.
                // Recovery itself answers gone for a session whose document row is gone.
                val recoveredSession = session
                    ?.takeUnless { it.status == PendingScanSessionStatus.DISCARDED }
                    ?.let { finalization.recoverForReviewEntry(it, ::releaseStagedPreview) }
                when {
                    recoveredSession == null && (isDiscarding || discardExitStarted) -> {
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            isDiscarding = true,
                            error = null
                        )
                    }
                    recoveredSession == null -> _uiState.value = PostScanReviewSessionUiState(
                        isLoading = false,
                        error = PostScanReviewSessionError.NotFound
                    )
                    recoveredSession.status.isReviewDisplayable() -> exposeReviewSession(recoveredSession)
                    else -> _uiState.value = PostScanReviewSessionUiState(
                        isLoading = false,
                        session = recoveredSession.toUiModel(),
                        mode = PostScanReviewSessionMode.WaitingForLaterSlice
                    )
                }
            }
        }
    }

    private fun exposeReviewSession(session: PendingScanSession) {
        val previousState = _uiState.value
        // Kept whole, not just as the UI summary: a retry has to re-ask the preview rule, and that
        // rule reads the status and the source together.
        activeSession = session
        _uiState.value = PostScanReviewSessionUiState(
            isLoading = false,
            session = session.toUiModel(),
            preview = stagedPreview.uiState.value,
            preSaveHeaderRecognition = previousState.preSaveHeaderRecognition
                .takeIf { it.sessionId == session.sessionId }
                ?: SessionPreSaveHeaderRecognitionState.Idle,
            mode = session.status.toReviewMode()
        )
        maybeStartStagedPreSaveHeaderRecognition(session)
        // Both in one coroutine and in this order: the enqueue releases the staged source, so a
        // preview opened alongside it rather than after it would be closed the moment it appeared.
        viewModelScope.launch {
            if (session.status == PendingScanSessionStatus.READY_FOR_REVIEW) {
                finalization.enqueue(
                    sessionId = session.sessionId,
                    trigger = PostScanFinalizationTrigger.FIRST_ENTRY,
                    releaseStagedSource = ::releaseStagedPreview
                )
            }
            applyStagedPreviewPlan(session)
        }
        maybeEmitFinalized(session)
    }

    /**
     * The staged source, opened or left alone according to [stagedPreviewPlan].
     *
     * A held session survives review and a failed finalization, because those are the states in
     * which nothing is consuming the file. As soon as finalization is running it is closed - with
     * whatever is already rendered kept on screen, so the surface does not blink.
     */
    private suspend fun applyStagedPreviewPlan(
        session: PendingScanSession,
        ignoreSettledPages: Boolean = false
    ) {
        val plan = stagedPreviewPlan(
            status = session.status,
            source = session.stagedPreviewSource,
            hasSettledPage = !ignoreSettledPages && stagedPreview.uiState.value.hasSettledPage()
        )
        when (plan) {
            is StagedPreviewPlan.Held -> openStagedPreview(session, plan.pdfPath, held = true)
            is StagedPreviewPlan.OneShot -> openStagedPreview(session, plan.pdfPath, held = false)
            StagedPreviewPlan.KeepRendered -> if (session.status.holdsStagedPreviewOpen()) {
                Unit
            } else {
                releaseStagedPreview()
            }
            StagedPreviewPlan.Wait -> releaseStagedPreview()
            StagedPreviewPlan.Unavailable -> stagedPreview.showSourceUnavailable()
        }
    }

    private suspend fun openStagedPreview(
        session: PendingScanSession,
        pdfPath: String,
        held: Boolean
    ) {
        val key = "${session.sessionId}|$pdfPath|$held"
        if (openedPreviewKey == key) return
        openedPreviewKey = key
        if (held) {
            stagedPreview.openHeld(
                pdfPath = pdfPath,
                pageCount = session.pageCount,
                initialPage = stagedPreview.uiState.value.visiblePage
            )
        } else {
            stagedPreview.renderFirstPageOnce(pdfPath = pdfPath, pageCount = session.pageCount)
        }
    }

    /**
     * What the finalization seam waits for. The rendered pages stay on screen: the file is what has
     * to be let go of, not what the user is looking at.
     */
    private suspend fun releaseStagedPreview() {
        openedPreviewKey = null
        stagedPreview.release(keepRenderedPages = true)
    }

    fun onVisiblePageChanged(pageIndex: Int, targetWidthPx: Int) =
        stagedPreview.onVisiblePageChanged(pageIndex, targetWidthPx)

    fun onPageNeedsRender(pageIndex: Int, targetWidthPx: Int) =
        stagedPreview.onPageNeedsRender(pageIndex, targetWidthPx)

    /**
     * Retry, from the page the user pressed it on.
     *
     * A held session just renders the page again. Without one there is nothing to render *on* - a
     * one-shot read closed its own descriptor - so the retry goes back through the availability
     * rule instead of reopening whatever was last there. Finalization may have started, or the
     * source may have stopped being readable, and both answers are the data layer's to give.
     */
    fun retryPreviewPage(pageIndex: Int, targetWidthPx: Int) {
        if (stagedPreview.isOpen) {
            stagedPreview.retryPage(pageIndex, targetWidthPx)
            return
        }
        val session = activeSession ?: return
        viewModelScope.launch {
            openedPreviewKey = null
            // The failed page is exactly what the retry is meant to overrule, so it does not count
            // as an answer here the way it does on the automatic path.
            applyStagedPreviewPlan(session, ignoreSettledPages = true)
        }
    }

    private suspend fun markSessionActive(sessionId: String) {
        val now = clock.millis()
        pendingScanSessionRepository.markSessionActive(
            sessionId = sessionId,
            lastOpenedAt = now,
            activeLeaseUntil = now + ACTIVE_LEASE_MILLIS
        )
    }

    fun retryFinalization() {
        val sessionId = activeSessionId ?: return
        viewModelScope.launch {
            finalization.enqueue(
                sessionId = sessionId,
                trigger = PostScanFinalizationTrigger.MANUAL_RETRY,
                releaseStagedSource = ::releaseStagedPreview
            )
        }
    }

    private fun maybeEmitFinalized(session: PendingScanSession) {
        val documentId = session.documentId ?: return
        if (session.status != PendingScanSessionStatus.FINALIZED) return
        if (!consumedFinalizedSessions.add(session.sessionId)) return
        viewModelScope.launch {
            _events.send(PostScanReviewSessionEvent.Finalized(documentId))
        }
    }

    private fun maybeStartStagedPreSaveHeaderRecognition(session: PendingScanSession) {
        if (!session.status.shouldStartStagedPreSaveHeaderRecognition()) return
        if (preSaveHeaderRecognitionSessionId == session.sessionId) return
        preSaveHeaderRecognitionJob?.cancel()
        preSaveHeaderRecognitionSessionId = session.sessionId
        val startedAtMillis = clock.millis()
        val startedAt = TimeSource.Monotonic.markNow()
        _uiState.value = _uiState.value.copy(
            preSaveHeaderRecognition = SessionPreSaveHeaderRecognitionState(
                sessionId = session.sessionId,
                status = PreSaveHeaderRecognitionStatus.RUNNING,
                source = PreSaveHeaderRecognitionSource.STAGED,
                startedAtMillis = startedAtMillis
            )
        )
        preSaveHeaderRecognitionJob = viewModelScope.launch {
            val result = try {
                stagedPreSaveHeaderRecognition(
                    sessionId = session.sessionId,
                    stagedPdfRef = session.stagedPdf,
                    createdAtMillis = session.createdAt
                )
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                PreSaveHeaderRecognitionResult(status = PreSaveHeaderRecognitionStatus.FAILED)
            }
            val durationMs = startedAt.elapsedNow().inWholeMilliseconds
            _uiState.value = _uiState.value.takeIf { state ->
                state.session?.sessionId == session.sessionId &&
                    state.preSaveHeaderRecognition.sessionId == session.sessionId
            }?.copy(
                preSaveHeaderRecognition = SessionPreSaveHeaderRecognitionState(
                    sessionId = session.sessionId,
                    status = result.status,
                    result = result,
                    source = PreSaveHeaderRecognitionSource.STAGED,
                    startedAtMillis = startedAtMillis,
                    durationMs = durationMs
                )
            ) ?: return@launch
        }
    }

    private fun cancelStagedPreSaveHeaderRecognition(resetState: Boolean) {
        preSaveHeaderRecognitionJob?.cancel()
        preSaveHeaderRecognitionJob = null
        preSaveHeaderRecognitionSessionId = null
        if (resetState) {
            _uiState.value = _uiState.value.copy(
                preSaveHeaderRecognition = SessionPreSaveHeaderRecognitionState.Idle
            )
        }
    }

    fun discardSession() {
        val sessionId = activeSessionId ?: return
        if (isDiscarding) return
        isDiscarding = true
        discardExitStarted = true
        cancelStagedPreSaveHeaderRecognition(resetState = false)
        _uiState.value = _uiState.value.copy(isDiscarding = true, error = null)
        _events.trySend(PostScanReviewSessionEvent.Discarded)
        viewModelScope.launch(NonCancellable) {
            // The staged file is about to be deleted; nothing may still be reading it.
            releaseStagedPreview()
            when (discardPendingScanSession(sessionId)) {
                DiscardPendingScanSessionResult.Discarded,
                DiscardPendingScanSessionResult.NotFound -> Unit
                DiscardPendingScanSessionResult.Failed -> Unit
            }
        }
    }

    fun completeFinalizedReview(onComplete: () -> Unit) {
        val sessionId = activeSessionId ?: return onComplete()
        cancelStagedPreSaveHeaderRecognition(resetState = false)
        viewModelScope.launch {
            when (completePendingScanSessionReview(sessionId)) {
                CompletePendingScanSessionReviewResult.Completed,
                CompletePendingScanSessionReviewResult.NotFound -> onComplete()
                CompletePendingScanSessionReviewResult.Failed -> {
                    _events.send(PostScanReviewSessionEvent.CleanupFailed)
                    onComplete()
                }
            }
        }
    }

    /** viewModelScope is already cancelled here, so the descriptor is closed without suspending. */
    override fun onCleared() {
        stagedPreview.close()
        super.onCleared()
    }

    private companion object {
        const val ACTIVE_LEASE_MILLIS = 10 * 60 * 1000L
    }
}
