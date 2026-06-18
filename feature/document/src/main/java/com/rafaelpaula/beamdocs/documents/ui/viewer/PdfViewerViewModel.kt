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

    fun loadDocument(documentId: Long, initialPage: Int = 0, targetWidthPx: Int = DEFAULT_TARGET_WIDTH_PX) {
        preloadJob?.cancel()
        viewModelScope.launch {
            val document = documentResolver.getDocument(documentId)
            if (document == null) {
                activeExternalDocument = null
                _uiState.value = PdfViewerUiState(viewerError = PdfViewerSessionError.OPEN_FAILED)
                return@launch
            }
            activeExternalDocument = document
            openDocument(
                documentId = document.id,
                pdfPath = document.fileUri,
                initialPage = initialPage,
                targetWidthPx = targetWidthPx,
                title = document.displayName,
                thumbnailUri = document.thumbnailUri
            )
        }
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
        preloadJob?.cancel()
        val current = activeDocument
        if (current?.documentId == documentId && current.pdfPath == pdfPath) {
            _uiState.value = _uiState.value.copy(documentTitle = title, thumbnailUri = thumbnailUri)
            renderPage(initialPage, targetWidthPx, PdfPageRenderPriority.VISIBLE)
            return
        }

        activeDocument = ActiveViewerDocument(documentId = documentId, pdfPath = pdfPath)
        visibleRenderJob?.cancel()
        _uiState.value = PdfViewerUiState(
            documentTitle = title,
            thumbnailUri = thumbnailUri,
            isSessionOpening = true,
            visiblePage = initialPage
        )
        viewModelScope.launch {
            when (val openResult = pageLoader.openDocument(documentId, pdfPath)) {
                is PdfPageOpenResult.Error -> {
                    _uiState.value = PdfViewerUiState(viewerError = openResult.error)
                }
                is PdfPageOpenResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        pageCount = openResult.pageCount,
                        visiblePage = initialPage.coerceIn(0, (openResult.pageCount - 1).coerceAtLeast(0)),
                        isSessionOpening = false,
                        viewerError = null,
                        slots = pageSlots(openResult.pageCount, initialPage)
                    )
                    renderPage(
                        pageIndex = _uiState.value.visiblePage,
                        targetWidthPx = targetWidthPx,
                        priority = PdfPageRenderPriority.VISIBLE
                    )
                }
            }
        }
    }

    fun onShareClick() {
        emitExternalAction { PdfViewerEvent.ShareDocument(it.toDomainDocument()) }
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
        _uiState.value = _uiState.value.copy(visiblePage = pageIndex)
        renderPage(pageIndex, targetWidthPx, PdfPageRenderPriority.VISIBLE)
        activeDocument?.let { document ->
            viewModelScope.launch {
                pageLoader.prefetchAdjacent(document.documentId, pageIndex, targetWidthPx)
            }
        }
    }

    fun startConditionalPreload(documentId: Long, pdfPath: String, targetWidthPx: Int = DEFAULT_TARGET_WIDTH_PX) {
        preloadJob?.cancel()
        preloadJob = viewModelScope.launch {
            // UX constant, tuned via local profiling.
            delay(PRELOAD_DELAY_MS)
            activeDocument = ActiveViewerDocument(documentId = documentId, pdfPath = pdfPath)
            when (val openResult = pageLoader.openDocument(documentId, pdfPath)) {
                is PdfPageOpenResult.Error -> {
                    _uiState.value = _uiState.value.copy(viewerError = openResult.error)
                }
                is PdfPageOpenResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        pageCount = openResult.pageCount,
                        visiblePage = 0,
                        isSessionOpening = false,
                        viewerError = null,
                        slots = pageSlots(openResult.pageCount, 0)
                    )
                    renderPage(0, targetWidthPx, PdfPageRenderPriority.DELAYED_PRELOAD)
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
        closeActiveDocument()
    }

    override fun onCleared() {
        closeActiveDocument()
        super.onCleared()
    }

    private fun renderPage(pageIndex: Int, targetWidthPx: Int, priority: PdfPageRenderPriority) {
        val document = activeDocument ?: return
        if (priority == PdfPageRenderPriority.VISIBLE) {
            visibleRenderJob?.cancel()
        }
        _uiState.value = _uiState.value.withSlot(pageIndex, PdfViewerPageSlot.Loading)
        val job = viewModelScope.launch {
            val result = pageLoader.renderPage(
                documentId = document.documentId,
                pageIndex = pageIndex,
                targetWidthPx = targetWidthPx,
                priority = priority
            )
            _uiState.value = when (result) {
                is PdfPageResult.Error ->
                    _uiState.value.withSlot(pageIndex, PdfViewerPageSlot.Error(result.error))
                is PdfPageResult.Ready ->
                    _uiState.value.withSlot(pageIndex, PdfViewerPageSlot.Ready(result.bitmap))
                is PdfPageResult.SessionError ->
                    _uiState.value.copy(viewerError = result.error)
            }
        }
        if (priority == PdfPageRenderPriority.VISIBLE) {
            visibleRenderJob = job
        }
    }

    private fun closeActiveDocument() {
        val document = activeDocument ?: return
        activeDocument = null
        activeExternalDocument = null
        visibleRenderJob?.cancel()
        viewModelScope.launch {
            pageLoader.closeDocument(document.documentId)
        }
        _uiState.value = PdfViewerUiState()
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

    private data class ActiveViewerDocument(
        val documentId: Long,
        val pdfPath: String
    )

    private companion object {
        const val PRELOAD_DELAY_MS = 400L
        const val DEFAULT_TARGET_WIDTH_PX = 1_200
    }
}

data class PdfViewerUiState(
    val documentTitle: String? = null,
    val thumbnailUri: String? = null,
    val pageCount: Int = 0,
    val visiblePage: Int = 0,
    val slots: Map<Int, PdfViewerPageSlot> = emptyMap(),
    val isSessionOpening: Boolean = false,
    val viewerError: PdfViewerSessionError? = null
)

sealed interface PdfViewerPageSlot {
    data object Empty : PdfViewerPageSlot
    data object Loading : PdfViewerPageSlot
    data class Ready(val bitmap: Bitmap) : PdfViewerPageSlot
    data class Error(val error: PdfViewerPageRenderError) : PdfViewerPageSlot
}

sealed interface PdfViewerEvent {
    data class ShareDocument(val document: DocumentItem) : PdfViewerEvent
    data class PrintDocument(val document: DocumentItem, val jobName: String) : PdfViewerEvent
    data class OpenExternally(val document: DocumentItem) : PdfViewerEvent
    data class ShowError(val messageRes: Int) : PdfViewerEvent
}

data class PdfViewerDocument(
    val id: Long,
    val fileName: String,
    val displayName: String,
    val fileUri: String,
    val thumbnailUri: String?,
    val pageCount: Int
) {
    fun toDomainDocument(): DocumentItem = DocumentItem(
        id = id,
        fileName = fileName,
        fileUri = fileUri,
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
}

interface PdfViewerDocumentResolver {
    suspend fun getDocument(documentId: Long): PdfViewerDocument?
}

class RepositoryPdfViewerDocumentResolver @Inject constructor(
    private val documentsRepository: DocumentsRepository
) : PdfViewerDocumentResolver {
    override suspend fun getDocument(documentId: Long): PdfViewerDocument? {
        val document = documentsRepository.getDocument(documentId) ?: return null
        return PdfViewerDocument(
            id = document.id,
            fileName = document.fileName,
            displayName = DisplayNameFormatter.fromPdfFileName(document.fileName),
            fileUri = document.fileUri,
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
