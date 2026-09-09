package com.rafaelpaula.beamdocs.documents.ui.postscan

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.PdfViewerPageRenderResult
import com.rafaelpaula.beamdocs.core.file.PdfViewerSession
import com.rafaelpaula.beamdocs.core.file.PdfViewerSessionError
import com.rafaelpaula.beamdocs.core.file.PdfViewerSessionGateway
import com.rafaelpaula.beamdocs.core.file.PdfViewerSessionOpenResult
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerPageScrollRequest
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerPageSlot
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerUiState
import dagger.hilt.android.scopes.ViewModelScoped
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The PDF post-scan is reviewing, opened and rendered: the staged file before finalization and the
 * saved document after it.
 *
 * One owner for both, because the two differ in which file is opened and in nothing else. It
 * exists so post-scan can show the shared PDF surface instead of a single bitmap, and so the thing
 * that has to be closed before finalization starts is an object with a lifecycle rather than a
 * fire-and-forget render. Two ways in:
 *
 * - [openHeld] keeps the session open and renders pages on demand, which is what paging needs;
 * - [renderFirstPageOnce] opens, renders page one and closes immediately - the narrow read that is
 *   still safe once finalization is running over a source promotion leaves in place.
 *
 * [release] is the ordering guarantee the finalize seam depends on: no new render starts, the
 * in-flight one is cancelled and waited out, and only then is the descriptor closed. Calling it
 * twice is harmless, and it never throws. It lets go of the file without ending the owner - a
 * failed finalization is reviewable again. [close] is the one that ends it, from `onCleared`.
 */
