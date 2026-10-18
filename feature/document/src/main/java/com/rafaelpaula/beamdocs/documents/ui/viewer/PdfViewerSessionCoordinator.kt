package com.rafaelpaula.beamdocs.documents.ui.viewer

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.PdfPageOpenResult
import com.rafaelpaula.beamdocs.core.file.PdfPageRenderPriority
import com.rafaelpaula.beamdocs.core.file.PdfPageResult
import com.rafaelpaula.beamdocs.core.file.PdfViewerSessionError
import dagger.hilt.android.scopes.ViewModelScoped
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerPageScrollRequest
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerPageSlot
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerUiState

/**
 * One session owner for one viewer route. Its Hilt ViewModel scope is consumed only by
 * [PdfViewerViewModel], so a NavBackStackEntry has one coordinator that survives rotation and
 * closes idempotently when that entry is cleared. Renderer and cache ownership remain in storage.
 */
@ViewModelScoped
class PdfViewerSessionCoordinator @Inject constructor(
    private val pageLoader: PdfViewerPageLoader,
    dispatchers: CoroutineDispatchers
) {
    internal constructor(pageLoader: PdfViewerPageLoader) : this(
        pageLoader,
        CoroutineDispatchers(Dispatchers.Main, Dispatchers.Main, Dispatchers.Main)
    )

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.main)
    private val _uiState = MutableStateFlow(PdfViewerUiState())
    val uiState: StateFlow<PdfViewerUiState> = _uiState.asStateFlow()

    private var activeDocument: ActiveViewerDocument? = null
    private var visibleRenderJob: Job? = null
    private var preloadJob: Job? = null
    private var prefetchJob: Job? = null
    private var restoreRequest: ViewerRestoreRequest? = null
    private var lastTargetWidthPx = DEFAULT_TARGET_WIDTH_PX
    private val renderedPageWidths = mutableMapOf<Int, Int>()
    private val pendingRenderWidths = mutableMapOf<Int, Int>()
    private var sessionGeneration = 0L
    private var pageScrollRequestId = 0L
    private var resolutionGeneration = 0L
    private var isClosed = false

    val activeDocumentId: Long?
        get() = activeDocument?.documentId

    /** The width pages were last rendered for, so a reopen renders them the same. */
    val targetWidthPx: Int
        get() = lastTargetWidthPx

    fun beginDocumentResolution(): Long = ++resolutionGeneration

    fun isCurrentDocumentResolution(generation: Long): Boolean =
        generation == resolutionGeneration && !isClosed

    fun showOpenFailure() {
        if (!isClosed) _uiState.value = PdfViewerUiState(viewerError = PdfViewerSessionError.OPEN_FAILED)
    }

    /**
     * [resolveAgain] is asked once when the resolved path no longer opens: a save or a restore that
     * committed after the path was resolved retires the file it named. A different path for the
     * same document is opened instead, without asking again; anything else shows the open error.
     */
    fun openDocument(
        document: PdfViewerDocument,
        initialPage: Int,
        targetWidthPx: Int,
        initialRenderPriority: PdfPageRenderPriority = PdfPageRenderPriority.VISIBLE,
        resolveAgain: (suspend () -> PdfViewerDocument?)? = null
    ) {
        if (isClosed) return
        lastTargetWidthPx = targetWidthPx
        preloadJob?.cancel()
        val current = activeDocument
        if (current?.documentId == document.id && current.pdfPath == document.pdfPath) {
            val restoredPage = initialPage.coerceFor(_uiState.value.pageCount)
            _uiState.value = _uiState.value.copy(
                documentTitle = document.displayName,
                thumbnailUri = document.thumbnailUri,
                visiblePage = restoredPage,
                pageScrollRequest = nextPageScrollRequest(restoredPage)
            )
            renderPage(restoredPage, targetWidthPx, PdfPageRenderPriority.VISIBLE)
            scheduleAdjacentPrefetch(restoredPage, targetWidthPx)
            return
        }

        val generation = nextSessionGeneration()
        activeDocument = ActiveViewerDocument(document.id, document.pdfPath, generation)
        visibleRenderJob?.cancel()
        prefetchJob?.cancel()
        renderedPageWidths.clear()
        pendingRenderWidths.clear()
        _uiState.value = PdfViewerUiState(
            documentTitle = document.displayName,
            thumbnailUri = document.thumbnailUri,
            isSessionOpening = true,
            visiblePage = initialPage
        )
        scope.launch {
            when (val openResult = traceViewerSection("PdfWorkspace.Open.IO") {
                pageLoader.openDocument(document.id, document.pdfPath)
            }) {
                is PdfPageOpenResult.Error -> {
                    if (!isCurrentDocument(document.id, document.pdfPath, generation)) return@launch
                    val replacement = resolveAgain
                        ?.takeIf { openResult.error == PdfViewerSessionError.SOURCE_UNAVAILABLE }
                        ?.invoke()
                    if (!isCurrentDocument(document.id, document.pdfPath, generation)) return@launch
                    if (replacement != null && replacement.id == document.id && replacement.pdfPath != document.pdfPath) {
                        openDocument(replacement, initialPage, targetWidthPx, initialRenderPriority)
                    } else {
                        _uiState.value = PdfViewerUiState(viewerError = openResult.error)
                    }
                }
                is PdfPageOpenResult.Success -> {
                    if (!isCurrentDocument(document.id, document.pdfPath, generation)) {
                        pageLoader.closeViewerSession(document.id)
                        return@launch
                    }
                    val restoredPage = initialPage.coerceFor(openResult.pageCount)
                    _uiState.value = _uiState.value.copy(
                        pageCount = openResult.pageCount,
                        visiblePage = restoredPage,
                        isSessionOpening = false,
                        viewerError = null,
                        pageScrollRequest = nextPageScrollRequest(restoredPage),
                        slots = pageSlots(openResult.pageCount, restoredPage)
                    )
                    renderPage(restoredPage, targetWidthPx, initialRenderPriority)
                    scheduleAdjacentPrefetch(restoredPage, targetWidthPx)
                }
            }
        }
    }

    fun onVisiblePageChanged(pageIndex: Int, targetWidthPx: Int) {
        if (pageIndex !in 0 until _uiState.value.pageCount) return
        lastTargetWidthPx = targetWidthPx
        _uiState.value = _uiState.value.copy(visiblePage = pageIndex)
        renderPage(pageIndex, targetWidthPx, PdfPageRenderPriority.VISIBLE)
        scheduleAdjacentPrefetch(pageIndex, targetWidthPx)
    }

    fun onPageNeedsRender(pageIndex: Int, targetWidthPx: Int) {
        if (pageIndex !in 0 until _uiState.value.pageCount) return
        lastTargetWidthPx = targetWidthPx
        renderPage(pageIndex, targetWidthPx, PdfPageRenderPriority.ADJACENT_PREFETCH)
    }

    fun retryPage(pageIndex: Int, targetWidthPx: Int) {
        if (pageIndex !in 0 until _uiState.value.pageCount) return
        lastTargetWidthPx = targetWidthPx
        renderPage(pageIndex, targetWidthPx, PdfPageRenderPriority.VISIBLE)
    }

    fun startConditionalPreload(documentId: Long, pdfPath: String, targetWidthPx: Int) {
        if (isClosed) return
        preloadJob?.cancel()
        lastTargetWidthPx = targetWidthPx
        preloadJob = scope.launch {
            delay(PRELOAD_DELAY_MS)
            openDocument(
                document = PdfViewerDocument(documentId, "", "", pdfPath, null, 0),
                initialPage = 0,
                targetWidthPx = targetWidthPx,
                initialRenderPriority = PdfPageRenderPriority.DELAYED_PRELOAD
            )
        }
    }

    fun cancelConditionalPreload() {
        preloadJob?.cancel()
        preloadJob = null
    }

    fun onBackgroundedOrLocked() {
        cancelConditionalPreload()
        closeActiveDocument(preserveRestore = true)
    }

    internal fun consumeRestoreRequest(): ViewerRestoreRequest? =
        restoreRequest?.also { restoreRequest = null }?.takeIf { activeDocument == null }

    fun close() {
        if (isClosed) return
        isClosed = true
        closeActiveDocument(preserveRestore = false)
    }

    private fun renderPage(pageIndex: Int, targetWidthPx: Int, priority: PdfPageRenderPriority) {
        val document = activeDocument ?: return
        if (renderedPageWidths[pageIndex] == targetWidthPx && _uiState.value.slots[pageIndex] is PdfViewerPageSlot.Ready) return
        if (pendingRenderWidths[pageIndex] == targetWidthPx) return
        if (priority == PdfPageRenderPriority.VISIBLE) {
            visibleRenderJob?.cancel()
            pendingRenderWidths.clear()
        }
        pendingRenderWidths[pageIndex] = targetWidthPx
        if (_uiState.value.slots[pageIndex] !is PdfViewerPageSlot.Ready) {
            _uiState.value = _uiState.value.withSlot(pageIndex, PdfViewerPageSlot.Loading)
        }
        val job = scope.launch {
            val traceName = if (pageIndex == FIRST_PAGE_INDEX) "PdfRenderer.Page0.Renderer" else "PdfRenderer.Page.Renderer"
            val result = traceViewerSection(traceName) {
                pageLoader.renderPage(document.documentId, pageIndex, targetWidthPx, priority)
            }
            if (!isCurrentDocument(document.documentId, document.pdfPath, document.generation)) return@launch
            pendingRenderWidths.remove(pageIndex)
            _uiState.value = when (result) {
                is PdfPageResult.Error -> {
                    renderedPageWidths.remove(pageIndex)
                    _uiState.value.withSlot(pageIndex, PdfViewerPageSlot.Error(result.error))
                }
                is PdfPageResult.Ready -> {
                    renderedPageWidths[pageIndex] = targetWidthPx
                    _uiState.value.withSlot(pageIndex, PdfViewerPageSlot.Ready(result.bitmap))
                }
                is PdfPageResult.SessionError -> {
                    renderedPageWidths.remove(pageIndex)
                    _uiState.value.copy(viewerError = result.error)
                }
            }
        }
        if (priority == PdfPageRenderPriority.VISIBLE) visibleRenderJob = job
    }

    private fun scheduleAdjacentPrefetch(pageIndex: Int, targetWidthPx: Int) {
        val document = activeDocument ?: return
        prefetchJob?.cancel()
        prefetchJob = scope.launch { pageLoader.prefetchAdjacent(document.documentId, pageIndex, targetWidthPx) }
    }

    private fun closeActiveDocument(preserveRestore: Boolean) {
        val document = activeDocument ?: return
        restoreRequest = if (preserveRestore) ViewerRestoreRequest(document.documentId, _uiState.value.visiblePage, lastTargetWidthPx) else null
        activeDocument = null
        visibleRenderJob?.cancel()
        prefetchJob?.cancel()
        renderedPageWidths.clear()
        pendingRenderWidths.clear()
        scope.launch {
            if (preserveRestore) pageLoader.purgeSensitiveArtifacts() else pageLoader.closeViewerSession(document.documentId)
        }
        _uiState.value = if (preserveRestore) {
            _uiState.value.copy(slots = emptyMap(), isSessionOpening = false, viewerError = null)
        } else PdfViewerUiState()
    }

    private fun Int.coerceFor(pageCount: Int): Int = if (pageCount > 0) coerceIn(0, pageCount - 1) else this
    private fun pageSlots(pageCount: Int, loadingPage: Int): Map<Int, PdfViewerPageSlot> =
        (0 until pageCount).associateWith { if (it == loadingPage) PdfViewerPageSlot.Loading else PdfViewerPageSlot.Empty }
    private fun PdfViewerUiState.withSlot(pageIndex: Int, slot: PdfViewerPageSlot) = copy(slots = slots + (pageIndex to slot))
    private fun nextSessionGeneration() = ++sessionGeneration
    private fun nextPageScrollRequest(pageIndex: Int) = PdfViewerPageScrollRequest(++pageScrollRequestId, pageIndex)
    private fun isCurrentDocument(documentId: Long, pdfPath: String, generation: Long) =
        activeDocument == ActiveViewerDocument(documentId, pdfPath, generation) && !isClosed

    internal data class ViewerRestoreRequest(val documentId: Long, val visiblePage: Int, val targetWidthPx: Int)
    private data class ActiveViewerDocument(val documentId: Long, val pdfPath: String, val generation: Long)

    private companion object {
        const val PRELOAD_DELAY_MS = 400L
        const val DEFAULT_TARGET_WIDTH_PX = 1_200
        const val FIRST_PAGE_INDEX = 0
    }
}
