package com.rafaelpaula.beamdocs.documents.ui.postscan

import android.graphics.Bitmap
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSession
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionSourceType
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionResult
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.PreSaveHeaderRecognitionSeed
import com.rafaelpaula.beamdocs.documents.ui.contract.PreSaveHeaderRecognitionSource

/**
 * What the pending-scan session shows and the status rules behind it. Kept apart
 * from the view model: these are the session's vocabulary, and both the route and
 * its tests read them without going through the view model at all.
 */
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

internal fun PendingScanSession.toUiModel(): PostScanReviewSessionSummary =
    PostScanReviewSessionSummary(
        sessionId = sessionId,
        sourceType = sourceType,
        displayName = displayName,
        pageCount = pageCount,
        requiresSignature = requiresSignature,
        status = status,
        documentId = documentId
    )

internal fun PendingScanSessionStatus.isReviewDisplayable(): Boolean =
    this == PendingScanSessionStatus.READY_FOR_REVIEW ||
        this == PendingScanSessionStatus.FINALIZING ||
        this == PendingScanSessionStatus.FINALIZED ||
        this == PendingScanSessionStatus.FINALIZE_FAILED

internal fun PendingScanSessionStatus.toReviewMode(): PostScanReviewSessionMode =
    when (this) {
        PendingScanSessionStatus.READY_FOR_REVIEW -> PostScanReviewSessionMode.ReadyForReview
        PendingScanSessionStatus.FINALIZING -> PostScanReviewSessionMode.Finalizing
        PendingScanSessionStatus.FINALIZED -> PostScanReviewSessionMode.Finalized
        PendingScanSessionStatus.FINALIZE_FAILED -> PostScanReviewSessionMode.FinalizeFailed
        PendingScanSessionStatus.CREATING,
        PendingScanSessionStatus.DISCARDED -> PostScanReviewSessionMode.WaitingForLaterSlice
    }

internal fun PostScanReviewSessionPreview.isStable(): Boolean =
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

internal fun PendingScanSessionStatus.canReuseStagedPreview(): Boolean =
    shouldRenderStagedPreview() ||
        this == PendingScanSessionStatus.FINALIZED

internal fun PendingScanSessionStatus.shouldStartStagedPreSaveHeaderRecognition(): Boolean =
    this == PendingScanSessionStatus.READY_FOR_REVIEW ||
        this == PendingScanSessionStatus.FINALIZING
