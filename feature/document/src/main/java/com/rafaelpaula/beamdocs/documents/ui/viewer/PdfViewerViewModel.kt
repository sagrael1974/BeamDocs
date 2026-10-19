package com.rafaelpaula.beamdocs.documents.ui.viewer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.core.file.DisplayNameFormatter
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentDisplayNameResolver
import com.rafaelpaula.beamdocs.core.file.PdfPageOpenResult
import com.rafaelpaula.beamdocs.core.file.PdfPageRenderPriority
import com.rafaelpaula.beamdocs.core.file.PdfPageRepository
import com.rafaelpaula.beamdocs.core.file.PdfPageResult
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfAccess
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfPurpose
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.components.ViewModelComponent
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerUiState

/** Route-facing state: session lifetime and rendering are delegated to [PdfViewerSessionCoordinator]. */
@HiltViewModel
class PdfViewerViewModel @Inject constructor(
    private val documentResolver: PdfViewerDocumentResolver,
    private val sessionCoordinator: PdfViewerSessionCoordinator
) : ViewModel() {
    internal constructor(
        pageLoader: PdfViewerPageLoader,
        documentResolver: PdfViewerDocumentResolver
    ) : this(documentResolver, PdfViewerSessionCoordinator(pageLoader))

    val uiState: StateFlow<PdfViewerUiState> = sessionCoordinator.uiState
    private val _events = Channel<PdfViewerEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var activeExternalDocument: PdfViewerDocument? = null
    private var hasOpenedDetailEntry = false

    /**
     * Which file of the document the session shows. Every later open - a resume after the
     * background or App Lock, a reload - reads this same version, so a screen titled Original
     * never comes back showing the current file. It lives as long as this view model, which is
     * the Detail entry: leaving Detail clears it.
     */
    private val _version = MutableStateFlow(PdfViewerVersion.CURRENT)
    val version: StateFlow<PdfViewerVersion> = _version.asStateFlow()

    fun loadDocument(
        documentId: Long,
        initialPage: Int = 0,
        targetWidthPx: Int = DEFAULT_TARGET_WIDTH_PX
    ) {
        val requestGeneration = sessionCoordinator.beginDocumentResolution()
        val version = _version.value
        viewModelScope.launch {
            val document = traceViewerSection("DocumentWorkspace.RouteDocumentResolve.IO") {
                documentResolver.getDocument(documentId, version)
            }
            if (!sessionCoordinator.isCurrentDocumentResolution(requestGeneration)) return@launch
            if (document == null) {
                activeExternalDocument = null
                sessionCoordinator.showOpenFailure()
                return@launch
            }
            activeExternalDocument = document
            val restoredPage = initialPage.takeUnless {
                it == 0 && sessionCoordinator.activeDocumentId == documentId
            } ?: uiState.value.visiblePage
            sessionCoordinator.openDocument(document, restoredPage, targetWidthPx, resolveAgain = resolveAgain(documentId))
        }
    }

    /**
     * Opens Detail's already-resolved document without a second sequential Room read, once
     * per Detail entry: this view model lives exactly as long as that back stack entry, so a
     * new entry after Back opens again. A later call comes from the route composed again on
     * the same entry — after App Lock removed the nav host, or after rotation — and is a
     * resume, which [restoreAfterBackgroundIfNeeded] owns, so it is ignored. The flag is set
     * before the open starts and survives [onBackgroundedOrLocked].
     */
    fun openDetailEntryDocument(
        documentId: Long,
        pdfPath: String,
        displayName: String,
        fileName: String,
        thumbnailUri: String?,
        pageCount: Int,
        initialPage: Int = 0,
        targetWidthPx: Int = DEFAULT_TARGET_WIDTH_PX
    ) {
        if (hasOpenedDetailEntry) return
        hasOpenedDetailEntry = true
        val document = PdfViewerDocument(
            id = documentId,
            fileName = fileName,
            displayName = displayName,
            pdfPath = pdfPath,
            thumbnailUri = thumbnailUri,
            pageCount = pageCount
        )
        activeExternalDocument = document
        sessionCoordinator.openDocument(document, initialPage, targetWidthPx, resolveAgain = resolveAgain(documentId))
    }

    /**
     * Opens [documentId] again from its row, on the page in view: a save that published a new
     * current file for the same document retires the one this session reads.
     */
    fun reloadDocument(documentId: Long) =
        loadDocument(documentId, uiState.value.visiblePage, sessionCoordinator.targetWidthPx)

    /**
     * Fill and sign draws its elements on the immutable source, never on the current file that
     * already carries them baked in. Leaving the editor returns to the current file only from that
     * base, so an explicit [PdfViewerVersion.ORIGINAL] view is never cleared by it.
     */
    fun onEditingChanged(documentId: Long, editing: Boolean) {
        when {
            editing -> showVersion(documentId, PdfViewerVersion.EDITING_BASE)
            _version.value == PdfViewerVersion.EDITING_BASE -> showVersion(documentId, PdfViewerVersion.CURRENT)
        }
    }

    /** A save published a new current file: the viewer shows it, wherever editing left the version. */
    fun onRevisionSaved(documentId: Long) {
        if (_version.value == PdfViewerVersion.EDITING_BASE) _version.value = PdfViewerVersion.CURRENT
        reloadDocument(documentId)
    }

    /** Shows [version] of [documentId] on the page in view; showing the version already shown does nothing. */
    fun showVersion(documentId: Long, version: PdfViewerVersion) {
        if (_version.value == version) return
        _version.value = version
        reloadDocument(documentId)
    }

    fun openDocument(
        documentId: Long,
        pdfPath: String,
        initialPage: Int = 0,
        targetWidthPx: Int = DEFAULT_TARGET_WIDTH_PX
    ) = sessionCoordinator.openDocument(
        PdfViewerDocument(documentId, "", "", pdfPath, null, 0),
        initialPage,
        targetWidthPx
    )

    fun onShareClick() = emitExternalAction { PdfViewerEvent.ShareDocument(it.toDomainDocument()) }
    fun onSharePress() = emitExternalAction { PdfViewerEvent.PrepareShareDocument(it.toDomainDocument()) }
    fun onPrintClick() = emitExternalAction { PdfViewerEvent.PrintDocument(it.toDomainDocument(), it.displayName) }
    fun onOpenExternallyClick() = emitExternalAction { PdfViewerEvent.OpenExternally(it.toDomainDocument()) }
    fun onVisiblePageChanged(pageIndex: Int, targetWidthPx: Int = DEFAULT_TARGET_WIDTH_PX) = sessionCoordinator.onVisiblePageChanged(pageIndex, targetWidthPx)
    fun onPageNeedsRender(pageIndex: Int, targetWidthPx: Int = DEFAULT_TARGET_WIDTH_PX) = sessionCoordinator.onPageNeedsRender(pageIndex, targetWidthPx)
    fun retryPage(pageIndex: Int, targetWidthPx: Int = DEFAULT_TARGET_WIDTH_PX) = sessionCoordinator.retryPage(pageIndex, targetWidthPx)
    fun startConditionalPreload(documentId: Long, pdfPath: String, targetWidthPx: Int = DEFAULT_TARGET_WIDTH_PX) = sessionCoordinator.startConditionalPreload(documentId, pdfPath, targetWidthPx)
    fun cancelConditionalPreload() = sessionCoordinator.cancelConditionalPreload()

    fun onBackgroundedOrLocked() {
        activeExternalDocument = null
        sessionCoordinator.onBackgroundedOrLocked()
    }

    fun restoreAfterBackgroundIfNeeded() {
        sessionCoordinator.consumeRestoreRequest()?.let { request ->
            loadDocument(request.documentId, request.visiblePage, request.targetWidthPx)
        }
    }

    override fun onCleared() {
        sessionCoordinator.close()
        super.onCleared()
    }

    /** Share, print and open-with follow the document the viewer actually reopened. */
    private fun resolveAgain(documentId: Long): suspend () -> PdfViewerDocument? = {
        documentResolver.getDocument(documentId, _version.value)?.also { document ->
            if (sessionCoordinator.activeDocumentId == documentId) activeExternalDocument = document
        }
    }

    private fun emitExternalAction(eventBuilder: (PdfViewerDocument) -> PdfViewerEvent) {
        val document = activeExternalDocument
        viewModelScope.launch {
            _events.send(document?.let(eventBuilder) ?: PdfViewerEvent.ShowError(R.string.error_file_missing))
        }
    }

    private companion object {
        const val DEFAULT_TARGET_WIDTH_PX = 1_200
    }
}