@ViewModelScoped
class PostScanPreviewSessionOwner @Inject constructor(
    private val gateway: PdfViewerSessionGateway,
    dispatchers: CoroutineDispatchers
) {
    private val scope = CoroutineScope(SupervisorJob() + dispatchers.main)
    private val _uiState = MutableStateFlow(PdfViewerUiState())
    val uiState: StateFlow<PdfViewerUiState> = _uiState.asStateFlow()

    /**
     * Teardown outlives the scope it tears down, so it cannot live in [scope]. One coroutine, which
     * ends the scope with it - see [close].
     */
    private val cleanupScope = CoroutineScope(SupervisorJob() + dispatchers.io)

    private var session: PdfViewerSession? = null
    private var openJob: Job? = null

    /**
     * *Every* render that has been started and not yet finished, not just the newest one.
     *
     * A superseded render is cancelled, but `PdfRenderer.Page.render` has no suspension point, so
     * cancellation only lands once the blocking call returns. Keeping a single `renderJob` meant
     * the drain joined the newest job - which usually cancels at once, waiting on the session's
     * own mutex - and closed the descriptor while the *previous* render was still inside it.
     */
    private val renderJobs = mutableSetOf<Job>()
    private var generation = 0L
    private var isClosed = false

    /**
     * Ids for [PdfViewerPageScrollRequest]. Setting `visiblePage` is not enough to move the pager:
     * it composes before the file is open, reads its initial page once, and then reports the page
     * *it* is on back through `onVisiblePageChanged` - which would overwrite the handed page with
     * zero. A scroll request is what the shared surface acts on, and it suppresses that report
     * until it has acted. `PdfViewerSessionCoordinator` drives Detail the same way.
     */
    private var pageScrollRequestId = 0L

    /** Whether a held session is currently open. The seam reads it to decide what to wait for. */
    val isOpen: Boolean
        get() = session != null || openJob?.isActive == true

    suspend fun openHeld(pdfPath: String, pageCount: Int, initialPage: Int) {
        if (isClosed) return
        val currentGeneration = startAttempt(pageCount, initialPage)
        openJob = scope.launch {
            when (val opened = openSession(pdfPath)) {
                is PdfViewerSessionOpenResult.Error -> failAttempt(currentGeneration, opened.error)
                is PdfViewerSessionOpenResult.Success -> {
                    if (currentGeneration != generation || isClosed) {
                        closeQuietly(opened.session)
                        return@launch
                    }
                    session = opened.session
                    // The file decides how many pages there are; the count the caller passed came
                    // from a row and can be wrong, so the page is asked for again against the real
                    // one and the pager is sent there.
                    val page = initialPage.coerceIn(0, opened.session.pageCount - 1)
                    _uiState.value = _uiState.value.copy(
                        pageCount = opened.session.pageCount,
                        visiblePage = page,
                        isSessionOpening = false,
                        viewerError = null,
                        pageScrollRequest = nextPageScrollRequest(page)
                    )
                    renderPage(page, POST_SCAN_PREVIEW_RENDER_WIDTH)
                }
            }
        }
    }

    /**
     * One page, one descriptor, no paging. The session is closed inside the same coroutine that
     * opened it, so nothing is left holding the staging file if the caller stops waiting.
     */
    suspend fun renderFirstPageOnce(pdfPath: String, pageCount: Int) {
        if (isClosed) return
        val currentGeneration = startAttempt(pageCount, initialPage = FIRST_PAGE)
        openJob = scope.launch {
            when (val opened = openSession(pdfPath)) {
                is PdfViewerSessionOpenResult.Error -> failAttempt(currentGeneration, opened.error)
                is PdfViewerSessionOpenResult.Success -> try {
                    val rendered = opened.session.renderPage(FIRST_PAGE, POST_SCAN_PREVIEW_RENDER_WIDTH)
                    if (currentGeneration != generation || isClosed) return@launch
                    _uiState.value = _uiState.value
                        .copy(
                            pageCount = opened.session.pageCount,
                            isSessionOpening = false,
                            viewerError = null
                        )
                        .withSlot(FIRST_PAGE, rendered.toSlot())
                } finally {
                    closeQuietly(opened.session)
                }
            }
        }
    }

    fun onVisiblePageChanged(pageIndex: Int, targetWidthPx: Int) {
        if (pageIndex !in 0 until _uiState.value.pageCount) return
        _uiState.value = _uiState.value.copy(visiblePage = pageIndex)
        renderPage(pageIndex, targetWidthPx)
    }

    fun onPageNeedsRender(pageIndex: Int, targetWidthPx: Int) {
        if (_uiState.value.slots[pageIndex] is PdfViewerPageSlot.Ready) return
        renderPage(pageIndex, targetWidthPx)
    }

    /**
     * Renders [pageIndex] again on the session that is already open.
     *
     * It deliberately does nothing when there is none. A one-shot read closes its own descriptor,
     * and reopening the staged file is not this object's decision: only the caller knows whether
     * the source is still allowed to be read at all. See the retry path in the view model.
     */
    fun retryPage(pageIndex: Int, targetWidthPx: Int) = renderPage(pageIndex, targetWidthPx)

    /**
     * Stop, drain, close - in that order.
     *
     * The cancelled renders are *joined*, not merely cancelled: `PdfRenderer.Page.render` has no
     * suspension point inside it, so cancellation lands after that call returns. Joining is what
     * makes "the descriptor is closed" true rather than likely, which is the whole reason
     * finalization waits for this.
     */
    suspend fun release(keepRenderedPages: Boolean = false) {
        if (isClosed) return
        drainAndCloseSession()
        // Keeping the pages is what stops the surface blinking when finalization takes the file
        // away: the descriptor is gone, the bitmap the user is looking at is not.
        _uiState.value = if (keepRenderedPages) {
            _uiState.value.copy(isSessionOpening = false)
        } else {
            PdfViewerUiState()
        }
    }

    /**
     * Invalidate, cancel, join, close. The single place a descriptor is given up, so a reopen over
     * a new source gets exactly the guarantee [release] gives.
     */
    private suspend fun drainAndCloseSession() {
        generation++
        val pending = renderJobs.toList() + listOfNotNull(openJob)
        val open = session
        session = null
        openJob = null
        renderJobs.clear()
        pending.forEach(Job::cancel)
        withContext(NonCancellable) {
            pending.forEach { it.join() }
            open?.let(::closeQuietly)
        }
    }

    /** There is no staged file to open at all, which the surface shows as an error. */
    fun showSourceUnavailable() {
        _uiState.value = PdfViewerUiState(viewerError = PdfViewerSessionError.SOURCE_UNAVAILABLE)
    }

    /**
     * The last exit, from `onCleared`, where nothing may suspend any more.
     *
     * Leaving the screen is not a reason to close a descriptor underneath a running render, so the
     * drain is the same one every other path takes - it just cannot be awaited here. It runs on
     * [cleanupScope], which exists for this and nothing else: one coroutine, and both scopes end
     * with it.
     */
    fun close() {
        if (isClosed) return
        isClosed = true
        generation++
        val pending = renderJobs.toList() + listOfNotNull(openJob)
        val open = session
        session = null
        openJob = null
        renderJobs.clear()
        pending.forEach(Job::cancel)
        cleanupScope.launch {
            pending.forEach { it.join() }
            open?.let(::closeQuietly)
            scope.cancel()
        }.invokeOnCompletion { cleanupScope.cancel() }
        _uiState.value = PdfViewerUiState()
    }

    private suspend fun startAttempt(pageCount: Int, initialPage: Int): Long {
        // A new source is still a descriptor handover, so it drains exactly like a release does.
        drainAndCloseSession()
        val currentGeneration = generation
        val pages = pageCount.coerceAtLeast(1)
        val page = initialPage.coerceIn(0, pages - 1)
        _uiState.value = PdfViewerUiState(
            pageCount = pages,
            visiblePage = page,
            isSessionOpening = true,
            // Sent while the file is still opening, not only once it is open: the page count is
            // already known here, so the pager is already live and would otherwise report page one
            // back at us before the session exists.
            pageScrollRequest = nextPageScrollRequest(page),
            slots = mapOf(page to PdfViewerPageSlot.Loading)
        )
        return currentGeneration
    }

    private suspend fun openSession(pdfPath: String): PdfViewerSessionOpenResult =
        gateway.openSession(pdfPath = pdfPath, purpose = ReadablePdfPurpose.POST_SCAN_PREVIEW)

    private fun nextPageScrollRequest(pageIndex: Int) =
        PdfViewerPageScrollRequest(++pageScrollRequestId, pageIndex)

    private fun failAttempt(currentGeneration: Long, error: PdfViewerSessionError) {
        if (currentGeneration != generation || isClosed) return
        _uiState.value = PdfViewerUiState(viewerError = error)
    }

    private fun renderPage(pageIndex: Int, targetWidthPx: Int) {
        val open = session ?: return
        if (isClosed) return
        val currentGeneration = generation
        // Superseded work is cancelled but not forgotten - the drain still has to outlive it.
        // Finished jobs are pruned here rather than from a completion handler, which would mutate
        // the set off the main thread.
        renderJobs.removeAll(Job::isCompleted)
        renderJobs.forEach(Job::cancel)
        if (_uiState.value.slots[pageIndex] !is PdfViewerPageSlot.Ready) {
            _uiState.value = _uiState.value.withSlot(pageIndex, PdfViewerPageSlot.Loading)
        }
        renderJobs += scope.launch {
            val result = open.renderPage(pageIndex, renderWidthPx(targetWidthPx))
            // A finished render is never thrown away. `PdfRenderer.Page.render` has no suspension
            // point, so by the time it returns the page exists - but this coroutine was very likely
            // cancelled meanwhile by the next render, and resuming a cancelled coroutine skips the
            // write. The renderer's own log then says `status=ready` for a page the surface still
            // shows as loading, with nothing scheduled to render it again.
            //
            // The generation check stays inside: a superseded *attempt* is a different file, and
            // that result really must be dropped.
            withContext(NonCancellable) {
                if (currentGeneration == generation && !isClosed) {
                    _uiState.value = _uiState.value.withSlot(pageIndex, result.toSlot())
                }
            }
        }
    }

    /**
     * The layout may ask for less than the policy width, never for more: PostScan's first render
     * is measured at [POST_SCAN_PREVIEW_RENDER_WIDTH], and sharing Detail's surface is not a
     * reason to raise it.
     */
    private fun renderWidthPx(targetWidthPx: Int): Int =
        targetWidthPx.coerceIn(1, POST_SCAN_PREVIEW_RENDER_WIDTH)

    private fun closeQuietly(open: PdfViewerSession) {
        runCatching { open.close() }
    }

    private fun PdfViewerPageRenderResult.toSlot(): PdfViewerPageSlot = when (this) {
        is PdfViewerPageRenderResult.Ready -> PdfViewerPageSlot.Ready(bitmap)
        is PdfViewerPageRenderResult.Error -> PdfViewerPageSlot.Error(error)
    }

    private fun PdfViewerUiState.withSlot(pageIndex: Int, slot: PdfViewerPageSlot) =
        copy(slots = slots + (pageIndex to slot))

    private companion object {
        const val FIRST_PAGE = 0
    }
}
