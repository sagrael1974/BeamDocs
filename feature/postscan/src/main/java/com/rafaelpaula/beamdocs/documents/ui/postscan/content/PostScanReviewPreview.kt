package com.rafaelpaula.beamdocs.documents.ui.postscan.content

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import com.rafaelpaula.beamdocs.core.ui.debug.DebugTimelineLogger
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.postscan.POST_SCAN_PREVIEW_RENDER_WIDTH
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanPreviewAttemptResult
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanPreviewViewModel
import com.rafaelpaula.beamdocs.documents.ui.postscan.StagedPdfPreviewResult
import com.rafaelpaula.beamdocs.documents.ui.postscan.postScanPreviewRetryDelayMillis
import com.rafaelpaula.beamdocs.documents.ui.postscan.shouldRetryPreview
import kotlinx.coroutines.delay

private const val POST_SCAN_READY_FRAME_DELAY_COUNT = 3

/** The rendered first page of the staged document, or what is still missing. */
internal data class PostScanReviewPreview(
    val bitmap: Bitmap?
)

/**
 * Renders the first page of the staged PDF and reports readiness to the host.
 *
 * The preview opens the artifact path the data layer resolved, never the stored
 * column value (slice 4C-3). It keys every preview state as the file URI used to,
 * so a document whose file moves still restarts the preview, and `null` means
 * there is nothing to open.
 */
@Composable
internal fun rememberPostScanReviewPreview(
    document: DocumentDetailUiModel,
    isSaving: Boolean,
    previewViewModel: PostScanPreviewViewModel,
    onReady: () -> Unit
): PostScanReviewPreview {
    val previewPdfPath = document.pdfPath
    var previewBitmap by remember(document.id, previewPdfPath) { mutableStateOf<Bitmap?>(null) }
    // Not drawn anywhere: the preview box falls back to the thumbnail or the PDF
    // icon while a render is in flight. It gates the retry loop below.
    var isPreviewLoading by remember(document.id, previewPdfPath) { mutableStateOf(false) }
    var previewAttemptFinished by remember(document.id, previewPdfPath) { mutableStateOf(false) }
    // F11: retry counter (0-based) fed into the render effect's keys, so a failed
    // open/render (file still landing after import) is retried a few times with a
    // short backoff instead of leaving a placeholder for the whole session.
    var previewAttempt by remember(document.id, previewPdfPath) { mutableStateOf(0) }

    LaunchedEffect(document.id, previewPdfPath, isSaving, previewAttempt) {
        if (isSaving || previewBitmap != null) return@LaunchedEffect
        previewAttemptFinished = false
        isPreviewLoading = true
        val result = try {
            when (
                val renderResult = previewPdfPath?.let { path ->
                    previewViewModel.renderFirstPage(path)
                }
            ) {
                is StagedPdfPreviewResult.Ready -> {
                    previewBitmap = renderResult.bitmap
                    PostScanPreviewAttemptResult.SUCCESS
                }
                is StagedPdfPreviewResult.Error -> PostScanPreviewAttemptResult.RENDER_FAILED
                null -> PostScanPreviewAttemptResult.OPEN_FAILED
            }
        } finally {
            isPreviewLoading = false
        }
        // F11: retry a transient failure a few times before falling back to the
        // placeholder, so an import that is still copying eventually renders.
        val attemptNumber = previewAttempt + 1
        if (shouldRetryPreview(attemptNumber, result)) {
            delay(postScanPreviewRetryDelayMillis(attemptNumber))
            previewAttempt = attemptNumber
        } else {
            previewAttemptFinished = true
        }
    }

    LaunchedEffect(document.id, previewBitmap, previewAttemptFinished, isSaving) {
        if (isSaving) return@LaunchedEffect
        val status = when {
            previewBitmap != null -> "bitmap"
            previewAttemptFinished -> "fallback"
            else -> null
        } ?: return@LaunchedEffect
        repeat(POST_SCAN_READY_FRAME_DELAY_COUNT) {
            withFrameNanos { }
        }
        DebugTimelineLogger.mark(
            "postscan.preview_ready",
            "status" to status,
            "targetWidthPx" to POST_SCAN_PREVIEW_RENDER_WIDTH
        )
        onReady()
    }

    return PostScanReviewPreview(bitmap = previewBitmap)
}
