package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.analytics.AnalyticsTracker
import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.core.file.DisplayNameFormatter
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.DocumentRef
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.domain.intelligence.CorrectionMemoryTitlePatternPolicy
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentDueDateCandidate
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentDueDateCandidateDetector
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationLimit
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationResult
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRemindersRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.FoldersRepository
import com.rafaelpaula.beamdocs.documents.domain.model.FolderException
import com.rafaelpaula.beamdocs.core.billing.ProAccessManager
import com.rafaelpaula.beamdocs.core.preferences.DocumentSettingsRepository
import com.rafaelpaula.beamdocs.documents.domain.classifier.CategoryFolderAliases
import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderSuggestion
import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderSuggestionConfidence
import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderSuggestionPolicy
import com.rafaelpaula.beamdocs.documents.domain.intelligence.CorrectionMemorySignalFingerprint
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionResult
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionStatus
import com.rafaelpaula.beamdocs.documents.domain.reminders.ReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowEvent
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsRecorder
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.paywall.PaywallSource
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class DocumentDetailViewModel @Inject constructor(
    private val repository: DocumentsRepository,
    private val remindersRepository: DocumentRemindersRepository,
    private val foldersRepository: FoldersRepository,
    private val ocrScheduler: OcrScheduler,
    private val reminderScheduler: ReminderScheduler,
    private val dueDateCandidateDetector: DocumentDueDateCandidateDetector,
    private val settingsRepository: DocumentSettingsRepository,
    proAccessManager: ProAccessManager,
    private val analytics: AnalyticsTracker,
    private val errorTracker: ErrorTracker,
    private val documentStore: SecureDocumentStore,
    private val dispatchers: CoroutineDispatchers,
    private val createA4CopyUseCase: CreateA4CopyUseCase,
    private val correctionMemoryRepository: com.rafaelpaula.beamdocs.documents.domain.repository.CorrectionMemoryRepository,
    private val smartNamingShadowStatsRecorder: SmartNamingShadowStatsRecorder,
    private val finalPreSaveHeaderRecognition: FinalPreSaveHeaderRecognitionUseCase,
    private val privacyLogger: PrivacyLogger
) : ViewModel(), DocumentDetailController {

    private val _uiState = MutableStateFlow<DocumentDetailUiState>(DocumentDetailUiState.Loading)
    override val uiState: StateFlow<DocumentDetailUiState> = _uiState.asStateFlow()

    private val _preSaveHeaderRecognition = MutableStateFlow(PreSaveHeaderRecognitionUiState.Idle)
    override val preSaveHeaderRecognition: StateFlow<PreSaveHeaderRecognitionUiState> =
        _preSaveHeaderRecognition.asStateFlow()

    private val _events = Channel<DocumentDetailEvent>(Channel.BUFFERED)
    override val events = _events.receiveAsFlow()

    override val isPro: StateFlow<Boolean> = proAccessManager.isProUnlockedFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    override val folders = foldersRepository.getFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val scanCount: StateFlow<Int> = settingsRepository.scanCountFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private var flowId: String = ""
    private var observedDocumentId: Long? = null
    private var observedDocumentResolvesReadableThumbnail: Boolean? = null
    private var documentObserverJob: Job? = null
    private var documentEnrichmentJob: Job? = null
    private var preSaveHeaderRecognitionJob: Job? = null
    private var preSaveHeaderRecognitionDocumentId: Long? = null
    private var pendingPreSaveHeaderSeed: com.rafaelpaula.beamdocs.documents.ui.detail.PreSaveHeaderRecognitionSeed? = null
    private val appliedPreSaveHeaderSeedSessions = mutableSetOf<String>()
    private var isCreatingA4Copy: Boolean = false
    private var isSavingPostScanReview: Boolean = false
    private var routeEnteredAtMillis: Long = 0L
    private var activeRouteTelemetryKey: String? = null
    private var shellComposedLoggedForRouteKey: String? = null
    private var shellPlacedLoggedForDocumentId: Long? = null
    private var shellFirstDrawLoggedForDocumentId: Long? = null
    private var previewArtifactLoggedForDocumentId: Long? = null
    private var pdfPageZeroLoggedForDocumentId: Long? = null
    private var detailSuccessComposedLoggedForDocumentId: Long? = null
    private var openingControlPanelFirstDrawLoggedForDocumentId: Long? = null
    private var previewPanelFirstDrawLoggedForDocumentId: Long? = null
    private var controlPanelFirstDrawLoggedForDocumentId: Long? = null
    private var pdfPageZeroStateReadyLoggedForDocumentId: Long? = null

    override fun loadDocument(id: Long) {
        observeDocument(id, resolveReadableThumbnail = true)
    }

    fun onRouteEntered(
        id: Long,
        routeTelemetryKey: String,
        enteredAtMillis: Long = System.currentTimeMillis()
    ) {
        if (activeRouteTelemetryKey == routeTelemetryKey) return
        activeRouteTelemetryKey = routeTelemetryKey
        routeEnteredAtMillis = enteredAtMillis
        shellComposedLoggedForRouteKey = null
        shellPlacedLoggedForDocumentId = null
        shellFirstDrawLoggedForDocumentId = null
        previewArtifactLoggedForDocumentId = null
        pdfPageZeroLoggedForDocumentId = null
        detailSuccessComposedLoggedForDocumentId = null
        openingControlPanelFirstDrawLoggedForDocumentId = null
        previewPanelFirstDrawLoggedForDocumentId = null
        controlPanelFirstDrawLoggedForDocumentId = null
        pdfPageZeroStateReadyLoggedForDocumentId = null
        logWorkspaceEvent(id, "route_entered", phase = "navigation")
    }

    fun onShellComposed(id: Long, routeTelemetryKey: String) {
        if (shellComposedLoggedForRouteKey == routeTelemetryKey) return
        shellComposedLoggedForRouteKey = routeTelemetryKey
        logWorkspaceEvent(id, "shell_composed", phase = "composition")
    }

    fun onShellPlaced(id: Long) {
        if (shellPlacedLoggedForDocumentId == id) return
        shellPlacedLoggedForDocumentId = id
        logWorkspaceEvent(id, "shell_placed", phase = "layout")
    }

    fun onShellFirstDraw(id: Long) {
        if (shellFirstDrawLoggedForDocumentId == id) return
        shellFirstDrawLoggedForDocumentId = id
        logWorkspaceEvent(id, "shell_first_draw", phase = "draw")
    }

    fun onPreviewArtifactShown(id: Long, artifact: String) {
        if (previewArtifactLoggedForDocumentId == id) return
        previewArtifactLoggedForDocumentId = id
        logWorkspaceEvent(id, "preview_artifact_shown", phase = "draw", artifact = artifact)
    }

    fun onDetailSuccessComposed(id: Long) {
        if (detailSuccessComposedLoggedForDocumentId == id) return
        detailSuccessComposedLoggedForDocumentId = id
        logWorkspaceEvent(id, "detail_success_composed", phase = "composition")
    }

    fun onPreviewPanelFirstDraw(id: Long, artifact: String) {
        if (previewPanelFirstDrawLoggedForDocumentId == id) return
        previewPanelFirstDrawLoggedForDocumentId = id
        logWorkspaceEvent(id, "preview_panel_first_draw", phase = "draw", artifact = artifact)
    }

    fun onOpeningControlPanelFirstDraw(id: Long) {
        if (openingControlPanelFirstDrawLoggedForDocumentId == id) return
        openingControlPanelFirstDrawLoggedForDocumentId = id
        logWorkspaceEvent(id, "opening_control_panel_first_draw", phase = "draw")
    }

    fun onControlPanelFirstDraw(id: Long) {
        if (controlPanelFirstDrawLoggedForDocumentId == id) return
        controlPanelFirstDrawLoggedForDocumentId = id
        logWorkspaceEvent(id, "control_panel_first_draw", phase = "draw")
    }

    fun onPdfPageZeroStateReady(id: Long) {
        if (pdfPageZeroStateReadyLoggedForDocumentId == id) return
        pdfPageZeroStateReadyLoggedForDocumentId = id
        logWorkspaceEvent(id, "pdf_page_0_state_ready", phase = "state", artifact = "pdf_page")
    }

    fun onPdfPageZeroShown(id: Long) {
        if (pdfPageZeroLoggedForDocumentId == id) return
        pdfPageZeroLoggedForDocumentId = id
        logWorkspaceEvent(id, "pdf_page_0_shown", phase = "draw", artifact = "pdf_page")
    }

    fun onDetailBackTap(id: Long) {
        logWorkspaceEvent(id, "detail_back_tap", phase = "input")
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
        observedDocumentId = id
        observedDocumentResolvesReadableThumbnail = resolveReadableThumbnail
        documentObserverJob?.cancel()
        cancelPreSaveHeaderRecognition(resetState = true)
        documentObserverJob = viewModelScope.launch {
            combine(
                repository.getDocumentFlow(
                    id,
                    resolveReadableThumbnail = resolveReadableThumbnail
                ),
                remindersRepository.observeDocumentReminders(id)
            ) { doc, reminders -> doc to reminders }
                .collect { (doc, reminders) ->
                    if (doc == null) {
                        documentEnrichmentJob?.cancel()
                        _uiState.value = DocumentDetailUiState.FileNotFound
                        return@collect
                    }

                    if (!documentStore.exists(doc.fileUri)) {
                        documentEnrichmentJob?.cancel()
                        _uiState.value = DocumentDetailUiState.FileNotFound
                        return@collect
                    }

                    val activeReminder = reminders
                        .filterNot { it.isPending }
                        .minByOrNull { it.dueDate }
                    _uiState.value = DocumentDetailUiState.Success(
                        doc.toDetailUiModel(reminder = activeReminder),
                        isCreatingA4Copy = isCreatingA4Copy
                    )
                    applyPendingPreSaveHeaderSeedIfReady(doc.id)
                    scheduleDocumentEnrichment(doc, activeReminder)
                }
        }
    }

    private fun scheduleDocumentEnrichment(
        doc: DocumentItem,
        activeReminder: DocumentReminder?
    ) {
        documentEnrichmentJob?.cancel()
        documentEnrichmentJob = viewModelScope.launch(dispatchers.io) {
            val enrichment = loadDocumentEnrichment(doc)
            val current = _uiState.value as? DocumentDetailUiState.Success ?: return@launch
            if (current.document.id != doc.id) return@launch
            _uiState.value = current.copy(
                document = doc.toDetailUiModel(
                    preferredFolderName = enrichment.preferredFolderName,
                    preferredFolderId = enrichment.preferredFolderId,
                    preferredFolderMemoryRuleId = enrichment.preferredFolderMemoryRuleId,
                    learnedTitleProposal = enrichment.learnedTitleProposal,
                    canAutoPrefillLearnedTitle = enrichment.canAutoPrefillLearnedTitle,
                    hasCorrectionMemoryForIssuer = enrichment.hasCorrectionMemoryForIssuer,
                    ignoredSmartFingerprintKeys = enrichment.ignoredSmartFingerprintKeys,
                    acceptedSmartFingerprintKeys = enrichment.acceptedSmartFingerprintKeys,
                    folderName = enrichment.folderName,
                    ocrLayoutJson = enrichment.ocrLayoutJson,
                    dueDateCandidate = enrichment.dueDateCandidate,
                    reminder = activeReminder,
                    canCreateA4Copy = enrichment.canCreateA4Copy
                ),
                isCreatingA4Copy = isCreatingA4Copy
            )
        }
    }

    private suspend fun loadDocumentEnrichment(doc: DocumentItem): DocumentDetailEnrichment {
        val categoryFolderSuggestion = computeFolderSuggestion(doc.category, doc.analysisConfidence)
        val folderableCategory = categoryFolderSuggestion.allowedCategoryKey()
        val memoryFolderSuggestion = if (folderableCategory != null) {
            correctionMemoryRepository.getPreferredFolderForAnalysis(
                analysisType = doc.analysisType,
                issuer = doc.analysisIssuer,
                confidence = doc.analysisConfidence
            )
        } else {
            null
        }
        val preferredFolder = memoryFolderSuggestion?.folder
            ?: folderableCategory?.let { foldersRepository.getPreferredFolderForCategory(it) }

        val preferredFolderName = preferredFolder?.name
            ?: folderableCategory?.let { findExistingCategoryFolderName(it) }
        val folderName = doc.folderId
            ?.let { foldersRepository.getFolderById(it) }
            ?.name
        val learnedTitleProposal = resolveLearnedTitleProposal(doc)
        val hasCorrectionMemoryForIssuer = correctionMemoryRepository
            .hasCorrectionsForIssuer(doc.analysisIssuer)
        val ignoredSmartFingerprintKeys = settingsRepository.getIgnoredSmartSuggestionKeys(doc.id)
        val acceptedSmartFingerprintKeys = settingsRepository.getAcceptedSmartSuggestionKeys(doc.id)
        val ocrLayoutJson = if (doc.ocrStatus == OcrStatus.DONE) {
            repository.getReadyOcrLayoutJson(doc.id)
        } else {
            null
        }
        val dueDateCandidate = if (doc.ocrStatus == OcrStatus.DONE) {
            dueDateCandidateDetector.detect(doc.extractedText)
                ?.takeIf { it.isTodayOrFuture() }
        } else {
            null
        }
        return DocumentDetailEnrichment(
            preferredFolderName = preferredFolderName,
            preferredFolderId = preferredFolder?.id,
            preferredFolderMemoryRuleId = memoryFolderSuggestion?.sourceRuleId,
            learnedTitleProposal = learnedTitleProposal?.name,
            canAutoPrefillLearnedTitle = learnedTitleProposal?.canAutoPrefill == true,
            hasCorrectionMemoryForIssuer = hasCorrectionMemoryForIssuer,
            ignoredSmartFingerprintKeys = ignoredSmartFingerprintKeys,
            acceptedSmartFingerprintKeys = acceptedSmartFingerprintKeys,
            folderName = folderName,
            ocrLayoutJson = ocrLayoutJson,
            dueDateCandidate = dueDateCandidate,
            canCreateA4Copy = false
        )
    }

    private data class DocumentDetailEnrichment(
        val preferredFolderName: String?,
        val preferredFolderId: Long?,
        val preferredFolderMemoryRuleId: String?,
        val learnedTitleProposal: String?,
        val canAutoPrefillLearnedTitle: Boolean,
        val hasCorrectionMemoryForIssuer: Boolean,
        val ignoredSmartFingerprintKeys: Set<String>,
        val acceptedSmartFingerprintKeys: Set<String>,
        val folderName: String?,
        val ocrLayoutJson: String?,
        val dueDateCandidate: DocumentDueDateCandidate?,
        val canCreateA4Copy: Boolean
    )

    override fun onAction(action: DocumentDetailAction) {
        when (action) {
            is DocumentDetailAction.BackClick ->
                _events.trySend(DocumentDetailEvent.NavigateBack)

            is DocumentDetailAction.ShareClick -> {
                val doc = currentDoc() ?: return
                analytics.trackShareClicked(flowId, "detail")
                _events.trySend(DocumentDetailEvent.ShareDocument(doc))
            }

            is DocumentDetailAction.OpenPdfClick -> {
                val doc = currentDoc() ?: return
                _events.trySend(DocumentDetailEvent.OpenDocument(doc))
            }

            is DocumentDetailAction.PrintClick -> {
                val doc = currentDoc() ?: return
                _events.trySend(DocumentDetailEvent.PrintDocument(doc))
            }

            is DocumentDetailAction.CreateA4Copy ->
                createA4Copy()

            is DocumentDetailAction.SignClick -> {
                val doc = currentDoc() ?: return
                _events.trySend(DocumentDetailEvent.NavigateToSignDocument(doc.id))
            }

            is DocumentDetailAction.ToggleFavorite ->
                toggleFavorite(action.isFavorite)

            is DocumentDetailAction.RenameConfirm ->
                renameDocument(action.newName)

            is DocumentDetailAction.ChangeDocumentType ->
                changeDocumentType(action.documentType)

            is DocumentDetailAction.ForgetCorrectionMemoryForIssuer ->
                forgetCorrectionMemoryForIssuer()

            is DocumentDetailAction.DeleteClick ->
                deleteDocument()

            is DocumentDetailAction.DeleteOrphanClick ->
                deleteDocument()

            is DocumentDetailAction.RetryOcr ->
                retryOcr()

            is DocumentDetailAction.StartPreSaveHeaderRecognition ->
                startPreSaveHeaderRecognition()

            is DocumentDetailAction.CancelPreSaveHeaderRecognition ->
                cancelPreSaveHeaderRecognition(resetState = true)

            is DocumentDetailAction.SeedPreSaveHeaderRecognition ->
                seedPreSaveHeaderRecognition(action.seed)

            is DocumentDetailAction.ApplySuggestedName ->
                applySuggestedName(action.name)

            is DocumentDetailAction.ApplySmartName ->
                applySmartName(action.name)

            is DocumentDetailAction.ApplySmartFolder ->
                applySmartFolder(action.folderName, action.category)

            is DocumentDetailAction.ApplySmartEditedSuggestion ->
                applySmartEditedSuggestion(
                    name = action.name,
                    category = action.category,
                    folderName = action.folderName,
                    visibleProposedFolderName = action.visibleProposedFolderName
                )

            is DocumentDetailAction.IgnoreSmartSuggestion ->
                ignoreSmartSuggestion(action.proposedFolderName, action.suggestedName)

            is DocumentDetailAction.IgnoreSmartName ->
                ignoreSmartSuggestion(proposedFolderName = null, suggestedName = null)

            is DocumentDetailAction.SavePostScanReview ->
                savePostScanReview(
                    name = action.name,
                    folderId = action.folderId,
                    requiresSignature = action.requiresSignature,
                    signNow = action.signNow,
                    recordTitleCorrection = action.recordTitleCorrection,
                    smartNameApplied = action.smartNameApplied,
                    acceptedSmartFolderName = action.acceptedSmartFolderName,
                    proposedFolderName = action.proposedFolderName,
                    visibleSuggestedName = action.visibleSuggestedName,
                    nameOutcome = action.nameOutcome,
                    folderOutcome = action.folderOutcome
                )

            is DocumentDetailAction.DiscardPostScanReview ->
                discardPostScanReview()

            is DocumentDetailAction.MoveToFolder ->
                moveToFolder(action.folderId)
            is DocumentDetailAction.CreateFolder ->
                createFolder(action.name)
            is DocumentDetailAction.CreateAndMoveToFolder ->
                createAndMoveToFolder(action.name)

            is DocumentDetailAction.AddDocumentReminder ->
                addDocumentReminder(
                    existingReminderId = action.existingReminderId,
                    title = action.title,
                    dueDate = action.dueDate,
                    reminderOption = action.reminderOption,
                    source = action.source,
                    notificationsEnabled = action.notificationsEnabled
                )

            is DocumentDetailAction.DeleteDocumentReminder ->
                deleteDocumentReminder(action.reminderId)
        }
    }

    override fun onShareCompleted() = analytics.trackShareCompleted(flowId)

    override fun onShareFailed(errorType: String) {
        analytics.trackShareFailed(flowId, errorType)
        errorTracker.logNonFatalReason("share_failed")
        _events.trySend(DocumentDetailEvent.ShowError(R.string.error_share_no_app))
    }

    override fun onOpenFailed(errorType: String) {
        errorTracker.logNonFatalReason("open_pdf_failed")
        _events.trySend(DocumentDetailEvent.ShowError(R.string.error_open_no_app))
    }

    override fun onPrintFailed(errorType: String) {
        errorTracker.logNonFatalReason("print_pdf_failed")
        _events.trySend(DocumentDetailEvent.ShowError(R.string.error_print_failed))
    }

    private fun toggleFavorite(isFavorite: Boolean) {
        val doc = currentDoc() ?: return
        viewModelScope.launch {
            try {
                repository.updateFavorite(doc.id, isFavorite)
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "detail_toggle_favorite_failed")
                _events.send(DocumentDetailEvent.ShowError(R.string.error_save_changes_failed))
            }
        }
    }

    private fun renameDocument(newName: String) {
        val doc = currentDoc() ?: return
        viewModelScope.launch {
            try {
                repository.renameDocument(doc.id, newName)
                recordTitleCorrectionIfChanged(doc, newName)
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "rename_document_failed")
                _events.send(DocumentDetailEvent.ShowError(R.string.error_rename_failed))
            }
        }
    }

    private fun changeDocumentType(documentType: DocumentType) {
        val doc = currentDoc() ?: return
        if (doc.analysisType == documentType.name && doc.category == documentType.categoryKey) return
        viewModelScope.launch {
            try {
                repository.updateDocumentAnalysis(
                    id = doc.id,
                    category = documentType.categoryKey,
                    suggestedName = doc.suggestedName,
                    analysisType = documentType.name,
                    analysisIssuer = doc.analysisIssuer,
                    analysisDate = doc.analysisDate,
                    analysisConfidence = doc.analysisConfidence,
                    analysisSignalFingerprint = doc.analysisSignalFingerprint,
                    namingFinalPrivacyBand = doc.namingFinalPrivacyBand,
                    namingSuppressedFieldCount = doc.namingSuppressedFieldCount
                )
                recordDocumentTypeCorrectionIfAvailable(doc, documentType)
                _events.send(DocumentDetailEvent.ShowMessage(R.string.document_type_picker_saved))
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "change_document_type_failed")
                _events.send(DocumentDetailEvent.ShowError(R.string.error_save_changes_failed))
            }
        }
    }

    private fun applySmartName(name: String) {
        val doc = currentDoc() ?: return
        val trimmed = name.trim().takeIf { it.isNotBlank() } ?: return
        viewModelScope.launch {
            try {
                if (trimmed != doc.displayName) {
                    repository.renameDocumentWithNameSource(
                        doc.id,
                        trimmed,
                        DocumentNameSource.SMART_APPLIED
                    )
                    recordTitleCorrectionIfChanged(doc, trimmed)
                }
                repository.updateSmartMetadata(doc.id, doc.category, null)
                smartNamingShadowStatsRecorder.recordEvent(SmartNamingShadowEvent.APPLIED)
                recordAcceptedNameFingerprint(doc, fallbackName = trimmed)
                _events.send(DocumentDetailEvent.SmartSuggestionApplied)
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "apply_smart_name_failed")
                _events.send(DocumentDetailEvent.ShowError(R.string.error_apply_suggestion_failed))
            }
        }
    }

    private fun applySmartFolder(folderName: String, category: String?) {
        val doc = currentDoc() ?: return
        val proposed = folderName.trim().takeIf { it.isNotBlank() } ?: return
        viewModelScope.launch {
            try {
                val effectiveCategory = category ?: doc.category
                val targetFolderId =
                    ensureFolder(effectiveCategory, doc.analysisConfidence, proposed) ?: return@launch
                demoteMemoryFolderIfCorrected(doc, targetFolderId)
                repository.moveDocumentsToFolder(listOf(doc.id), targetFolderId)
                foldersRepository.recordFolderPreference(effectiveCategory, targetFolderId)
                correctionMemoryRepository.recordFolderCorrection(
                    analysisType = doc.analysisType,
                    issuer = doc.analysisIssuer,
                    folderId = targetFolderId,
                    confidence = doc.analysisConfidence
                )
                // Category is applied only when the caller passed one, i.e. the
                // user explicitly confirmed it. Keeps the name suggestion alive.
                if (category != null && category != doc.category) {
                    repository.updateSmartMetadata(doc.id, category, doc.suggestedName)
                }
                settingsRepository.recordSmartSuggestionAccepted(
                    doc.id,
                    SmartSuggestionFingerprint
                        .forFolder(proposed, doc.analysisConfidence)
                        .storageKey()
                )
                _events.send(DocumentDetailEvent.SmartSuggestionApplied)
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "apply_smart_folder_failed")
                _events.send(DocumentDetailEvent.ShowError(R.string.error_apply_suggestion_failed))
            }
        }
    }

    private fun applySmartEditedSuggestion(
        name: String,
        category: String?,
        folderName: String?,
        visibleProposedFolderName: String?
    ) {
        val doc = currentDoc() ?: return
        viewModelScope.launch {
            try {
                val trimmed = name.trim()
                val matchesSuggestion = trimmed.isNotBlank() && trimmed == doc.suggestedName?.trim()
                if (trimmed.isNotBlank() && trimmed != doc.displayName) {
                    repository.renameDocumentWithNameSource(
                        doc.id,
                        trimmed,
                        if (matchesSuggestion) {
                            DocumentNameSource.SMART_APPLIED
                        } else {
                            DocumentNameSource.USER
                        }
                    )
                    recordTitleCorrectionIfChanged(doc, trimmed)
                }
                val effectiveCategory = category ?: doc.category
                val targetFolderId = folderName
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?.let { ensureFolder(effectiveCategory, doc.analysisConfidence, it) }
                repository.updateSmartMetadata(doc.id, effectiveCategory, null)
                smartNamingShadowStatsRecorder.recordEvent(
                    if (matchesSuggestion) SmartNamingShadowEvent.APPLIED else SmartNamingShadowEvent.EDITED
                )
                recordAcceptedNameFingerprint(doc, fallbackName = null)
                recordAcceptedFolderFingerprint(
                    doc = doc,
                    fallbackFolderName = folderName ?: visibleProposedFolderName
                )

                if (targetFolderId != null) {
                    demoteMemoryFolderIfCorrected(doc, targetFolderId)
                    repository.moveDocumentsToFolder(listOf(doc.id), targetFolderId)
                    foldersRepository.recordFolderPreference(effectiveCategory, targetFolderId)
                    correctionMemoryRepository.recordFolderCorrection(
                        analysisType = doc.analysisType,
                        issuer = doc.analysisIssuer,
                        folderId = targetFolderId,
                        confidence = doc.analysisConfidence
                    )
                }
                _events.send(DocumentDetailEvent.SmartSuggestionApplied)
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "apply_smart_edited_suggestion_failed")
                _events.send(DocumentDetailEvent.ShowError(R.string.error_apply_suggestion_failed))
            }
        }
    }

    private fun ignoreSmartSuggestion(proposedFolderName: String?, suggestedName: String?) {
        val doc = currentDoc() ?: return
        // The same name can surface under two strings on two surfaces: PostScan
        // shows learnedTitleProposal, Detail shows doc.suggestedName. Record a
        // fingerprint for every distinct value so the ignore carries across both.
        val nameKeys = smartNameFingerprintKeys(doc, suggestedName, doc.suggestedName)
        val proposedFolder = proposedFolderName?.trim()?.takeIf { it.isNotBlank() }
            ?: visibleSmartFolderName(doc)
        if (nameKeys.isEmpty() && proposedFolder == null) return
        viewModelScope.launch {
            try {
                nameKeys.forEach { key ->
                    settingsRepository.recordSmartSuggestionIgnored(doc.id, key)
                }
                proposedFolder?.let {
                    settingsRepository.recordSmartSuggestionIgnored(
                        doc.id,
                        SmartSuggestionFingerprint
                            .forFolder(it, doc.analysisConfidence)
                            .storageKey()
                    )
                }
                // Category stays internal; ignored folder/name fingerprints hide
                // the visible suggestion without deleting classification metadata.
                repository.updateSmartMetadata(doc.id, doc.category, null)
                smartNamingShadowStatsRecorder.recordEvent(SmartNamingShadowEvent.IGNORED)
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "ignore_smart_suggestion_failed")
            }
        }
    }

    /**
     * Storage keys for every distinct visible representation of the name
     * suggestion (deduplicated after normalization). [fallbackNames] carry the
     * values a surface actually displayed, e.g. learnedTitleProposal, which can
     * differ from [DocumentDetailUiModel.suggestedName] (F10).
     */
    private fun smartNameFingerprintKeys(
        doc: DocumentDetailUiModel,
        vararg fallbackNames: String?
    ): List<String> =
        fallbackNames
            .mapNotNull { it?.trim()?.takeIf { value -> value.isNotBlank() } }
            .distinctBy { SmartSuggestionFingerprint.normalize(it) }
            .map { SmartSuggestionFingerprint.forName(it, doc.analysisConfidence).storageKey() }

    private suspend fun recordAcceptedNameFingerprint(
        doc: DocumentDetailUiModel,
        fallbackName: String?
    ) {
        smartNameFingerprintKeys(doc, doc.suggestedName, fallbackName).forEach { key ->
            settingsRepository.recordSmartSuggestionAccepted(doc.id, key)
        }
    }

    /**
     * One place that turns a per-field [SmartOutcome] into its persisted effects
     * (Slice 3 §3): accepted/ignored fingerprints for every distinct visible
     * value, plus the matching shadow event. Category is internal, so it records
     * nothing. [SmartOutcome.NONE] is a no-op. Correction memory for
     * [SmartOutcome.CORRECTED] and the single updateSmartMetadata call stay with
     * the caller, which knows the corrected title and the whole-review scope.
     */
    private suspend fun recordSmartOutcome(
        doc: DocumentDetailUiModel,
        field: SmartSuggestionField,
        outcome: SmartOutcome,
        values: List<String>
    ) {
        if (outcome == SmartOutcome.NONE) return
        val keys = when (field) {
            SmartSuggestionField.NAME -> smartNameFingerprintKeys(doc, *values.toTypedArray())
            SmartSuggestionField.FOLDER -> smartFolderFingerprintKeys(doc, values)
            SmartSuggestionField.CATEGORY -> emptyList()
        }
        when (outcome) {
            SmartOutcome.AUTO_APPLIED_UNREVIEWED,
            SmartOutcome.CONFIRMED ->
                keys.forEach { settingsRepository.recordSmartSuggestionAccepted(doc.id, it) }
            SmartOutcome.IGNORED_IMPLICIT,
            SmartOutcome.CORRECTED,
            SmartOutcome.REJECTED ->
                keys.forEach { settingsRepository.recordSmartSuggestionIgnored(doc.id, it) }
            SmartOutcome.NONE -> Unit
        }
        val event = when (outcome) {
            SmartOutcome.AUTO_APPLIED_UNREVIEWED -> SmartNamingShadowEvent.AUTO_APPLIED
            SmartOutcome.CONFIRMED -> SmartNamingShadowEvent.APPLIED
            SmartOutcome.IGNORED_IMPLICIT -> SmartNamingShadowEvent.AUTO_IGNORED
            SmartOutcome.CORRECTED -> SmartNamingShadowEvent.EDITED
            SmartOutcome.REJECTED -> SmartNamingShadowEvent.IGNORED
            SmartOutcome.NONE -> null
        }
        event?.let { smartNamingShadowStatsRecorder.recordEvent(it) }
    }

    private fun smartFolderFingerprintKeys(
        doc: DocumentDetailUiModel,
        values: List<String>
    ): List<String> =
        values
            .mapNotNull { it.trim().takeIf { value -> value.isNotBlank() } }
            .distinctBy { SmartSuggestionFingerprint.normalize(it) }
            .map { SmartSuggestionFingerprint.forFolder(it, doc.analysisConfidence).storageKey() }

    private suspend fun recordAcceptedFolderFingerprint(
        doc: DocumentDetailUiModel,
        fallbackFolderName: String?
    ) {
        val acceptedValue = fallbackFolderName?.trim()?.takeIf { it.isNotBlank() }
            ?: visibleSmartFolderName(doc)
            ?: return
        settingsRepository.recordSmartSuggestionAccepted(
            doc.id,
            SmartSuggestionFingerprint
                .forFolder(acceptedValue, doc.analysisConfidence)
                .storageKey()
        )
    }

    private fun visibleSmartFolderName(doc: DocumentDetailUiModel): String? =
        doc.preferredFolderName

    private fun savePostScanReview(
        name: String,
        folderId: Long?,
        requiresSignature: Boolean,
        signNow: Boolean,
        recordTitleCorrection: Boolean,
        smartNameApplied: Boolean,
        acceptedSmartFolderName: String?,
        proposedFolderName: String?,
        visibleSuggestedName: String? = null,
        nameOutcome: SmartOutcome = SmartOutcome.NONE,
        folderOutcome: SmartOutcome = SmartOutcome.NONE
    ) {
        if (isSavingPostScanReview) return
        val doc = currentDoc() ?: return
        isSavingPostScanReview = true
        cancelPreSaveHeaderRecognition(resetState = false)
        // Outcome mode is Slice 3's path, used once Slice 5 makes the screen
        // compute per-field outcomes. Until then callers leave both NONE and the
        // legacy smartNameApplied/acceptedSmartFolderName branch runs unchanged.
        val outcomeMode = nameOutcome != SmartOutcome.NONE || folderOutcome != SmartOutcome.NONE
        viewModelScope.launch {
            try {
                val trimmedName = name.trim()
                val nameIsCorrected = outcomeMode && nameOutcome == SmartOutcome.CORRECTED
                val shouldRecordTitleCorrection = trimmedName.isNotBlank() &&
                    trimmedName != doc.displayName &&
                    (recordTitleCorrection || nameIsCorrected)
                if (trimmedName.isNotBlank() && trimmedName != doc.displayName) {
                    val nameSource = when {
                        outcomeMode -> when (nameOutcome) {
                            SmartOutcome.CONFIRMED,
                            SmartOutcome.AUTO_APPLIED_UNREVIEWED -> DocumentNameSource.SMART_APPLIED
                            else -> DocumentNameSource.USER
                        }
                        recordTitleCorrection -> DocumentNameSource.USER
                        smartNameApplied -> DocumentNameSource.SMART_APPLIED
                        else -> DocumentNameSource.USER
                    }
                    repository.renameDocumentWithNameSource(doc.id, trimmedName, nameSource)
                    if (!outcomeMode && shouldRecordTitleCorrection) {
                        smartNamingShadowStatsRecorder.recordEvent(SmartNamingShadowEvent.EDITED)
                    }
                }
                if (outcomeMode) {
                    recordSmartOutcome(
                        doc = doc,
                        field = SmartSuggestionField.NAME,
                        outcome = nameOutcome,
                        values = listOfNotNull(visibleSuggestedName, trimmedName)
                    )
                    recordSmartOutcome(
                        doc = doc,
                        field = SmartSuggestionField.FOLDER,
                        outcome = folderOutcome,
                        values = listOfNotNull(acceptedSmartFolderName ?: proposedFolderName)
                    )
                    if (nameOutcome != SmartOutcome.NONE || folderOutcome != SmartOutcome.NONE) {
                        repository.updateSmartMetadata(doc.id, doc.category, null)
                    }
                } else {
                    if (smartNameApplied && trimmedName.isNotBlank()) {
                        smartNamingShadowStatsRecorder.recordEvent(SmartNamingShadowEvent.APPLIED)
                        recordAcceptedNameFingerprint(doc, fallbackName = trimmedName)
                    }
                }
                val resolvedProposedFolderId = if (folderId == null) {
                    resolveProposedFolderId(proposedFolderName, doc.category, doc.analysisConfidence)
                } else {
                    null
                }
                val effectiveFolderId = folderId ?: resolvedProposedFolderId
                val shouldRecordFolderLearning = folderId != null || resolvedProposedFolderId != null
                if (!outcomeMode) {
                    acceptedSmartFolderName
                        ?.trim()
                        ?.takeIf { it.isNotBlank() }
                        ?.let { acceptedFolder ->
                            recordAcceptedFolderFingerprint(doc, fallbackFolderName = acceptedFolder)
                        }
                    if (smartNameApplied || !acceptedSmartFolderName.isNullOrBlank()) {
                        repository.updateSmartMetadata(doc.id, doc.category, null)
                    }
                }
                demoteMemoryFolderIfCorrected(doc, effectiveFolderId)
                repository.moveDocumentsToFolder(listOf(doc.id), effectiveFolderId)
                repository.updateRequiresSignature(doc.id, requiresSignature)
                if (doc.isPending) {
                    when (repository.commitPendingDocumentWithinLimit(doc.id, documentCreationLimit())) {
                        is DocumentCreationResult.Committed -> Unit
                        DocumentCreationResult.LimitReached -> {
                            _events.send(DocumentDetailEvent.NavigateToPaywall(PaywallSource.DOCUMENT_LIMIT))
                            return@launch
                        }
                        DocumentCreationResult.NotFound -> error("Pending document disappeared before commit")
                        is DocumentCreationResult.Created -> error("Pending document commit returned creation result")
                    }
                    enqueuePostScanOcrBestEffort(doc.id)
                    remindersRepository.commitPendingReminders(doc.id)
                    remindersRepository.getDocumentReminders(doc.id)
                        .filter { !it.isPending }
                        .forEach { reminder ->
                            runCatching { reminderScheduler.schedule(reminder) }
                        }
                    if (doc.sourceType == SOURCE_TYPE_SCAN) {
                        settingsRepository.incrementScanCount()
                    }
                }

                if (signNow) {
                    _events.send(DocumentDetailEvent.NavigateToSignDocument(doc.id))
                } else {
                    _events.send(DocumentDetailEvent.PostScanReviewSaved)
                }
                recordPostScanSaveLearning(
                    doc = doc,
                    effectiveFolderId = effectiveFolderId,
                    correctedTitle = trimmedName.takeIf { shouldRecordTitleCorrection },
                    shouldRecordFolderLearning = shouldRecordFolderLearning
                )
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "post_scan_review_save_failed")
                _events.send(DocumentDetailEvent.ShowError(R.string.error_save_changes_failed))
            } finally {
                isSavingPostScanReview = false
            }
        }
    }

    private suspend fun enqueuePostScanOcrBestEffort(documentId: Long) {
        // Read a fresh snapshot: OCR queued at finalize time may have completed
        // (or still be running) while the user reviewed. If the read itself
        // fails we fall through and enqueue — never silently skip OCR.
        val snapshot = runCatching {
            repository.getDocumentSnapshot(documentId, resolveReadableThumbnail = false)
        }.getOrNull()

        val shouldEnqueue = snapshot == null || PostScanOcrEnqueuePolicy.shouldEnqueuePostScanOcr(
            ocrStatus = snapshot.ocrStatus,
            hasExtractedText = !snapshot.extractedText.isNullOrBlank()
        )
        if (!shouldEnqueue) return

        runCatching {
            repository.updateOcrStatus(documentId, null, OcrStatus.PENDING)
            ocrScheduler.enqueue(documentId)
        }.onFailure { error ->
            errorTracker.logNonFatal(error, "post_scan_review_ocr_enqueue_failed")
            runCatching {
                repository.updateOcrStatus(documentId, null, OcrStatus.FAILED)
            }
        }
    }

    private fun startPreSaveHeaderRecognition() {
        val doc = currentDoc() ?: return
        if (!doc.isPending) return
        if (_preSaveHeaderRecognition.value.shouldKeepStagedSeed()) return
        if (preSaveHeaderRecognitionDocumentId == doc.id && preSaveHeaderRecognitionJob?.isActive == true) return

        preSaveHeaderRecognitionJob?.cancel()
        preSaveHeaderRecognitionDocumentId = doc.id
        _preSaveHeaderRecognition.value = PreSaveHeaderRecognitionUiState.Running.copy(
            source = PreSaveHeaderRecognitionSource.FINAL
        )
        privacyLogger.debug(
            SafeErrorCode.of("presave_header_final_fallback_started"),
            PrivacyMetadata.of("source" to PrivacySafeString.safe(SOURCE_FINAL))
        )
        preSaveHeaderRecognitionJob = viewModelScope.launch {
            val result = runCatching {
                finalPreSaveHeaderRecognition(
                    pdfRef = doc.fileUri,
                    createdAtMillis = System.currentTimeMillis()
                )
            }.getOrElse { error ->
                if (error is CancellationException) throw error
                errorTracker.logNonFatal(error, "presave_header_recognition_failed")
                PreSaveHeaderRecognitionResult(status = PreSaveHeaderRecognitionStatus.FAILED)
            }
            if (preSaveHeaderRecognitionDocumentId == doc.id) {
                _preSaveHeaderRecognition.value = PreSaveHeaderRecognitionUiState(
                    status = result.status,
                    result = result,
                    source = PreSaveHeaderRecognitionSource.FINAL
                )
            }
        }
    }

    private fun seedPreSaveHeaderRecognition(seed: PreSaveHeaderRecognitionSeed) {
        pendingPreSaveHeaderSeed = seed
        applyPendingPreSaveHeaderSeedIfReady(currentDoc()?.id)
    }

    private fun applyPendingPreSaveHeaderSeedIfReady(currentDocumentId: Long?) {
        val seed = pendingPreSaveHeaderSeed ?: return
        if (currentDocumentId != seed.documentId) return
        if (!appliedPreSaveHeaderSeedSessions.add(seed.sessionId) && seed.status == _preSaveHeaderRecognition.value.status) {
            return
        }
        if (seed.source != PreSaveHeaderRecognitionSource.STAGED) return
        if (seed.status == PreSaveHeaderRecognitionStatus.FAILED) {
            if (_preSaveHeaderRecognition.value.source == PreSaveHeaderRecognitionSource.STAGED) {
                _preSaveHeaderRecognition.value = PreSaveHeaderRecognitionUiState.Idle
            }
            return
        }
        preSaveHeaderRecognitionJob?.cancel()
        preSaveHeaderRecognitionJob = null
        preSaveHeaderRecognitionDocumentId = seed.documentId
        _preSaveHeaderRecognition.value = PreSaveHeaderRecognitionUiState(
            status = seed.status,
            result = seed.result,
            source = seed.source
        )
        privacyLogger.debug(
            SafeErrorCode.of("presave_header_seed_applied"),
            PrivacyMetadata.of(
                "status" to PrivacySafeString.safe(seed.status.name.lowercase(java.util.Locale.US)),
                "confidenceBand" to PrivacySafeString.safe(
                    (seed.result?.confidenceBand ?: com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderConfidenceBand.NONE)
                        .name
                        .lowercase(java.util.Locale.US)
                ),
                "source" to PrivacySafeString.safe(SOURCE_STAGED)
            )
        )
    }

    private fun cancelPreSaveHeaderRecognition(resetState: Boolean) {
        preSaveHeaderRecognitionJob?.cancel()
        preSaveHeaderRecognitionJob = null
        preSaveHeaderRecognitionDocumentId = null
        if (resetState) {
            _preSaveHeaderRecognition.value = PreSaveHeaderRecognitionUiState.Idle
        }
    }

    private fun PreSaveHeaderRecognitionUiState.shouldKeepStagedSeed(): Boolean =
        source == PreSaveHeaderRecognitionSource.STAGED &&
            (
                status == PreSaveHeaderRecognitionStatus.RUNNING ||
                    status == PreSaveHeaderRecognitionStatus.READY ||
                    status == PreSaveHeaderRecognitionStatus.NO_SIGNAL
                )

    private fun recordPostScanSaveLearning(
        doc: DocumentDetailUiModel,
        effectiveFolderId: Long?,
        correctedTitle: String?,
        shouldRecordFolderLearning: Boolean
    ) {
        viewModelScope.launch {
            runCatching {
                correctedTitle?.let { title ->
                    recordTitleCorrectionIfChanged(doc, title)
                }
                if (shouldRecordFolderLearning) {
                    foldersRepository.recordFolderPreference(doc.category, effectiveFolderId)
                    correctionMemoryRepository.recordFolderCorrection(
                        analysisType = doc.analysisType,
                        issuer = doc.analysisIssuer,
                        folderId = effectiveFolderId,
                        confidence = doc.analysisConfidence
                    )
                }
            }.onFailure { error ->
                errorTracker.logNonFatal(error, "post_scan_review_learning_failed")
            }
        }
    }

    /**
     * Resolves a Smart-proposed folder name to an existing or newly created folder id.
     * Silently no-ops (returns null) when no proposal is available or folder
     * creation fails (e.g. duplicate / too long).
     *
     * Existing aliases across languages are reused via [CategoryFolderAliases]
     * so a language switch never creates a duplicate category folder.
     */
    private suspend fun resolveProposedFolderId(
        proposedFolderName: String?,
        category: String?,
        analysisConfidence: Float?
    ): Long? {
        val proposed = proposedFolderName?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val folderableCategory = computeFolderSuggestion(category, analysisConfidence).allowedCategoryKey() ?: return null
        val existingFolders = foldersRepository.getFolders().first()
        val existing = existingFolders.firstOrNull { it.name.equals(proposed, ignoreCase = true) }
            ?: existingFolders.firstOrNull { CategoryFolderAliases.matches(folderableCategory, it.name) }
        if (existing != null) return existing.id
        return try {
            foldersRepository.createFolder(proposed)
        } catch (e: FolderException) {
            null
        }
    }

    private fun moveToFolder(folderId: Long?) {
        val doc = currentDoc() ?: return
        viewModelScope.launch {
            try {
                applyMoveToFolder(doc, folderId)
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "detail_move_to_folder_failed")
                _events.send(DocumentDetailEvent.ShowError(R.string.error_move_failed))
            }
        }
    }

    private fun createFolder(name: String) {
        viewModelScope.launch {
            try {
                val folderId = foldersRepository.createFolder(name)
                _events.send(DocumentDetailEvent.FolderCreated(folderId))
            } catch (e: FolderException.FolderAlreadyExists) {
                _events.send(DocumentDetailEvent.ShowError(R.string.error_folder_already_exists))
            } catch (e: FolderException.FolderNameTooLong) {
                _events.send(DocumentDetailEvent.ShowError(R.string.error_folder_name_too_long))
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "post_scan_create_folder_failed")
                _events.send(DocumentDetailEvent.ShowError(R.string.error_folder_create_failed))
            }
        }
    }

    private suspend fun ensureFolder(category: String?, analysisConfidence: Float?, name: String): Long? {
        val folderableCategory = computeFolderSuggestion(category, analysisConfidence).allowedCategoryKey() ?: return null
        val folders = foldersRepository.getFolders().first()
        val existing = folders.firstOrNull { it.name.equals(name, ignoreCase = true) }
            ?: folders.firstOrNull { folder ->
                CategoryFolderAliases.matches(folderableCategory, folder.name)
            }

        return existing?.id ?: foldersRepository.createFolder(name)
    }

    private fun computeFolderSuggestion(category: String?, analysisConfidence: Float?): FolderSuggestion =
        FolderSuggestionPolicy.computeFolderSuggestion(
            categoryKey = category,
            confidence = FolderSuggestionConfidence.fromAnalysisConfidence(analysisConfidence)
        )

    private fun FolderSuggestion.allowedCategoryKey(): String? =
        (this as? FolderSuggestion.Allowed)?.categoryKey

    private suspend fun recordTitleCorrectionIfChanged(doc: DocumentDetailUiModel, newName: String) {
        val trimmedName = newName.trim()
        if (trimmedName.isBlank() || trimmedName == doc.displayName) return
        correctionMemoryRepository.recordTitleCorrection(
            analysisType = doc.analysisType,
            issuer = doc.analysisIssuer,
            title = trimmedName,
            confidence = doc.analysisConfidence
        )
    }

    private suspend fun recordDocumentTypeCorrectionIfAvailable(
        doc: DocumentDetailUiModel,
        correctedType: DocumentType
    ) {
        val fingerprint = doc.analysisSignalFingerprint
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: return
        correctionMemoryRepository.recordDocumentTypeCorrection(
            analysisType = doc.analysisType,
            issuer = doc.analysisIssuer,
            signalFingerprint = CorrectionMemorySignalFingerprint(fingerprint),
            correctedType = correctedType,
            confidence = doc.analysisConfidence
        )
    }

    private fun forgetCorrectionMemoryForIssuer() {
        val doc = currentDoc() ?: return
        if (doc.analysisIssuer.isNullOrBlank() || !doc.hasCorrectionMemoryForIssuer) return
        viewModelScope.launch {
            try {
                correctionMemoryRepository.forgetCorrectionsForIssuer(doc.analysisIssuer)
                _events.send(DocumentDetailEvent.ShowMessage(R.string.correction_memory_forget_issuer_done))
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "forget_correction_memory_for_issuer_failed")
                _events.send(DocumentDetailEvent.ShowError(R.string.error_save_changes_failed))
            }
        }
    }

    private fun createAndMoveToFolder(name: String) {
        val doc = currentDoc() ?: return
        viewModelScope.launch {
            try {
                val folderId = foldersRepository.createFolder(name)
                applyMoveToFolder(doc, folderId)
            } catch (e: FolderException.FolderAlreadyExists) {
                _events.send(DocumentDetailEvent.ShowError(R.string.error_folder_already_exists))
            } catch (e: FolderException.FolderNameTooLong) {
                _events.send(DocumentDetailEvent.ShowError(R.string.error_folder_name_too_long))
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "detail_create_and_move_folder_failed")
                _events.send(DocumentDetailEvent.ShowError(R.string.error_move_failed))
            }
        }
    }

    private suspend fun applyMoveToFolder(doc: DocumentDetailUiModel, folderId: Long?) {
        repository.moveDocumentsToFolder(listOf(doc.id), folderId)
        demoteMemoryFolderIfCorrected(doc, folderId)
        foldersRepository.recordFolderPreference(doc.category, folderId)

        // Record correction memory (Explicit user action: Move)
        correctionMemoryRepository.recordFolderCorrection(
            analysisType = doc.analysisType,
            issuer = doc.analysisIssuer,
            folderId = folderId,
            confidence = doc.analysisConfidence
        )
    }

    private fun applySuggestedName(name: String) {
        val doc = currentDoc() ?: return
        viewModelScope.launch {
            try {
                repository.renameDocumentWithNameSource(
                    doc.id,
                    name,
                    DocumentNameSource.SMART_APPLIED
                )
                smartNamingShadowStatsRecorder.recordEvent(SmartNamingShadowEvent.APPLIED)
                recordTitleCorrectionIfChanged(doc, name)
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "rename_document_failed")
                _events.send(DocumentDetailEvent.ShowError(R.string.error_rename_failed))
            }
        }
    }

    private suspend fun demoteMemoryFolderIfCorrected(
        doc: DocumentDetailUiModel,
        selectedFolderId: Long?
    ) {
        val ruleId = doc.preferredFolderMemoryRuleId ?: return
        if (doc.preferredFolderId != selectedFolderId) {
            correctionMemoryRepository.demoteRule(ruleId, "folder_corrected")
        }
    }

    private fun addDocumentReminder(
        existingReminderId: String?,
        title: String,
        dueDate: String,
        reminderOption: DocumentReminderOption,
        source: DocumentReminderSource,
        notificationsEnabled: Boolean
    ) {
        val doc = currentDoc() ?: return
        viewModelScope.launch {
            try {
                val now = System.currentTimeMillis()
                val existingReminder = existingReminderId?.let { remindersRepository.getReminder(it) }
                val reminder = DocumentReminder(
                    reminderId = existingReminder?.reminderId ?: UUID.randomUUID().toString(),
                    documentId = doc.id,
                    title = title.trim().ifBlank { doc.displayName },
                    dueDate = dueDate,
                    reminderOption = reminderOption,
                    source = source,
                    isPending = doc.isPending,
                    createdAt = existingReminder?.createdAt ?: now,
                    updatedAt = now
                )
                remindersRepository.upsertReminder(reminder)
                if (!doc.isPending) {
                    runCatching { reminderScheduler.schedule(reminder) }
                }
                _events.send(DocumentDetailEvent.ReminderSaved(notificationsEnabled))
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "add_document_reminder_failed")
                _events.send(DocumentDetailEvent.ShowError(R.string.error_save_changes_failed))
            }
        }
    }

    private fun deleteDocumentReminder(reminderId: String) {
        viewModelScope.launch {
            try {
                remindersRepository.deleteReminder(reminderId)
                reminderScheduler.cancel(reminderId)
                _events.send(DocumentDetailEvent.ShowMessage(R.string.reminder_deleted))
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "delete_document_reminder_failed")
                _events.send(DocumentDetailEvent.ShowError(R.string.error_save_changes_failed))
            }
        }
    }

    private fun createA4Copy() {
        val doc = currentDoc() ?: return
        if (isCreatingA4Copy) return

        viewModelScope.launch {
            setA4CopyProcessing(true)
            val result = try {
                createA4CopyUseCase(doc.id)
            } catch (_: Exception) {
                CreateA4CopyResult.Failure(CreateA4CopyError.SaveFailed)
            } finally {
                setA4CopyProcessing(false)
            }
            when (result) {
                is CreateA4CopyResult.Success ->
                    _events.send(DocumentDetailEvent.ShowMessage(R.string.detail_a4_copy_success))
                is CreateA4CopyResult.Failure -> {
                    if (result.error == CreateA4CopyError.LimitReached) {
                        _events.send(DocumentDetailEvent.NavigateToPaywall(PaywallSource.DOCUMENT_LIMIT))
                    } else {
                        _events.send(DocumentDetailEvent.ShowError(R.string.detail_a4_copy_error))
                    }
                }
            }
        }
    }

    private fun setA4CopyProcessing(isProcessing: Boolean) {
        isCreatingA4Copy = isProcessing
        val current = _uiState.value as? DocumentDetailUiState.Success ?: return
        _uiState.value = current.copy(isCreatingA4Copy = isProcessing)
    }

    private fun DocumentDueDateCandidate.isTodayOrFuture(): Boolean =
        try {
            !LocalDate.parse(dueDate).isBefore(LocalDate.now())
        } catch (_: DateTimeParseException) {
            false
        }

    private suspend fun resolveLearnedTitleProposal(doc: DocumentItem): LearnedTitleProposal? {
        val signal = correctionMemoryRepository.getTitleMemorySignal(
            analysisType = doc.analysisType,
            issuer = doc.analysisIssuer,
            title = doc.suggestedName,
            confidence = doc.analysisConfidence,
            analysisDate = doc.analysisDate,
            createdAtMillis = doc.createdAt
        ) ?: return null
        val currentName = DisplayNameFormatter.fromPdfFileName(doc.fileName)
        val learnedName = CorrectionMemoryTitlePatternPolicy
            .userVisibleTitleForTargetKey(signal.normalizedTitleKey)
            .takeIf { it.isNotBlank() }
            ?: return null
        val canShowProposal = signal.positiveCount >= MIN_LEARNED_TITLE_SUPPORT &&
            signal.score >= MIN_LEARNED_TITLE_SCORE &&
            signal.scoreGap >= MIN_LEARNED_TITLE_SCORE_GAP &&
            signal.negativeCount == 0 &&
            !learnedName.equals(currentName, ignoreCase = true)
        if (!canShowProposal) return null

        return LearnedTitleProposal(
            name = learnedName,
            canAutoPrefill = signal.positiveCount >= MIN_LEARNED_TITLE_AUTOFILL_SUPPORT &&
                signal.score >= MIN_LEARNED_TITLE_AUTOFILL_SCORE &&
                signal.scoreGap >= MIN_LEARNED_TITLE_AUTOFILL_SCORE_GAP
        )
    }

    private data class LearnedTitleProposal(
        val name: String,
        val canAutoPrefill: Boolean
    )

    private suspend fun findExistingCategoryFolderName(category: String): String? {
        return foldersRepository.getFolders()
            .first()
            .firstOrNull { folder -> CategoryFolderAliases.matches(category, folder.name) }
            ?.name
    }

    private fun deleteDocument() {
        val doc = currentDoc() ?: run {
            // FileNotFound state - delete orphan by id stored in flowId
            viewModelScope.launch {
                val id = flowId.removePrefix("doc_").toLongOrNull() ?: return@launch
                runCatching { repository.deleteDocument(id) }
                _events.send(DocumentDetailEvent.NavigateBack)
            }
            return
        }
        viewModelScope.launch {
            try {
                repository.deleteDocument(doc.id)
                _events.send(DocumentDetailEvent.NavigateBack)
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "delete_document_failed")
                _events.send(DocumentDetailEvent.ShowError(R.string.error_delete_failed))
            }
        }
    }

    private fun discardPostScanReview() {
        val doc = currentDoc() ?: return
        cancelPreSaveHeaderRecognition(resetState = false)
        if (!doc.isPending) {
            _events.trySend(DocumentDetailEvent.NavigateBack)
            return
        }
        _events.trySend(DocumentDetailEvent.PostScanReviewDiscarded)
        viewModelScope.launch(dispatchers.io + NonCancellable) {
            try {
                ocrScheduler.cancel(doc.id)
                repository.deleteDocument(doc.id)
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "discard_post_scan_cleanup_failed")
            }
        }
    }

    private fun retryOcr() {
        val doc = currentDoc() ?: return
        viewModelScope.launch {
            try {
                repository.updateOcrStatus(doc.id, null, OcrStatus.PENDING)
                ocrScheduler.enqueue(doc.id)
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "detail_ocr_retry_enqueue_failed")
                repository.updateOcrStatus(doc.id, null, OcrStatus.FAILED)
                _events.send(DocumentDetailEvent.ShowError(R.string.ocr_status_failed))
            }
        }
    }

    private fun currentDoc(): DocumentDetailUiModel? =
        (_uiState.value as? DocumentDetailUiState.Success)?.document

    private fun logWorkspaceEvent(
        documentId: Long,
        event: String,
        phase: String,
        artifact: String? = null
    ) {
        val durationMs = (System.currentTimeMillis() - routeEnteredAtMillis)
            .takeIf { routeEnteredAtMillis > 0L }
            ?: 0L
        privacyLogger.debug(
            SafeErrorCode.of("document_workspace_event"),
            PrivacyMetadata.of(
                "documentRef" to DocumentRef.fromId(documentId).asMetadataValue(),
                "event" to PrivacySafeString.safe(event),
                "phase" to PrivacySafeString.safe(phase),
                "artifact" to PrivacySafeString.safe(artifact ?: "none"),
                "durationMs" to PrivacySafeString.count(durationMs),
                "dispatcher" to PrivacySafeString.safe("ui")
            )
        )
    }

    private fun documentCreationLimit(): DocumentCreationLimit =
        if (isPro.value) DocumentCreationLimit.Unlimited else DocumentCreationLimit.Free()

    private companion object {
        const val SOURCE_STAGED = "staged"
        const val SOURCE_FINAL = "final"
        const val MIN_LEARNED_TITLE_SUPPORT = 3
        const val MIN_LEARNED_TITLE_SCORE = 75
        const val MIN_LEARNED_TITLE_SCORE_GAP = 20
        const val MIN_LEARNED_TITLE_AUTOFILL_SUPPORT = 5
        const val MIN_LEARNED_TITLE_AUTOFILL_SCORE = 90
        const val MIN_LEARNED_TITLE_AUTOFILL_SCORE_GAP = 25
    }
}
