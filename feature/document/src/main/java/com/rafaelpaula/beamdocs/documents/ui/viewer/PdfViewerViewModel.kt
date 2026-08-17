package com.rafaelpaula.beamdocs.documents.ui.viewer

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.core.file.DisplayNameFormatter
import com.rafaelpaula.beamdocs.core.file.PdfPageOpenResult
import com.rafaelpaula.beamdocs.core.file.PdfPageRenderPriority
import com.rafaelpaula.beamdocs.core.file.PdfPageRepository
import com.rafaelpaula.beamdocs.core.file.PdfPageResult
import com.rafaelpaula.beamdocs.core.file.PdfViewerPageRenderError
import com.rafaelpaula.beamdocs.core.file.PdfViewerSessionError
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.components.ViewModelComponent
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PdfViewerViewModel @Inject constructor(
    private val pageLoader: PdfViewerPageLoader,
    private val documentResolver: PdfViewerDocumentResolver
) : ViewModel() {
    private val _uiState = MutableStateFlow(PdfViewerUiState())
    val uiState: StateFlow<PdfViewerUiState> = _uiState.asStateFlow()
    private val _events = Channel<PdfViewerEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var activeDocument: ActiveViewerDocument? = null
    private var activeExternalDocument: PdfViewerDocument? = null
    private var visibleRenderJob: Job? = null
    private var preloadJob: Job? = null
    private var prefetchJob: Job? = null
    private var restoreRequest: ViewerRestoreRequest? = null
    private var lastTargetWidthPx: Int = DEFAULT_TARGET_WIDTH_PX
    private val renderedPageWidths = mutableMapOf<Int, Int>()
    private val pendingRenderWidths = mutableMapOf<Int, Int>()
    private var sessionGeneration: Long = 0L
    private var pageScrollRequestId: Long = 0L

    fun loadDocument(documentId: Long, initialPage: Int = 0, targetWidthPx: Int = DEFAULT_TARGET_WIDTH_PX) {
        preloadJob?.cancel()
        val requestGeneration = nextSessionGeneration()
        viewModelScope.launch {
            traceViewerSection("DocumentWorkspace.RouteDocumentResolve.IO") {
                val document = documentResolver.getDocument(documentId)
                if (requestGeneration != sessionGeneration) return@traceViewerSection
                if (document == null) {
                    activeExternalDocument = null
                    _uiState.value = PdfViewerUiState(viewerError = PdfViewerSessionError.OPEN_FAILED)
                    return@traceViewerSection
                }
                activeExternalDocument = document
                val restoredPage = initialPage.takeUnless { it == 0 && activeDocument?.documentId == documentId }
                    ?: _uiState.value.visiblePage
                openDocument(
                    documentId = document.id,
                    pdfPath = document.pdfPath,
                    initialPage = restoredPage,
                    targetWidthPx = targetWidthPx,
                    title = document.displayName,
                    thumbnailUri = document.thumbnailUri
                )
            }
        }
    }

    /**
     * Opens a document that the caller has already resolved (Detail already read the row via
     * [DocumentsRepository.getDocumentSnapshot]), skipping the second, sequential DB read that
     * [loadDocument] performs through [documentResolver] (F3, plan §5). Also populates
     * [activeExternalDocument] from the passed fields so a revived [Routes.PDF_VIEWER] route would
     * still have share/print/open-externally metadata (§5.3).
     */
    fun openResolvedDocument(
        documentId: Long,
        pdfPath: String,
        displayName: String,
        fileName: String,
        thumbnailUri: String?,
        pageCount: Int,
        initialPage: Int = 0,
        targetWidthPx: Int = DEFAULT_TARGET_WIDTH_PX
    ) {
        activeExternalDocument = PdfViewerDocument(
            id = documentId,
            fileName = fileName,
            displayName = displayName,
            pdfPath = pdfPath,
            thumbnailUri = thumbnailUri,
            pageCount = pageCount
        )
        openDocument(
            documentId = documentId,
            pdfPath = pdfPath,
            initialPage = initialPage,
            targetWidthPx = targetWidthPx,
            title = displayName,
            thumbnailUri = thumbnailUri
        )
    }

    fun openDocument(documentId: Long, pdfPath: String, initialPage: Int = 0, targetWidthPx: Int = DEFAULT_TARGET_WIDTH_PX) {
        openDocument(
            documentId = documentId,
            pdfPath = pdfPath,
            initialPage = initialPage,
            targetWidthPx = targetWidthPx,
            title = null,
            thumbnailUri = null
        )
    }

    private fun openDocument(
        documentId: Long,
        pdfPath: String,
        initialPage: Int,
        targetWidthPx: Int,
        title: String?,
        thumbnailUri: String?
    ) {
        lastTargetWidthPx = targetWidthPx
        preloadJob?.cancel()
        val current = activeDocument
        if (current?.documentId == documentId && current.pdfPath == pdfPath) {
            val currentPageCount = _uiState.value.pageCount
            val restoredPage = if (currentPageCount > 0) {
                initialPage.coerceIn(0, currentPageCount - 1)
            } else {
                initialPage
            }
            _uiState.value = _uiState.value.copy(
                documentTitle = title,
                thumbnailUri = thumbnailUri,
                visiblePage = restoredPage,
                pageScrollRequest = nextPageScrollRequest(restoredPage)
            )
            renderPage(restoredPage, targetWidthPx, PdfPageRenderPriority.VISIBLE)
            scheduleAdjacentPrefetch(restoredPage, targetWidthPx)
            return
        }

        val newGeneration = nextSessionGeneration()
        activeDocument = ActiveViewerDocument(documentId = documentId, pdfPath = pdfPath, generation = newGeneration)
        visibleRenderJob?.cancel()
        prefetchJob?.cancel()
        renderedPageWidths.clear()
        pendingRenderWidths.clear()
        _uiState.value = PdfViewerUiState(
            documentTitle = title,
            thumbnailUri = thumbnailUri,
            isSessionOpening = true,
            visiblePage = initialPage
        )
        viewModelScope.launch {
            val openResult = traceViewerSection("PdfWorkspace.Open.IO") {
                pageLoader.openDocument(documentId, pdfPath)
            }
            when (openResult) {
                is PdfPageOpenResult.Error -> {
                    if (!isCurrentDocument(documentId, pdfPath, newGeneration)) return@launch
                    _uiState.value = PdfViewerUiState(viewerError = openResult.error)
                }
                is PdfPageOpenResult.Success -> {
                    if (!isCurrentDocument(documentId, pdfPath, newGeneration)) {
                        pageLoader.closeViewerSession(documentId)
                        return@launch
                    }
                    val restoredPage = initialPage.coerceIn(0, (openResult.pageCount - 1).coerceAtLeast(0))
                    _uiState.value = _uiState.value.copy(
                        pageCount = openResult.pageCount,
                        visiblePage = restoredPage,
                        isSessionOpening = false,
                        viewerError = null,
                        pageScrollRequest = nextPageScrollRequest(restoredPage),
                        slots = pageSlots(openResult.pageCount, restoredPage)
                    )
                    renderPage(
                        pageIndex = restoredPage,
                        targetWidthPx = targetWidthPx,
                        priority = PdfPageRenderPriority.VISIBLE
                    )
                    scheduleAdjacentPrefetch(restoredPage, targetWidthPx)
                }
            }
        }
    }

    fun onShareClick() {
        emitExternalAction { PdfViewerEvent.ShareDocument(it.toDomainDocument()) }
    }

    fun onSharePress() {
        emitExternalAction { PdfViewerEvent.PrepareShareDocument(it.toDomainDocument()) }
    }

    fun onPrintClick() {
        emitExternalAction { PdfViewerEvent.PrintDocument(it.toDomainDocument(), it.displayName) }
    }

    fun onOpenExternallyClick() {
        emitExternalAction { PdfViewerEvent.OpenExternally(it.toDomainDocument()) }
    }

    fun onVisiblePageChanged(pageIndex: Int, targetWidthPx: Int = DEFAULT_TARGET_WIDTH_PX) {
        val pageCount = _uiState.value.pageCount
        if (pageIndex !in 0 until pageCount) return
        lastTargetWidthPx = targetWidthPx
        _uiState.value = _uiState.value.copy(visiblePage = pageIndex)
        renderPage(pageIndex, targetWidthPx, PdfPageRenderPriority.VISIBLE)
        scheduleAdjacentPrefetch(pageIndex, targetWidthPx)
    }

    /** Programmatically scroll the pager to [pageIndex] (e.g. the signing "go to last page" hint). */
    fun requestPageScroll(pageIndex: Int) {
        val pageCount = _uiState.value.pageCount
        if (pageIndex !in 0 until pageCount) return
        _uiState.value = _uiState.value.copy(pageScrollRequest = nextPageScrollRequest(pageIndex))
    }

    fun onPageNeedsRender(pageIndex: Int, targetWidthPx: Int = DEFAULT_TARGET_WIDTH_PX) {
        val pageCount = _uiState.value.pageCount
        if (pageIndex !in 0 until pageCount) return
        lastTargetWidthPx = targetWidthPx
        renderPage(pageIndex, targetWidthPx, PdfPageRenderPriority.ADJACENT_PREFETCH)
    }

    fun retryPage(pageIndex: Int, targetWidthPx: Int = DEFAULT_TARGET_WIDTH_PX) {
        val pageCount = _uiState.value.pageCount
        if (pageIndex !in 0 until pageCount) return
        lastTargetWidthPx = targetWidthPx
        renderPage(pageIndex, targetWidthPx, PdfPageRenderPriority.VISIBLE)
    }

    fun startConditionalPreload(documentId: Long, pdfPath: String, targetWidthPx: Int = DEFAULT_TARGET_WIDTH_PX) {
        preloadJob?.cancel()
        lastTargetWidthPx = targetWidthPx
        preloadJob = viewModelScope.launch {
            // UX constant, tuned via local profiling.
            delay(PRELOAD_DELAY_MS)
            val preloadGeneration = nextSessionGeneration()
            activeDocument = ActiveViewerDocument(documentId = documentId, pdfPath = pdfPath, generation = preloadGeneration)
            when (val openResult = pageLoader.openDocument(documentId, pdfPath)) {
                is PdfPageOpenResult.Error -> {
                    if (!isCurrentDocument(documentId, pdfPath, preloadGeneration)) return@launch
                    _uiState.value = _uiState.value.copy(viewerError = openResult.error)
                }
                is PdfPageOpenResult.Success -> {
                    if (!isCurrentDocument(documentId, pdfPath, preloadGeneration)) {
                        pageLoader.closeViewerSession(documentId)
                        return@launch
                    }
                    _uiState.value = _uiState.value.copy(
                        pageCount = openResult.pageCount,
                        visiblePage = 0,
                        isSessionOpening = false,
                        viewerError = null,
                        pageScrollRequest = nextPageScrollRequest(0),
                        slots = pageSlots(openResult.pageCount, 0)
                    )
                    renderPage(0, targetWidthPx, PdfPageRenderPriority.DELAYED_PRELOAD)
                    scheduleAdjacentPrefetch(0, targetWidthPx)
                }
            }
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

    fun restoreAfterBackgroundIfNeeded() {
        val request = restoreRequest ?: return
        if (activeDocument != null) return
        restoreRequest = null
        loadDocument(
            documentId = request.documentId,
            initialPage = request.visiblePage,
            targetWidthPx = request.targetWidthPx
        )
    }

    override fun onCleared() {
        closeActiveDocument()
        super.onCleared()
    }

    private fun renderPage(pageIndex: Int, targetWidthPx: Int, priority: PdfPageRenderPriority) {
        val document = activeDocument ?: return
        if (
            renderedPageWidths[pageIndex] == targetWidthPx &&
            _uiState.value.slots[pageIndex] is PdfViewerPageSlot.Ready
        ) {
            return
        }
        if (pendingRenderWidths[pageIndex] == targetWidthPx) return
        if (priority == PdfPageRenderPriority.VISIBLE) {
            visibleRenderJob?.cancel()
            pendingRenderWidths.clear()
        }
        pendingRenderWidths[pageIndex] = targetWidthPx
        if (_uiState.value.slots[pageIndex] !is PdfViewerPageSlot.Ready) {
            _uiState.value = _uiState.value.withSlot(pageIndex, PdfViewerPageSlot.Loading)
        }
        val job = viewModelScope.launch {
            val traceName = if (pageIndex == FIRST_PAGE_INDEX) {
                "PdfRenderer.Page0.Renderer"
            } else {
                "PdfRenderer.Page.Renderer"
            }
            val result = traceViewerSection(traceName) {
                pageLoader.renderPage(
                    documentId = document.documentId,
                    pageIndex = pageIndex,
                    targetWidthPx = targetWidthPx,
                    priority = priority
                )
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
        if (priority == PdfPageRenderPriority.VISIBLE) {
            visibleRenderJob = job
        }
    }

    private fun scheduleAdjacentPrefetch(pageIndex: Int, targetWidthPx: Int) {
        val document = activeDocument ?: return
        prefetchJob?.cancel()
        prefetchJob = viewModelScope.launch {
            pageLoader.prefetchAdjacent(document.documentId, pageIndex, targetWidthPx)
        }
    }

    private fun closeActiveDocument(preserveRestore: Boolean = false) {
        val document = activeDocument ?: return
        if (preserveRestore) {
            restoreRequest = ViewerRestoreRequest(
                documentId = document.documentId,
                visiblePage = _uiState.value.visiblePage,
                targetWidthPx = lastTargetWidthPx
            )
        } else {
            restoreRequest = null
        }
        activeDocument = null
        activeExternalDocument = null
        visibleRenderJob?.cancel()
        prefetchJob?.cancel()
        renderedPageWidths.clear()
        pendingRenderWidths.clear()
        viewModelScope.launch {
            if (preserveRestore) {
                pageLoader.purgeSensitiveArtifacts()
            } else {
                pageLoader.closeViewerSession(document.documentId)
            }
        }
        _uiState.value = if (preserveRestore) {
            _uiState.value.copy(slots = emptyMap(), isSessionOpening = false, viewerError = null)
        } else {
            PdfViewerUiState()
        }
    }

    private fun pageSlots(pageCount: Int, loadingPage: Int): Map<Int, PdfViewerPageSlot> =
        (0 until pageCount).associateWith { pageIndex ->
            if (pageIndex == loadingPage) PdfViewerPageSlot.Loading else PdfViewerPageSlot.Empty
        }

    private fun PdfViewerUiState.withSlot(pageIndex: Int, slot: PdfViewerPageSlot): PdfViewerUiState =
        copy(slots = slots + (pageIndex to slot))

    private fun emitExternalAction(eventBuilder: (PdfViewerDocument) -> PdfViewerEvent) {
        val document = activeExternalDocument
        viewModelScope.launch {
            if (document == null) {
                _events.send(PdfViewerEvent.ShowError(R.string.error_file_missing))
            } else {
                _events.send(eventBuilder(document))
            }
        }
    }

    private fun nextSessionGeneration(): Long {
        sessionGeneration += 1L
        return sessionGeneration
    }

    private fun nextPageScrollRequest(pageIndex: Int): PdfViewerPageScrollRequest {
        pageScrollRequestId += 1L
        return PdfViewerPageScrollRequest(id = pageScrollRequestId, pageIndex = pageIndex)
    }

    private fun isCurrentDocument(documentId: Long, pdfPath: String, generation: Long): Boolean =
        activeDocument == ActiveViewerDocument(
            documentId = documentId,
            pdfPath = pdfPath,
            generation = generation
        )

    private data class ActiveViewerDocument(
        val documentId: Long,
        val pdfPath: String,
        val generation: Long
    )

    private data class ViewerRestoreRequest(
        val documentId: Long,
        val visiblePage: Int,
        val targetWidthPx: Int
    )

    private companion object {
        const val PRELOAD_DELAY_MS = 400L
        const val DEFAULT_TARGET_WIDTH_PX = 1_200
        const val FIRST_PAGE_INDEX = 0
    }
}

data class PdfViewerUiState(
    val documentTitle: String? = null,
    val thumbnailUri: String? = null,
    val pageCount: Int = 0,
    val visiblePage: Int = 0,
    val pageScrollRequest: PdfViewerPageScrollRequest? = null,
    val slots: Map<Int, PdfViewerPageSlot> = emptyMap(),
    val isSessionOpening: Boolean = false,
    val viewerError: PdfViewerSessionError? = null
)

data class PdfViewerPageScrollRequest(
    val id: Long,
    val pageIndex: Int
)

sealed interface PdfViewerPageSlot {
    data object Empty : PdfViewerPageSlot
    data object Loading : PdfViewerPageSlot
    data class Ready(val bitmap: Bitmap) : PdfViewerPageSlot
    data class Error(val error: PdfViewerPageRenderError) : PdfViewerPageSlot
}

sealed interface PdfViewerEvent {
    data class PrepareShareDocument(val document: DocumentItem) : PdfViewerEvent
    data class ShareDocument(val document: DocumentItem) : PdfViewerEvent
    data class PrintDocument(val document: DocumentItem, val jobName: String) : PdfViewerEvent
    data class OpenExternally(val document: DocumentItem) : PdfViewerEvent
    data class ShowError(val messageRes: Int) : PdfViewerEvent
}

/**
 * The document the viewer session is showing. [pdfPath] is the artifact the data layer resolved
 * (slice 4C-3), which is why the viewer never holds the stored column value at all.
 */
data class PdfViewerDocument(
    val id: Long,
    val fileName: String,
    val displayName: String,
    val pdfPath: String,
    val thumbnailUri: String?,
    val pageCount: Int
) {
    /**
     * The share, print and open-with events travel as domain documents. Only [DocumentItem.pdfPath]
     * is read from there; [DocumentItem.fileUri] carries the same path because the viewer has no
     * column value to put in it and no consumer of these events reads it.
     */
    fun toDomainDocument(): DocumentItem = DocumentItem(
        id = id,
        fileName = fileName,
        fileUri = pdfPath,
        pdfPath = pdfPath,
        thumbnailUri = thumbnailUri,
        createdAt = 0L,
        pageCount = pageCount
    )
}

interface PdfViewerPageLoader {
    suspend fun openDocument(documentId: Long, pdfPath: String): PdfPageOpenResult

    suspend fun renderPage(
        documentId: Long,
        pageIndex: Int,
        targetWidthPx: Int,
        priority: PdfPageRenderPriority
    ): PdfPageResult

    suspend fun prefetchAdjacent(documentId: Long, visiblePageIndex: Int, targetWidthPx: Int)

    suspend fun closeDocument(documentId: Long)

    suspend fun closeViewerSession(documentId: Long) {
        closeDocument(documentId)
    }

    suspend fun purgeSensitiveArtifacts() = Unit
}

class RepositoryPdfViewerPageLoader @Inject constructor(
    private val repository: PdfPageRepository
) : PdfViewerPageLoader {
    override suspend fun openDocument(documentId: Long, pdfPath: String): PdfPageOpenResult =
        repository.openDocument(documentId, pdfPath)

    override suspend fun renderPage(
        documentId: Long,
        pageIndex: Int,
        targetWidthPx: Int,
        priority: PdfPageRenderPriority
    ): PdfPageResult =
        repository.renderPage(documentId, pageIndex, targetWidthPx, priority)

    override suspend fun prefetchAdjacent(documentId: Long, visiblePageIndex: Int, targetWidthPx: Int) {
        repository.prefetchAdjacent(documentId, visiblePageIndex, targetWidthPx)
    }

    override suspend fun closeDocument(documentId: Long) {
        repository.closeDocument(documentId)
    }

    override suspend fun closeViewerSession(documentId: Long) {
        repository.closeViewerSession(documentId)
    }

    override suspend fun purgeSensitiveArtifacts() {
        repository.purgeSensitiveArtifacts()
    }
}

interface PdfViewerDocumentResolver {
    suspend fun getDocument(documentId: Long): PdfViewerDocument?
}

class RepositoryPdfViewerDocumentResolver @Inject constructor(
    private val documentsRepository: DocumentsRepository
) : PdfViewerDocumentResolver {
    override suspend fun getDocument(documentId: Long): PdfViewerDocument? {
        val document = documentsRepository.getDocumentSnapshot(
            id = documentId,
            resolveReadableThumbnail = false
        ) ?: return null
        // The viewer, and through it the first-page preview cache, opens the artifact the data
        // layer resolved, never the stored column value (slice 4C-3). No resolved path means no
        // readable file, which the caller reports as an open failure rather than guessing one.
        val pdfPath = document.pdfPath ?: return null
        return PdfViewerDocument(
            id = document.id,
            fileName = document.fileName,
            displayName = DisplayNameFormatter.fromPdfFileName(document.fileName),
            pdfPath = pdfPath,
            thumbnailUri = document.thumbnailUri,
            pageCount = document.pageCount
        )
    }
}

@Module
@InstallIn(ViewModelComponent::class)
abstract class PdfViewerModule {
    @Binds
    abstract fun bindPdfViewerPageLoader(loader: RepositoryPdfViewerPageLoader): PdfViewerPageLoader

    @Binds
    abstract fun bindPdfViewerDocumentResolver(resolver: RepositoryPdfViewerDocumentResolver): PdfViewerDocumentResolver
}
