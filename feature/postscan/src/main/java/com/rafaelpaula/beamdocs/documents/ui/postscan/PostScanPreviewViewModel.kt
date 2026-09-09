package com.rafaelpaula.beamdocs.documents.ui.postscan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerPageSlot
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch

/**
 * The saved document of a finished post-scan review, on the shared PDF surface.
 *
 * It owns the coordination the review used to run from a composable: which file is open, how often
 * a failed open is retried, and when the descriptor goes. The screen only reports what the user
 * did. [PostScanPreviewSessionOwner] is the same owner the pending-session screen uses - the file
 * differs, the lifecycle does not.
 */
@HiltViewModel
class PostScanPreviewViewModel @Inject constructor(
    private val previewSession: PostScanPreviewSessionOwner
) : ViewModel() {
    val uiState: StateFlow<PdfViewerUiState> = previewSession.uiState

    private var openRequest: OpenRequest? = null
    private var openJob: Job? = null

    /**
     * Opens [pdfPath] at [initialPage], or shows the source as unavailable when there is none.
     *
     * Repeated calls with the same document are ignored: the screen re-runs its effect on every
     * recomposition that changes a key, and reopening would drop the page the user is on.
     * [initialPage] is deliberately not part of that identity - it is where the review *starts*,
     * not a page the caller may move it to afterwards.
     */
    fun openDocument(pdfPath: String?, pageCount: Int, initialPage: Int) {
        if (pdfPath == null) {
            openRequest = null
            previewSession.showSourceUnavailable()
            return
        }
        val request = OpenRequest(pdfPath, pageCount, initialPage)
        if (openRequest?.sameDocumentAs(request) == true) return
        start(request)
    }

    /**
     * Retry, from the page the user pressed it on.
     *
     * An open session just renders the page again. Without one there is nothing to render *on*, so
     * the whole open is attempted again - including its backoff, because the reason a saved
     * document fails to open is the same one it always was: the file may still be landing.
     */
    fun retryPage(pageIndex: Int, targetWidthPx: Int) {
        if (previewSession.isOpen) {
            previewSession.retryPage(pageIndex, targetWidthPx)
            return
        }
        val request = openRequest ?: return
        start(request.copy(initialPage = pageIndex))
    }

    fun onVisiblePageChanged(pageIndex: Int, targetWidthPx: Int) =
        previewSession.onVisiblePageChanged(pageIndex, targetWidthPx)

    fun onPageNeedsRender(pageIndex: Int, targetWidthPx: Int) =
        previewSession.onPageNeedsRender(pageIndex, targetWidthPx)

    private fun start(request: OpenRequest) {
        openRequest = request
        openJob?.cancel()
        openJob = viewModelScope.launch { openWithRetries(request) }
    }

    /**
     * F11's retry loop, moved out of Compose unchanged: three attempts, 150 ms then 400 ms. A
     * document that is still being copied after an import needs a second look, and a genuinely
     * broken file must not be reopened forever.
     */
    private suspend fun openWithRetries(request: OpenRequest) {
        var attempt = 1
        while (true) {
            previewSession.openHeld(
                pdfPath = request.pdfPath,
                pageCount = request.pageCount,
                initialPage = request.initialPage
            )
            val result = awaitAttemptResult()
            if (!shouldRetryPreview(attempt, result)) return
            delay(postScanPreviewRetryDelayMillis(attempt))
            attempt++
        }
    }

    /**
     * Waits for the attempt to answer - opened and rendered, failed to open, or failed to render.
     *
     * The page it watches is the one the owner settled on rather than the one that was asked for:
     * the stored page count can be wrong, and the owner clamps to what the file actually has.
     */
    private suspend fun awaitAttemptResult(): PostScanPreviewAttemptResult =
        uiState
            .mapNotNull { state -> state.attemptResult(state.visiblePage) }
            .first()

    override fun onCleared() {
        previewSession.close()
        super.onCleared()
    }

    private data class OpenRequest(
        val pdfPath: String,
        val pageCount: Int,
        val initialPage: Int
    ) {
        /**
         * The file, and only the file. The page count arrives from a row that is reloaded several
         * times right after finalization, and treating each value as a different document
         * restarted the open underneath a render that was already running - whose result is then
         * dropped, with nothing left to schedule another.
         */
        fun sameDocumentAs(other: OpenRequest): Boolean = pdfPath == other.pdfPath
    }
}

/** What one open-and-render attempt produced, or `null` while it has not produced anything yet. */
internal fun PdfViewerUiState.attemptResult(pageIndex: Int): PostScanPreviewAttemptResult? = when {
    viewerError != null -> PostScanPreviewAttemptResult.OPEN_FAILED
    slots[pageIndex] is PdfViewerPageSlot.Error -> PostScanPreviewAttemptResult.RENDER_FAILED
    slots[pageIndex] is PdfViewerPageSlot.Ready -> PostScanPreviewAttemptResult.SUCCESS
    else -> null
}
