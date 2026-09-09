package com.rafaelpaula.beamdocs.documents.ui.postscan.content

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafaelpaula.beamdocs.core.ui.debug.DebugTimelineLogger
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.postscan.POST_SCAN_PREVIEW_RENDER_WIDTH
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanPreviewViewModel
import com.rafaelpaula.beamdocs.documents.ui.postscan.attemptResult
import com.rafaelpaula.beamdocs.documents.ui.postscan.postScanInitialPreviewPage
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerUiState
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceCallbacks

private const val POST_SCAN_READY_FRAME_DELAY_COUNT = 3

/** The saved document on the shared PDF surface, and the way back into its session. */
internal data class PostScanReviewPreview(
    val state: PdfViewerUiState,
    val callbacks: PdfWorkspaceCallbacks
)

/**
 * Binds the review to [PostScanPreviewViewModel] and reports readiness to the host.
 *
 * What is left here is lifecycle wiring only: which document to open, where to open it, and when
 * the host may lift its curtain. The render loop, the attempt counter and the backoff live in the
 * view model - a composable that recomposes for unrelated reasons is no place to count attempts.
 *
 * The preview opens the artifact path the data layer resolved, never the stored column value
 * (slice 4C-3); `null` means there is nothing to open.
 */
@Composable
internal fun rememberPostScanReviewPreview(
    document: DocumentDetailUiModel,
    isSaving: Boolean,
    initialPage: Int,
    previewViewModel: PostScanPreviewViewModel,
    onReady: () -> Unit
): PostScanReviewPreview {
    val state by previewViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(document.id, document.pdfPath, document.pageCount, initialPage) {
        previewViewModel.openDocument(
            pdfPath = document.pdfPath,
            pageCount = document.pageCount,
            initialPage = postScanInitialPreviewPage(initialPage, document.pageCount)
        )
    }

    // Ready means "this preview has stopped changing", not "it rendered": a page that failed is an
    // answer too, and the host may not wait for one that will never come.
    val hasAnswer = state.attemptResult(state.visiblePage) != null
    // Latched, and this is not a nicety. The report below waits three frames before it fires, and
    // an effect keyed on a flag that can fall again is cancelled inside that window - the pager
    // moving to a page that has not rendered is enough. The host's curtain has no timeout: it waits
    // for this signal or it waits forever, which is what a long document turned into a dead screen.
    var answered by remember(document.id) { mutableStateOf(false) }
    LaunchedEffect(document.id, hasAnswer) {
        if (hasAnswer) answered = true
    }
    LaunchedEffect(document.id, answered, isSaving) {
        if (isSaving || !answered) return@LaunchedEffect
        repeat(POST_SCAN_READY_FRAME_DELAY_COUNT) {
            withFrameNanos { }
        }
        DebugTimelineLogger.mark(
            "postscan.preview_ready",
            "status" to state.attemptResult(state.visiblePage)?.name.orEmpty(),
            "targetWidthPx" to POST_SCAN_PREVIEW_RENDER_WIDTH
        )
        onReady()
    }

    val callbacks = remember(previewViewModel) {
        PdfWorkspaceCallbacks(
            onVisiblePageChanged = previewViewModel::onVisiblePageChanged,
            onPageNeedsRender = previewViewModel::onPageNeedsRender,
            onRetryPage = previewViewModel::retryPage
        )
    }
    return PostScanReviewPreview(state = state, callbacks = callbacks)
}
