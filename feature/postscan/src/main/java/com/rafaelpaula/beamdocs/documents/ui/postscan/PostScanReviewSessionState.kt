package com.rafaelpaula.beamdocs.documents.ui.postscan

import android.graphics.Bitmap
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSession
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionSourceType
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionResult
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.PreSaveHeaderRecognitionSeed
import com.rafaelpaula.beamdocs.documents.ui.contract.PreSaveHeaderRecognitionSource
import com.rafaelpaula.beamdocs.documents.domain.model.StagedPreviewSource
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerPageSlot
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerUiState

/**
 * What the pending-scan session shows and the status rules behind it. Kept apart
 * from the view model: these are the session's vocabulary, and both the route and
 * its tests read them without going through the view model at all.
 */
data class PostScanReviewSessionUiState(
    val isLoading: Boolean = true,
    val session: PostScanReviewSessionSummary? = null,
    val preview: PdfViewerUiState = PdfViewerUiState(),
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

/**
 * What the session screen should do with staging right now.
 *
 * The decision is a pure function of the status and the data layer's answer about the source, so
 * it can be read - and tested - without a renderer, a session or a coroutine.
 */
sealed interface StagedPreviewPlan {
    /** Open the staged PDF and keep it open: pages on demand, paging available. */
    data class Held(val pdfPath: String) : StagedPreviewPlan

    /** Open, render page one, close. No paging, and nothing left holding the file. */
    data class OneShot(val pdfPath: String) : StagedPreviewPlan

    /** Leave the surface exactly as it is, and close any held session without clearing it. */
    data object KeepRendered : StagedPreviewPlan

    /** Read nothing and show loading: the source exists but finalization may be consuming it. */
    data object Wait : StagedPreviewPlan

    /** There is no staged file at all. That is an error, not a wait. */
    data object Unavailable : StagedPreviewPlan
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

/**
 * The rule from the plan, in one place.
 *
 * A held session is only ever opened over a source the data layer calls stable, because that is
 * the shape promotion leaves in place. A consumable source is never opened while finalization can
 * be running over it - shortening the read would only make the collision rarer - so it waits, and
 * a page that has already settled - rendered or failed - is kept rather than re-read.
 */
internal fun stagedPreviewPlan(
    status: PendingScanSessionStatus,
    source: StagedPreviewSource,
    hasSettledPage: Boolean
): StagedPreviewPlan = when {
    // FINALIZED, CREATING and DISCARDED never touch staging again.
    !status.shouldRenderStagedPreview() -> StagedPreviewPlan.KeepRendered
    hasSettledPage -> StagedPreviewPlan.KeepRendered
    source is StagedPreviewSource.Stable ->
        if (status == PendingScanSessionStatus.FINALIZING) {
            StagedPreviewPlan.OneShot(source.pdfPath)
        } else {
            StagedPreviewPlan.Held(source.pdfPath)
        }
    source is StagedPreviewSource.Consumable -> StagedPreviewPlan.Wait
    else -> StagedPreviewPlan.Unavailable
}

/**
 * Whether the surface has already settled on an answer for some page. A failed page counts: the
 * user retries it from the surface, and re-opening the staged file behind their back is exactly
 * what the availability rule forbids.
 */
internal fun PdfViewerUiState.hasSettledPage(): Boolean =
    slots.values.any { it is PdfViewerPageSlot.Ready || it is PdfViewerPageSlot.Error }

/**
 * The page the handover curtain may freeze on: the visible one, and only once it has rendered.
 *
 * `null` means "not yet" - never page one. A curtain showing page one while the review opens on
 * page three is precisely the jump the handover exists to prevent, so the caller keeps the live
 * surface until a page the user is actually on has an image.
 */
internal fun PdfViewerUiState.handoffPageIndex(): Int? =
    visiblePage.takeIf { slots[it] is PdfViewerPageSlot.Ready }

internal fun PdfViewerUiState.renderedBitmap(pageIndex: Int): Bitmap? =
    (slots[pageIndex] as? PdfViewerPageSlot.Ready)?.bitmap

/**
 * The snapshot the curtain holds, or `null` while there is nothing consistent to hold.
 *
 * The three values are produced together and never separately: the bitmap of page N, the number N,
 * and the count it is out of. Anything else would let the curtain, its counter and the review's
 * first page disagree.
 */
internal fun PostScanReviewSessionUiState.handoffPreview(): PostScanHandoffPreview? {
    val pageIndex = preview.handoffPageIndex() ?: return null
    val bitmap = preview.renderedBitmap(pageIndex) ?: return null
    return PostScanHandoffPreview(
        bitmap = bitmap,
        pageIndex = pageIndex,
        pageCount = preview.pageCount.takeIf { it > 0 }
            ?: session?.pageCount?.coerceAtLeast(1)
            ?: 1,
        documentName = session?.displayName.orEmpty()
    )
}

/**
 * The curtain's surface state: one page, already rendered, at the number it was on.
 *
 * It opens nothing and reads no file. The curtain is a still of the transition, so its only job is
 * to put the bitmap the confirmation screen already produced on the same surface, at the same page
 * number the review will start on.
 *
 * No scroll request: the page is known before the surface first composes, so the pager starts on it
 * rather than being moved there afterwards.
 */
internal fun postScanHandoffViewerState(
    pageIndex: Int,
    pageCount: Int,
    slot: PdfViewerPageSlot
): PdfViewerUiState {
    val pages = pageCount.coerceAtLeast(1)
    val page = pageIndex.coerceIn(0, pages - 1)
    return PdfViewerUiState(
        pageCount = pages,
        visiblePage = page,
        slots = mapOf(page to slot)
    )
}

/**
 * The frozen frame the handover carries from the confirmation screen to the finished review, and
 * the same shape the import path builds for a scan that has no session yet.
 */
data class PostScanHandoffPreview(
    val bitmap: Bitmap,
    val pageIndex: Int,
    val pageCount: Int,
    /**
     * What the review will call this document. The curtain draws the same form, so without it the
     * name field had to show something - and what it showed was the screen's own title, which reads
     * as a document called "Review document".
     */
    val documentName: String
)

internal fun PostScanReviewSessionMode.showsReviewContent(): Boolean =
    this == PostScanReviewSessionMode.ReadyForReview ||
        this == PostScanReviewSessionMode.Finalizing ||
        this == PostScanReviewSessionMode.Finalized ||
        this == PostScanReviewSessionMode.FinalizeFailed

internal fun PendingScanSessionStatus.shouldRenderStagedPreview(): Boolean =
    this == PendingScanSessionStatus.READY_FOR_REVIEW ||
        this == PendingScanSessionStatus.FINALIZING ||
        this == PendingScanSessionStatus.FINALIZE_FAILED

/**
 * The states in which nothing is consuming the staged file, so a held session may stay open.
 * Once finalization is running the descriptor goes, even though the rendered page stays visible.
 */
internal fun PendingScanSessionStatus.holdsStagedPreviewOpen(): Boolean =
    this == PendingScanSessionStatus.READY_FOR_REVIEW ||
        this == PendingScanSessionStatus.FINALIZE_FAILED

internal fun PendingScanSessionStatus.shouldStartStagedPreSaveHeaderRecognition(): Boolean =
    this == PendingScanSessionStatus.READY_FOR_REVIEW ||
        this == PendingScanSessionStatus.FINALIZING
