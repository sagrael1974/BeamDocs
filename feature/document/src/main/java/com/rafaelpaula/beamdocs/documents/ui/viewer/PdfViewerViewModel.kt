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
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentEditingBaseAccess
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfAccess
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfPurpose
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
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
    private val sessionCoordinator: PdfViewerSessionCoordinator,
    private val editingBase: DocumentEditingBaseAccess
) : ViewModel() {
    internal constructor(
        pageLoader: PdfViewerPageLoader,
        documentResolver: PdfViewerDocumentResolver,
        editingBase: DocumentEditingBaseAccess
    ) : this(documentResolver, PdfViewerSessionCoordinator(pageLoader), editingBase)

    val uiState: StateFlow<PdfViewerUiState> = sessionCoordinator.uiState
    private val _events = Channel<PdfViewerEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var activeExternalDocument: PdfViewerDocument? = null
    private var hasOpenedDetailEntry = false

    /** The document whose editing base this view model may hold; released when editing ends. */
    private var editedDocumentId: Long? = null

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
    ) = resolveAndOpen(documentId, targetWidthPx) {
        initialPage.takeUnless { it == 0 && sessionCoordinator.activeDocumentId == documentId } ?: uiState.value.visiblePage
    }

    /** Resolves the version in view and opens it on the page [pageFor] picks once the document resolved. */
    private fun resolveAndOpen(documentId: Long, targetWidthPx: Int, pageFor: suspend () -> Int) {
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
            val page = pageFor()
            if (!sessionCoordinator.isCurrentDocumentResolution(requestGeneration)) return@launch
            activeExternalDocument = document
            sessionCoordinator.openDocument(document, page, targetWidthPx, resolveAgain = resolveAgain(documentId))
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
        if (editing) {
            editedDocumentId = documentId
            showVersion(documentId, PdfViewerVersion.EDITING_BASE)
            return
        }
        if (_version.value == PdfViewerVersion.EDITING_BASE) showVersion(documentId, PdfViewerVersion.CURRENT)
        // Whatever version editing left in view, its base goes with it.
        releaseEditingBase()
    }

    /** A save published a new current file: the viewer shows it, wherever editing left the version. */
    fun onRevisionSaved(documentId: Long) {
        if (_version.value == PdfViewerVersion.EDITING_BASE) _version.value = PdfViewerVersion.CURRENT
        editingBase.release(documentId)
        if (editedDocumentId == documentId) editedDocumentId = null
        reloadDocument(documentId)
    }

    /**
     * Shows [version] of [documentId]; showing the version already shown does nothing. The page in
     * view stays the same page across the source order of the original and the display order of the
     * current file and the editing base ([PdfViewerVersionPages]).
     */
    fun showVersion(documentId: Long, version: PdfViewerVersion) {
        val from = _version.value
        if (from == version) return
        _version.value = version
        if (!PdfViewerVersionPages.needsLayout(from, version)) return reloadDocument(documentId)
        val page = uiState.value.visiblePage
        resolveAndOpen(documentId, sessionCoordinator.targetWidthPx) {
            PdfViewerVersionPages.map(page, from, version, editingBase.committedLayout(documentId))
        }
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

    fun onShareClick() = emitExternalAction { document, _ -> PdfViewerEvent.ShareDocument(document) }
    fun onSharePress() = emitExternalAction { document, _ -> PdfViewerEvent.PrepareShareDocument(document) }
    fun onPrintClick() = emitExternalAction { document, name -> PdfViewerEvent.PrintDocument(document, name) }
    fun onOpenExternallyClick() = emitExternalAction { document, _ -> PdfViewerEvent.OpenExternally(document) }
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
        releaseEditingBase()
        sessionCoordinator.close()
        super.onCleared()
    }

    private fun releaseEditingBase() {
        editedDocumentId?.let(editingBase::release)
        editedDocumentId = null
    }

    /** Share, print and open-with follow the document the viewer reopened, never its editing base. */
    private fun resolveAgain(documentId: Long): suspend () -> PdfViewerDocument? = {
        documentResolver.getDocument(documentId, _version.value)?.also { document ->
            if (sessionCoordinator.activeDocumentId == documentId) activeExternalDocument = document
        }
    }

    private fun emitExternalAction(eventBuilder: (DocumentItem, String) -> PdfViewerEvent) {
        val viewed = activeExternalDocument
        val document = viewed?.toDomainDocument()
        viewModelScope.launch {
            _events.send(
                document?.let { eventBuilder(it, viewed.displayName) } ?: PdfViewerEvent.ShowError(R.string.error_file_missing)
            )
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
    val pageCount: Int,
    /** [pdfPath] is the editing base, which never leaves the app (page tools R3a). */
    val isEditingBase: Boolean = false,
    /** The document's current file, which external actions get instead of an editing base. */
    val currentFilePath: String? = null
) {
    /** The file share, print and open-with get: never the editing base; `null` when there is none. */
    val externalPdfPath: String? get() = if (isEditingBase) currentFilePath else pdfPath

    /** The document an external action gets; `null` when there is no file it may hand on. */
    fun toDomainDocument(): DocumentItem? = externalPdfPath?.let { path ->
        DocumentItem(
            id = id,
            fileName = fileName,
            fileUri = path,
            pdfPath = path,
            thumbnailUri = thumbnailUri,
            createdAt = 0L,
            pageCount = pageCount
        )
    }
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
    private val documentsRepository: DocumentQueries,
    private val pdfAccess: DocumentPdfAccess,
    private val editingBase: DocumentEditingBaseAccess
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
            // The source in display order and rotation; the raw source for the source layout.
            PdfViewerVersion.EDITING_BASE -> editingBase.pdfPath(documentId)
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
            pageCount = document.pageCount,
            isEditingBase = version == PdfViewerVersion.EDITING_BASE,
            currentFilePath = document.currentPdfPath
        )
    }
}

@Module
@InstallIn(ViewModelComponent::class)
abstract class PdfViewerModule {
    @Binds abstract fun bindPdfViewerPageLoader(loader: RepositoryPdfViewerPageLoader): PdfViewerPageLoader
    @Binds abstract fun bindPdfViewerDocumentResolver(resolver: RepositoryPdfViewerDocumentResolver): PdfViewerDocumentResolver
}
