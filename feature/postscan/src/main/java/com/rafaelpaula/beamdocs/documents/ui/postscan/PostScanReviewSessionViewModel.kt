package com.rafaelpaula.beamdocs.documents.ui.postscan

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionFinalizeScheduler
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionFinalizeWorkMonitor
import com.rafaelpaula.beamdocs.core.platform.postscan.isActive
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSession
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionSourceType
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionResult
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionStatus
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionRepository
import com.rafaelpaula.beamdocs.documents.ui.contract.PreSaveHeaderRecognitionSeed
import com.rafaelpaula.beamdocs.documents.ui.contract.PreSaveHeaderRecognitionSource
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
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

@HiltViewModel
class PostScanReviewSessionViewModel @Inject constructor(
    private val pendingScanSessionRepository: PendingScanSessionRepository,
    private val stagedPdfPreviewLoader: StagedPdfPreviewLoader,
    private val finalizeScheduler: PendingScanSessionFinalizeScheduler,
    private val finalizeWorkMonitor: PendingScanSessionFinalizeWorkMonitor,
    private val finalizedDocumentVerifier: FinalizedPendingScanDocumentVerifier,
    private val discardPendingScanSession: PendingScanSessionDiscarder,
    private val completePendingScanSessionReview: PendingScanSessionReviewCompleter,
    private val stagedPreSaveHeaderRecognition: StagedPreSaveHeaderRecognitionUseCase
) : ViewModel() {
    private val _uiState = MutableStateFlow(PostScanReviewSessionUiState())
    val uiState: StateFlow<PostScanReviewSessionUiState> = _uiState.asStateFlow()
    private val _events = Channel<PostScanReviewSessionEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var activeSessionId: String? = null
    private var observeJob: Job? = null
    private val enqueuedFinalizationSessions = mutableSetOf<String>()
    private val consumedFinalizedSessions = mutableSetOf<String>()
    private val automaticRetryStartedSessions = mutableSetOf<String>()
    private var preSaveHeaderRecognitionJob: Job? = null
    private var preSaveHeaderRecognitionSessionId: String? = null
    private var isDiscarding = false
    private var discardExitStarted = false

    fun loadSession(sessionId: String) {
        if (activeSessionId == sessionId) return
        activeSessionId = sessionId
        discardExitStarted = false
        observeJob?.cancel()
        cancelStagedPreSaveHeaderRecognition(resetState = true)
        _uiState.value = PostScanReviewSessionUiState(isLoading = true)
        observeJob = viewModelScope.launch {
            markSessionActive(sessionId)
            pendingScanSessionRepository.observeSession(sessionId).collectLatest { session ->
                val recoveredSession = session?.recoverForReviewEntry()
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

    private suspend fun PendingScanSession.recoverForReviewEntry(): PendingScanSession {
        val documentId = documentId
        if (documentId != null) {
            return if (finalizedDocumentVerifier.exists(documentId)) {
                copy(status = PendingScanSessionStatus.FINALIZED, errorCode = null)
            } else {
                markFinalizeFailed(sessionId, RECOVERY_DOCUMENT_MISSING)
            }
        }

        if (status == PendingScanSessionStatus.READY_FOR_REVIEW) return this
        if (status == PendingScanSessionStatus.FINALIZE_FAILED) return this

        val workState = finalizeWorkMonitor.getState(sessionId)
        if (workState.isActive()) {
            return copy(status = PendingScanSessionStatus.FINALIZING)
        }
        if (
            status == PendingScanSessionStatus.FINALIZING &&
            sessionId in automaticRetryStartedSessions
        ) {
            return copy(status = PendingScanSessionStatus.FINALIZING)
        }

        return when {
            errorCode == RECOVERY_RETRY_ENQUEUED && sessionId in automaticRetryStartedSessions ->
                copy(status = PendingScanSessionStatus.FINALIZING)
            errorCode == RECOVERY_RETRY_ENQUEUED ->
                markFinalizeFailed(sessionId, RECOVERY_RETRY_MISSING)
            else -> {
                automaticRetryStartedSessions += sessionId
                pendingScanSessionRepository.updateStatus(
                    sessionId = sessionId,
                    status = PendingScanSessionStatus.FINALIZING,
                    errorCode = RECOVERY_RETRY_ENQUEUED
                )
                finalizeScheduler.enqueue(sessionId)
                copy(
                    status = PendingScanSessionStatus.FINALIZING,
                    errorCode = RECOVERY_RETRY_ENQUEUED
                )
            }
        }
    }

    private suspend fun PendingScanSession.markFinalizeFailed(
        sessionId: String,
        reason: String
    ): PendingScanSession {
        pendingScanSessionRepository.updateStatus(
            sessionId = sessionId,
            status = PendingScanSessionStatus.FINALIZE_FAILED,
            errorCode = reason
        )
        return copy(status = PendingScanSessionStatus.FINALIZE_FAILED, errorCode = reason)
    }

    private fun exposeReviewSession(session: PendingScanSession) {
        val previousState = _uiState.value
        val renderStagedPreview = session.status.shouldRenderStagedPreview()
        val canReusePreview = session.status.canReuseStagedPreview() &&
            previousState.session?.sessionId == session.sessionId &&
            previousState.preview.isStable()
        val shouldRenderPreview = renderStagedPreview &&
            (
                previousState.session?.sessionId != session.sessionId ||
                    previousState.preview is PostScanReviewSessionPreview.Empty
                )
        _uiState.value = PostScanReviewSessionUiState(
            isLoading = false,
            session = session.toUiModel(),
            preview = when {
                canReusePreview -> previousState.preview
                renderStagedPreview -> PostScanReviewSessionPreview.Loading
                else -> PostScanReviewSessionPreview.Empty
            },
            preSaveHeaderRecognition = previousState.preSaveHeaderRecognition
                .takeIf { it.sessionId == session.sessionId }
                ?: SessionPreSaveHeaderRecognitionState.Idle,
            mode = session.status.toReviewMode()
        )
        maybeStartStagedPreSaveHeaderRecognition(session)
        if (session.status == PendingScanSessionStatus.READY_FOR_REVIEW) {
            enqueueFinalization(session.sessionId)
        }
        if (shouldRenderPreview) {
            renderPreview(session)
        }
        maybeEmitFinalized(session)
    }

    private suspend fun markSessionActive(sessionId: String) {
        val now = System.currentTimeMillis()
        pendingScanSessionRepository.markSessionActive(
            sessionId = sessionId,
            lastOpenedAt = now,
            activeLeaseUntil = now + ACTIVE_LEASE_MILLIS
        )
    }

    private fun renderPreview(session: PendingScanSession) {
        viewModelScope.launch {
            val preview = when (val result = stagedPdfPreviewLoader.renderFirstPage(session.stagedPdfPath)) {
                is StagedPdfPreviewResult.Error -> PostScanReviewSessionPreview.Error(result.error)
                is StagedPdfPreviewResult.Ready -> PostScanReviewSessionPreview.Ready(result.bitmap)
            }
            _uiState.value = _uiState.value.takeIf { state ->
                state.session?.sessionId == session.sessionId &&
                    state.mode.showsReviewContent()
            }?.copy(preview = preview) ?: return@launch
        }
    }

    private fun enqueueFinalization(sessionId: String) {
        if (!enqueuedFinalizationSessions.add(sessionId)) return
        finalizeScheduler.enqueue(sessionId)
    }

    fun retryFinalization() {
        val sessionId = activeSessionId ?: return
        viewModelScope.launch {
            automaticRetryStartedSessions += sessionId
            pendingScanSessionRepository.updateStatus(
                sessionId = sessionId,
                status = PendingScanSessionStatus.FINALIZING,
                errorCode = null
            )
            finalizeScheduler.enqueue(sessionId)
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
        val startedAt = System.currentTimeMillis()
        _uiState.value = _uiState.value.copy(
            preSaveHeaderRecognition = SessionPreSaveHeaderRecognitionState(
                sessionId = session.sessionId,
                status = PreSaveHeaderRecognitionStatus.RUNNING,
                source = PreSaveHeaderRecognitionSource.STAGED,
                startedAtMillis = startedAt
            )
        )
        preSaveHeaderRecognitionJob = viewModelScope.launch {
            val result = try {
                stagedPreSaveHeaderRecognition(
                    sessionId = session.sessionId,
                    stagedPdfPath = session.stagedPdfPath,
                    createdAtMillis = session.createdAt
                )
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                PreSaveHeaderRecognitionResult(status = PreSaveHeaderRecognitionStatus.FAILED)
            }
            val durationMs = System.currentTimeMillis() - startedAt
            _uiState.value = _uiState.value.takeIf { state ->
                state.session?.sessionId == session.sessionId &&
                    state.preSaveHeaderRecognition.sessionId == session.sessionId
            }?.copy(
                preSaveHeaderRecognition = SessionPreSaveHeaderRecognitionState(
                    sessionId = session.sessionId,
                    status = result.status,
                    result = result,
                    source = PreSaveHeaderRecognitionSource.STAGED,
                    startedAtMillis = startedAt,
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

    private companion object {
        const val ACTIVE_LEASE_MILLIS = 10 * 60 * 1000L
        const val RECOVERY_RETRY_ENQUEUED = "recovery_retry_enqueued"
        const val RECOVERY_RETRY_MISSING = "recovery_retry_missing"
        const val RECOVERY_DOCUMENT_MISSING = "recovery_document_missing"
    }
}

data class PostScanReviewSessionUiState(
    val isLoading: Boolean = true,
    val session: PostScanReviewSessionSummary? = null,
    val preview: PostScanReviewSessionPreview = PostScanReviewSessionPreview.Empty,
    val preSaveHeaderRecognition: SessionPreSaveHeaderRecognitionState = SessionPreSaveHeaderRecognitionState.Idle,
    val mode: PostScanReviewSessionMode = PostScanReviewSessionMode.Loading,
    val isDiscarding: Boolean = false,
    val error: PostScanReviewSessionError? = null
)

data class SessionPreSaveHeaderRecognitionState(
    val sessionId: String? = null,
    val status: PreSaveHeaderRecognitionStatus = PreSaveHeaderRecognitionStatus.IDLE,
    val result: PreSaveHeaderRecognitionResult? = null,
    val source: PreSaveHeaderRecognitionSource = PreSaveHeaderRecognitionSource.STAGED,
    val startedAtMillis: Long? = null,
    val durationMs: Long? = null
) {
    fun toSeed(documentId: Long): PreSaveHeaderRecognitionSeed? {
        val id = sessionId ?: return null
        if (status == PreSaveHeaderRecognitionStatus.IDLE) return null
        return PreSaveHeaderRecognitionSeed(
            sessionId = id,
            documentId = documentId,
            status = status,
            result = result,
            source = source
        )
    }

    companion object {
        val Idle = SessionPreSaveHeaderRecognitionState()
    }
}

sealed interface PostScanReviewSessionPreview {
    data object Empty : PostScanReviewSessionPreview
    data object Loading : PostScanReviewSessionPreview
    data class Ready(val bitmap: Bitmap?) : PostScanReviewSessionPreview
    data class Error(val error: StagedPdfPreviewError) : PostScanReviewSessionPreview
}

data class PostScanReviewSessionSummary(
    val sessionId: String,
    val sourceType: PendingScanSessionSourceType,
    val displayName: String,
    val pageCount: Int,
    val requiresSignature: Boolean,
    val status: PendingScanSessionStatus,
    val documentId: Long?
)

enum class PostScanReviewSessionMode {
    Loading,
    ReadyForReview,
    Finalizing,
    Finalized,
    FinalizeFailed,
    WaitingForLaterSlice
}

enum class PostScanReviewSessionError {
    NotFound
}

sealed interface PostScanReviewSessionEvent {
    data class Finalized(val documentId: Long) : PostScanReviewSessionEvent
    data object Discarded : PostScanReviewSessionEvent
    data object DiscardFailed : PostScanReviewSessionEvent
    data object CleanupFailed : PostScanReviewSessionEvent
}

private fun PendingScanSession.toUiModel(): PostScanReviewSessionSummary =
    PostScanReviewSessionSummary(
        sessionId = sessionId,
        sourceType = sourceType,
        displayName = displayName,
        pageCount = pageCount,
        requiresSignature = requiresSignature,
        status = status,
        documentId = documentId
    )

private fun PendingScanSessionStatus.isReviewDisplayable(): Boolean =
    this == PendingScanSessionStatus.READY_FOR_REVIEW ||
        this == PendingScanSessionStatus.FINALIZING ||
        this == PendingScanSessionStatus.FINALIZED ||
        this == PendingScanSessionStatus.FINALIZE_FAILED

private fun PendingScanSessionStatus.toReviewMode(): PostScanReviewSessionMode =
    when (this) {
        PendingScanSessionStatus.READY_FOR_REVIEW -> PostScanReviewSessionMode.ReadyForReview
        PendingScanSessionStatus.FINALIZING -> PostScanReviewSessionMode.Finalizing
        PendingScanSessionStatus.FINALIZED -> PostScanReviewSessionMode.Finalized
        PendingScanSessionStatus.FINALIZE_FAILED -> PostScanReviewSessionMode.FinalizeFailed
        PendingScanSessionStatus.CREATING,
        PendingScanSessionStatus.DISCARDED -> PostScanReviewSessionMode.WaitingForLaterSlice
    }

private fun PostScanReviewSessionPreview.isStable(): Boolean =
    this is PostScanReviewSessionPreview.Ready || this is PostScanReviewSessionPreview.Error

internal fun PostScanReviewSessionMode.showsReviewContent(): Boolean =
    this == PostScanReviewSessionMode.ReadyForReview ||
        this == PostScanReviewSessionMode.Finalizing ||
        this == PostScanReviewSessionMode.Finalized ||
        this == PostScanReviewSessionMode.FinalizeFailed

internal fun PendingScanSessionStatus.shouldRenderStagedPreview(): Boolean =
    this == PendingScanSessionStatus.READY_FOR_REVIEW ||
        this == PendingScanSessionStatus.FINALIZING ||
        this == PendingScanSessionStatus.FINALIZE_FAILED

private fun PendingScanSessionStatus.canReuseStagedPreview(): Boolean =
    shouldRenderStagedPreview() ||
        this == PendingScanSessionStatus.FINALIZED

private fun PendingScanSessionStatus.shouldStartStagedPreSaveHeaderRecognition(): Boolean =
    this == PendingScanSessionStatus.READY_FOR_REVIEW ||
        this == PendingScanSessionStatus.FINALIZING