sealed interface PdfViewerEvent {
    data class PrepareShareDocument(val document: DocumentItem) : PdfViewerEvent
    data class ShareDocument(val document: DocumentItem) : PdfViewerEvent
    data class PrintDocument(val document: DocumentItem, val jobName: String) : PdfViewerEvent
    data class OpenExternally(val document: DocumentItem) : PdfViewerEvent
    data class ShowError(val messageRes: Int) : PdfViewerEvent
}

data class PdfViewerDocument(
    val id: Long,
    val fileName: String,
    val displayName: String,
    val pdfPath: String,
    val thumbnailUri: String?,
    val pageCount: Int
) {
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
    suspend fun renderPage(documentId: Long, pageIndex: Int, targetWidthPx: Int, priority: PdfPageRenderPriority): PdfPageResult
    suspend fun prefetchAdjacent(documentId: Long, visiblePageIndex: Int, targetWidthPx: Int)
    suspend fun closeDocument(documentId: Long)
    suspend fun closeViewerSession(documentId: Long) = closeDocument(documentId)
    suspend fun purgeSensitiveArtifacts() = Unit
}

class RepositoryPdfViewerPageLoader @Inject constructor(
    private val repository: PdfPageRepository
) : PdfViewerPageLoader {
    override suspend fun openDocument(documentId: Long, pdfPath: String): PdfPageOpenResult = repository.openDocument(documentId, pdfPath)
    override suspend fun renderPage(documentId: Long, pageIndex: Int, targetWidthPx: Int, priority: PdfPageRenderPriority): PdfPageResult = repository.renderPage(documentId, pageIndex, targetWidthPx, priority)
    override suspend fun prefetchAdjacent(documentId: Long, visiblePageIndex: Int, targetWidthPx: Int) = repository.prefetchAdjacent(documentId, visiblePageIndex, targetWidthPx)
    override suspend fun closeDocument(documentId: Long) = repository.closeDocument(documentId)
    override suspend fun closeViewerSession(documentId: Long) = repository.closeViewerSession(documentId)
    override suspend fun purgeSensitiveArtifacts() = repository.purgeSensitiveArtifacts()
}

