package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailController
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailEvent
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.contract.PreSaveHeaderRecognitionUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * State holder of the document detail workspace.
 *
 * What lives here is the screen state, the one-shot events and which action runs when. What the
 * actions actually do lives in the collaborators next to this file, so the rules they protect —
 * Smart Organization, folder learning, reminder scheduling, the post-scan save and the destructive
 * flow — each have exactly one home.
 *
 * **Dispatcher.** Everything runs in `viewModelScope`; the collaborators and repositories own their
 * own IO.
 */
@HiltViewModel
class DocumentDetailViewModel @Inject constructor(
    private val streams: DocumentDetailStreams,
    private val documentActions: DocumentDetailDocumentActions,
    private val smartActions: DocumentDetailSmartActions,
    private val folderActions: DocumentDetailFolderActions,
    private val reminderActions: DocumentDetailReminderActions,
    private val postScanActions: DocumentDetailPostScanActions,
    private val headerRecognition: PreSaveHeaderRecognitionCoordinator,
    private val telemetry: DocumentDetailTelemetry
) : ViewModel(), DocumentDetailController {

    private val eventEmitter = DocumentDetailEventEmitter()

    private val _uiState = MutableStateFlow<DocumentDetailUiState>(DocumentDetailUiState.Loading)
    override val uiState: StateFlow<DocumentDetailUiState> = _uiState.asStateFlow()

    override val preSaveHeaderRecognition: StateFlow<PreSaveHeaderRecognitionUiState> =
        headerRecognition.state

    override val events = eventEmitter.events

    override val isPro: StateFlow<Boolean> = streams.isProUnlocked
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    override val folders = streams.observeFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val scanCount: StateFlow<Int> = streams.scanCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private var flowId: String = ""
    private var observedDocumentId: Long? = null
    private var observedDocumentResolvesReadableThumbnail: Boolean? = null
    private var documentObserverJob: Job? = null
    private var isCreatingA4Copy: Boolean = false
    private var isSavingPostScanReview: Boolean = false
    private var handledSmartSuggestionDocumentId: Long? = null

    internal val workspaceTelemetry: DocumentWorkspaceTelemetry
        get() = telemetry.workspace

    override fun loadDocument(id: Long) {
        observeDocument(id, resolveReadableThumbnail = true)
    }

    fun loadDocumentForPreview(id: Long) {
        observeDocument(id, resolveReadableThumbnail = false)
    }

    private fun observeDocument(id: Long, resolveReadableThumbnail: Boolean) {
        if (
            observedDocumentId == id &&
            observedDocumentResolvesReadableThumbnail == resolveReadableThumbnail &&
            documentObserverJob?.isActive == true
        ) {
            return
        }

        flowId = "doc_$id"
        if (observedDocumentId != id) {
            handledSmartSuggestionDocumentId = null
        }
        observedDocumentId = id
        observedDocumentResolvesReadableThumbnail = resolveReadableThumbnail
        documentObserverJob?.cancel()
        headerRecognition.cancel(resetState = true)
        documentObserverJob = viewModelScope.launch {
            streams.observeDocument(id, resolveReadableThumbnail)
                .collect { snapshot -> applySnapshot(snapshot) }
        }
    }

    /**
     * A staged recognition seed is applied only when a document *arrives*, not when its enrichment
     * lands, so a second emission of the same document never re-applies it.
     */
    private fun applySnapshot(snapshot: DetailDocumentSnapshot) {
        when (snapshot) {
            DetailDocumentSnapshot.Unavailable ->
                _uiState.value = DocumentDetailUiState.FileNotFound

            is DetailDocumentSnapshot.Loaded -> {
                _uiState.value = successState(snapshot.document)
                headerRecognition.applyPendingSeedIfReady(snapshot.document.id)
            }

            is DetailDocumentSnapshot.Enriched ->
                _uiState.value = successState(snapshot.document)
        }
    }

    override fun onAction(action: DocumentDetailAction) {
        when (action) {
            is DocumentDetailAction.BackClick ->
                eventEmitter.trySend(DocumentDetailEvent.NavigateBack)

            is DocumentDetailAction.ShareClick -> currentDoc()?.let { doc ->
                telemetry.onShareClicked(flowId)
                eventEmitter.trySend(DocumentDetailEvent.ShareDocument(doc))
            }

            is DocumentDetailAction.OpenPdfClick -> currentDoc()?.let { doc ->
                eventEmitter.trySend(DocumentDetailEvent.OpenDocument(doc))
            }

            is DocumentDetailAction.PrintClick -> currentDoc()?.let { doc ->
                eventEmitter.trySend(DocumentDetailEvent.PrintDocument(doc))
            }

            is DocumentDetailAction.SignClick -> currentDoc()?.let { doc ->
                eventEmitter.trySend(DocumentDetailEvent.NavigateToSignDocument(doc.id))
            }

            is DocumentDetailAction.CreateA4Copy -> createA4Copy()

            is DocumentDetailAction.ToggleFavorite -> withDoc { doc ->
                documentActions.toggleFavorite(eventEmitter, doc, action.isFavorite)
            }

            is DocumentDetailAction.RenameConfirm -> withDoc { doc ->
                documentActions.rename(eventEmitter, doc, action.newName)
            }

            is DocumentDetailAction.ChangeDocumentType -> withDoc { doc ->
                documentActions.changeDocumentType(eventEmitter, doc, action.documentType)
            }

            is DocumentDetailAction.RetryOcr -> withDoc { doc ->
                documentActions.retryOcr(eventEmitter, doc)
            }

            is DocumentDetailAction.DeleteClick,
            is DocumentDetailAction.DeleteOrphanClick -> deleteDocument()

            is DocumentDetailAction.StartPreSaveHeaderRecognition -> currentDoc()?.let { doc ->
                headerRecognition.start(viewModelScope, doc)
            }

            is DocumentDetailAction.CancelPreSaveHeaderRecognition ->
                headerRecognition.cancel(resetState = true)

            is DocumentDetailAction.SeedPreSaveHeaderRecognition ->
                headerRecognition.seed(action.seed, currentDoc()?.id)

            is DocumentDetailAction.ForgetCorrectionMemoryForIssuer -> withDoc { doc ->
                smartActions.forgetCorrectionsForIssuer(eventEmitter, doc)
            }

            is DocumentDetailAction.ApplySuggestedName -> withDoc { doc ->
                smartActions.applySuggestedName(eventEmitter, doc, action.name)
            }

            is DocumentDetailAction.ApplySmartName -> withDoc { doc ->
                smartActions.applySmartName(eventEmitter, doc, action.name)
            }

            is DocumentDetailAction.ApplySmartFolder -> withDoc { doc ->
                smartActions.applySmartFolder(eventEmitter, doc, action.folderName, action.category)
            }

            is DocumentDetailAction.ApplySmartEditedSuggestion -> withDoc { doc ->
                val result = smartActions.applyEditedSuggestion(eventEmitter, doc, action)
                if (result == SmartOrganizationResult.Applied) {
                    markSmartSuggestionHandled(doc.id)
                }
            }

            is DocumentDetailAction.IgnoreSmartSuggestion -> withDoc { doc ->
                val result = smartActions.ignoreSuggestion(
                    events = eventEmitter,
                    doc = doc,
                    proposedFolderName = action.proposedFolderName,
                    suggestedName = action.suggestedName
                )
                if (result == SmartOrganizationResult.Applied) {
                    markSmartSuggestionHandled(doc.id)
                }
            }

            is DocumentDetailAction.IgnoreSmartName -> withDoc { doc ->
                smartActions.ignoreSuggestion(
                    events = eventEmitter,
                    doc = doc,
                    proposedFolderName = null,
                    suggestedName = null
                )
            }

            is DocumentDetailAction.SavePostScanReview -> savePostScanReview(action)

            is DocumentDetailAction.DiscardPostScanReview -> discardPostScanReview()

            is DocumentDetailAction.MoveToFolder -> withDoc { doc ->
                folderActions.move(eventEmitter, doc, action.folderId)
            }

            is DocumentDetailAction.CreateFolder -> viewModelScope.launch {
                folderActions.create(eventEmitter, action.name)
            }

            is DocumentDetailAction.CreateAndMoveToFolder -> withDoc { doc ->
                folderActions.createAndMove(eventEmitter, doc, action.name)
            }

            is DocumentDetailAction.AddDocumentReminder -> withDoc { doc ->
                reminderActions.upsert(eventEmitter, doc, action)
            }

            is DocumentDetailAction.DeleteDocumentReminder -> viewModelScope.launch {
                reminderActions.delete(eventEmitter, action.reminderId)
            }
        }
    }

    override fun onShareCompleted() = telemetry.onShareCompleted(flowId)

    override fun onShareFailed(errorType: String) {
        telemetry.onShareFailed(flowId, errorType)
        eventEmitter.trySend(DocumentDetailEvent.ShowError(R.string.error_share_no_app))
    }

    override fun onOpenFailed(errorType: String) {
        telemetry.onOpenFailed()
        eventEmitter.trySend(DocumentDetailEvent.ShowError(R.string.error_open_no_app))
    }

    override fun onPrintFailed(errorType: String) {
        telemetry.onPrintFailed()
        eventEmitter.trySend(DocumentDetailEvent.ShowError(R.string.error_print_failed))
    }

    private fun createA4Copy() {
        val doc = currentDoc() ?: return
        if (isCreatingA4Copy) return
        viewModelScope.launch {
            documentActions.createA4Copy(eventEmitter, doc.id) { isProcessing ->
                setA4CopyProcessing(isProcessing)
            }
        }
    }

    private fun setA4CopyProcessing(isProcessing: Boolean) {
        isCreatingA4Copy = isProcessing
        val current = _uiState.value as? DocumentDetailUiState.Success ?: return
        _uiState.value = current.copy(isCreatingA4Copy = isProcessing)
    }

    /** Guarded against a double tap: a second save while one is in flight is dropped. */
    private fun savePostScanReview(action: DocumentDetailAction.SavePostScanReview) {
        if (isSavingPostScanReview) return
        val doc = currentDoc() ?: return
        isSavingPostScanReview = true
        headerRecognition.cancel(resetState = false)
        viewModelScope.launch {
            try {
                postScanActions.save(viewModelScope, eventEmitter, doc, action)
            } finally {
                isSavingPostScanReview = false
            }
        }
    }

    private fun discardPostScanReview() {
        val doc = currentDoc() ?: return
        headerRecognition.cancel(resetState = false)
        postScanActions.discard(viewModelScope, eventEmitter, doc)
    }

    /**
     * A document whose file is already gone has no loaded model, so the id is recovered from the
     * flow id the workspace was opened with.
     */
    private fun deleteDocument() {
        val doc = currentDoc()
        viewModelScope.launch {
            if (doc != null) {
                documentActions.delete(eventEmitter, doc)
            } else {
                orphanDocumentId()?.let { documentActions.deleteOrphan(eventEmitter, it) }
            }
        }
    }

    private fun orphanDocumentId(): Long? = flowId.removePrefix("doc_").toLongOrNull()

    private fun successState(document: DocumentDetailUiModel) =
        DocumentDetailUiState.Success(
            document = document,
            isCreatingA4Copy = isCreatingA4Copy,
            isSmartSuggestionHandled = handledSmartSuggestionDocumentId == document.id
        )

    private fun markSmartSuggestionHandled(documentId: Long) {
        handledSmartSuggestionDocumentId = documentId
        val current = _uiState.value as? DocumentDetailUiState.Success ?: return
        if (current.document.id == documentId) {
            _uiState.value = current.copy(isSmartSuggestionHandled = true)
        }
    }

    private fun withDoc(block: suspend (DocumentDetailUiModel) -> Unit) {
        val doc = currentDoc() ?: return
        viewModelScope.launch { block(doc) }
    }

    private fun currentDoc(): DocumentDetailUiModel? =
        (_uiState.value as? DocumentDetailUiState.Success)?.document
}