/**
 * The current committed file, or the original a Fill and sign save left untouched - either as the
 * explicit read-only [ORIGINAL] view, or as [EDITING_BASE], the page the editor draws on.
 */
enum class PdfViewerVersion { CURRENT, ORIGINAL, EDITING_BASE }

interface PdfViewerDocumentResolver {
    suspend fun getDocument(documentId: Long, version: PdfViewerVersion = PdfViewerVersion.CURRENT): PdfViewerDocument?
}

class RepositoryPdfViewerDocumentResolver @Inject constructor(
    private val documentsRepository: DocumentsRepository,
    private val pdfAccess: DocumentPdfAccess
) : PdfViewerDocumentResolver {
    override suspend fun getDocument(documentId: Long, version: PdfViewerVersion): PdfViewerDocument? {
        // The readable thumbnail stands in for the page until it renders. A restore after the
        // background reopens through here, and the copy the session had may be gone by then
        // (App Lock cleanup, cache expiry), so it is resolved again rather than left out.
        val document = documentsRepository.getDocumentSnapshot(documentId, resolveReadableThumbnail = true) ?: return null
        val pdfPath = when (version) {
            PdfViewerVersion.CURRENT -> document.currentPdfPath
            // The original never stands in for a missing current file: only this explicit ask reads it.
            PdfViewerVersion.ORIGINAL -> pdfAccess.pdfPath(documentId, DocumentPdfPurpose.ORIGINAL_PREVIEW)
            PdfViewerVersion.EDITING_BASE -> pdfAccess.pdfPath(documentId, DocumentPdfPurpose.EDITOR)
        } ?: return null
        return PdfViewerDocument(
            id = document.id,
            fileName = document.fileName,
            displayName = DocumentDisplayNameResolver.storedTitle(
                DisplayNameFormatter.fromPdfFileName(document.fileName),
                document.nameSource
            ),
            pdfPath = pdfPath,
            // The thumbnail pictures the current file; the original's first page renders instead.
            thumbnailUri = document.thumbnailUri.takeIf { version == PdfViewerVersion.CURRENT },
            pageCount = document.pageCount
        )
    }
}

@Module
@InstallIn(ViewModelComponent::class)
abstract class PdfViewerModule {
    @Binds abstract fun bindPdfViewerPageLoader(loader: RepositoryPdfViewerPageLoader): PdfViewerPageLoader
    @Binds abstract fun bindPdfViewerDocumentResolver(resolver: RepositoryPdfViewerDocumentResolver): PdfViewerDocumentResolver
}
