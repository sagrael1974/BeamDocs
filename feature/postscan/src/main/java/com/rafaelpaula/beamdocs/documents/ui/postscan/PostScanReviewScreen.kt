package com.rafaelpaula.beamdocs.documents.ui.postscan

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.core.content.ContextCompat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.file.PdfPageOpenResult
import com.rafaelpaula.beamdocs.core.file.PdfPageRenderPriority
import com.rafaelpaula.beamdocs.core.file.PdfPageRepositoryEntryPoints
import com.rafaelpaula.beamdocs.core.file.PdfPageResult
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.ShareManager
import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomSheetDragHandle
import com.rafaelpaula.beamdocs.core.ui.debug.DebugTimelineLogger
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.model.MAX_FOLDER_NAME_LENGTH
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderSuggestionConfidence
import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderSuggestionPolicy
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderDatePickerDialog
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderOptionRow
import com.rafaelpaula.beamdocs.documents.ui.contract.formatLocalizedDate
import com.rafaelpaula.beamdocs.documents.ui.contract.handleOpen
import com.rafaelpaula.beamdocs.documents.ui.contract.handlePrint
import com.rafaelpaula.beamdocs.documents.ui.contract.handleShare
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette
import com.rafaelpaula.beamdocs.documents.ui.contract.toReminderIsoDate
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailController
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailEvent
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.contract.PreSaveHeaderRecognitionSeed
import com.rafaelpaula.beamdocs.documents.ui.contract.PreSaveHeaderRecognitionUiState
import com.rafaelpaula.beamdocs.documents.ui.contract.SmartOutcome
import com.rafaelpaula.beamdocs.documents.ui.contract.SmartSuggestionUiInput
import com.rafaelpaula.beamdocs.documents.ui.contract.SmartSuggestionUiPolicy
import com.rafaelpaula.beamdocs.documents.ui.contract.AnalysisSummaryUi
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.*
import com.rafaelpaula.beamdocs.documents.ui.postscan.sheets.DiscardScanDialog
import com.rafaelpaula.beamdocs.documents.ui.postscan.sheets.PostScanDetailsSheet
import com.rafaelpaula.beamdocs.documents.ui.postscan.content.PostScanReviewFormColumn
import com.rafaelpaula.beamdocs.documents.ui.postscan.sheets.PostScanFolderOverlays
import com.rafaelpaula.beamdocs.documents.ui.postscan.sheets.PostScanOverflowMenu
import com.rafaelpaula.beamdocs.documents.ui.postscan.sheets.PostScanSmartSuggestionSheet
import com.rafaelpaula.beamdocs.documents.ui.postscan.sheets.PostScanPreviewOverlays
import com.rafaelpaula.beamdocs.documents.ui.contract.rememberShareManager
import com.rafaelpaula.beamdocs.documents.ui.contract.folderSuggestionName
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import java.time.LocalDate
import java.time.format.DateTimeParseException

private const val VISIBLE_DUE_DATE_CONFIDENCE = 0.7f
private const val POST_SCAN_READY_FRAME_DELAY_COUNT = 3

private fun DocumentDetailUiState.timelineName(): String = when (this) {
    DocumentDetailUiState.Loading -> "Loading"
    is DocumentDetailUiState.Success -> "Success"
    is DocumentDetailUiState.Error -> "Error"
    is DocumentDetailUiState.FileNotFound -> "FileNotFound"
}

@Composable
fun PostScanReviewRoute(
    documentId: Long,
    onNavigateBack: () -> Unit,
    onNavigateToDocuments: () -> Unit,
    onNavigateToPaywall: (String) -> Unit,
    onNavigateToSignDocument: (Long) -> Unit,
    onContentReady: () -> Unit = {},
    onReady: () -> Unit = {},
    onReviewExitStarted: () -> Unit = {},
    onReviewExitCancelled: () -> Unit = {},
    onReviewFinished: (sourceType: String?) -> Unit = {},
    preSaveHeaderSeed: PreSaveHeaderRecognitionSeed? = null,
    controller: DocumentDetailController
) {
    val context = LocalContext.current
    val uiState by controller.uiState.collectAsStateWithLifecycle()
    val preSaveHeaderRecognition by controller.preSaveHeaderRecognition.collectAsStateWithLifecycle()
    val folders by controller.folders.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val shareManager = rememberShareManager(context)
    val reviewDocument = (uiState as? DocumentDetailUiState.Success)?.document
    val currentReviewDocument by rememberUpdatedState(reviewDocument)
    var showExitDiscardDialog by remember(reviewDocument?.id) { mutableStateOf(false) }
    var isSavingReview by remember(documentId) { mutableStateOf(false) }
    var isLeavingReview by remember(documentId) { mutableStateOf(false) }
    val finishReview: (String?) -> Unit = { sourceType ->
        isLeavingReview = true
        onReviewFinished(sourceType)
    }

    LaunchedEffect(reviewDocument?.id, reviewDocument?.isPending, preSaveHeaderSeed) {
        preSaveHeaderSeed?.let { seed ->
            controller.onAction(DocumentDetailAction.SeedPreSaveHeaderRecognition(seed))
        }
        if (reviewDocument?.isPending == true) {
            controller.onAction(DocumentDetailAction.StartPreSaveHeaderRecognition)
        }
    }

    DisposableEffect(documentId) {
        onDispose {
            controller.onAction(DocumentDetailAction.CancelPreSaveHeaderRecognition)
        }
    }
    val requestBack: () -> Unit = {
        if (reviewDocument?.isPending == true) {
            showExitDiscardDialog = true
        } else {
            controller.onAction(DocumentDetailAction.BackClick)
        }
    }

    BackHandler(enabled = reviewDocument?.isPending == true) {
        showExitDiscardDialog = true
    }

    LaunchedEffect(documentId) {
        DebugTimelineLogger.mark("postscan.enter")
        withFrameNanos { }
        DebugTimelineLogger.mark("postscan.first_frame")
    }

    LaunchedEffect(documentId) {
        DebugTimelineLogger.mark("postscan.load_document")
        controller.loadDocument(documentId)
    }

    LaunchedEffect(documentId, uiState, isSavingReview, isLeavingReview) {
        if (isSavingReview || isLeavingReview) return@LaunchedEffect
        DebugTimelineLogger.mark(
            "postscan.ui_state",
            "state" to uiState.timelineName()
        )
        val isTerminalError = when (uiState) {
            is DocumentDetailUiState.FileNotFound,
            is DocumentDetailUiState.Error -> true
            is DocumentDetailUiState.Loading,
            is DocumentDetailUiState.Success -> false
        }
        if (isTerminalError) {
            withFrameNanos { }
            onReady()
        }
        if (uiState is DocumentDetailUiState.Success) {
            withFrameNanos { }
            DebugTimelineLogger.mark("postscan.content_ready")
            onContentReady()
        }
    }

    var createdFolderId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(Unit) {
        controller.events.collect { event ->
            when (event) {
                is DocumentDetailEvent.NavigateBack -> {
                    DebugTimelineLogger.mark("postscan.event.navigate_back")
                    isSavingReview = false
                    isLeavingReview = false
                    onNavigateBack()
                }
                is DocumentDetailEvent.PostScanReviewSaved -> {
                    DebugTimelineLogger.mark("postscan.event.saved")
                    finishReview(currentReviewDocument?.sourceType)
                    onNavigateToDocuments()
                }
                is DocumentDetailEvent.PostScanReviewDiscarded -> {
                    DebugTimelineLogger.mark("postscan.event.discarded")
                    finishReview(null)
                    onNavigateToDocuments()
                }
                is DocumentDetailEvent.ShareDocument ->
                    handleShare(context, event.uiModel, controller, shareManager, awaitPrepared = false)
                is DocumentDetailEvent.OpenDocument -> handleOpen(context, event.uiModel, controller, shareManager)
                is DocumentDetailEvent.PrintDocument -> handlePrint(context, event.uiModel, controller, shareManager)
                is DocumentDetailEvent.NavigateToSignDocument -> {
                    DebugTimelineLogger.mark("postscan.event.navigate_sign")
                    isSavingReview = false
                    onNavigateToSignDocument(event.documentId)
                }
                is DocumentDetailEvent.NavigateToPaywall -> {
                    DebugTimelineLogger.mark("postscan.event.navigate_paywall")
                    isSavingReview = false
                    onNavigateToPaywall(event.source)
                }
                is DocumentDetailEvent.ShowError -> {
                    isSavingReview = false
                    isLeavingReview = false
                    onReviewExitCancelled()
                    val result = snackbarHostState.showSnackbar(context.getString(event.messageRes))
                    if (result == SnackbarResult.Dismissed) Unit
                }
                is DocumentDetailEvent.FolderCreated -> createdFolderId = event.folderId
                is DocumentDetailEvent.ReminderSaved -> {
                    val message = if (event.notificationsEnabled) {
                        context.getString(R.string.reminder_saved)
                    } else {
                        context.getString(R.string.reminder_saved_notifications_off)
                    }
                    snackbarHostState.showSnackbar(message)
                }
                else -> Unit
            }
        }
    }

    PostScanReviewScreen(
        uiState = uiState,
        isSaving = isSavingReview || isLeavingReview,
        folders = folders,
        preSaveHeaderRecognition = preSaveHeaderRecognition,
        snackbarHostState = snackbarHostState,
        onBack = requestBack,
        onRetryOcr = { controller.onAction(DocumentDetailAction.RetryOcr) },
        onShare = { controller.onAction(DocumentDetailAction.ShareClick) },
        onPrint = { controller.onAction(DocumentDetailAction.PrintClick) },
        onDiscard = {
            if (!isSavingReview && !isLeavingReview) {
                isLeavingReview = true
                onReviewExitStarted()
                controller.onAction(DocumentDetailAction.DiscardPostScanReview)
            }
        },
        onSave = {
                name,
                folderId,
                requiresSignature,
                signNow,
                visibleSuggestedName,
                proposedFolderName,
                folderSuggestionName,
                nameOutcome,
                folderOutcome ->
            if (!isSavingReview && !isLeavingReview) {
                isSavingReview = true
                if (!signNow) {
                    onReviewExitStarted()
                }
                controller.onAction(
                    // Slice 3 outcome-driven save: per-field outcomes drive the
                    // fingerprints and shadow events.
                    DocumentDetailAction.SavePostScanReview(
                        name = name,
                        folderId = folderId,
                        requiresSignature = requiresSignature,
                        signNow = signNow,
                        folderSuggestionName = folderSuggestionName,
                        proposedFolderName = proposedFolderName,
                        visibleSuggestedName = visibleSuggestedName,
                        nameOutcome = nameOutcome,
                        folderOutcome = folderOutcome
                    )
                )
            }
        },
        createdFolderId = createdFolderId,
        onFolderCreatedConsumed = { createdFolderId = null },
        onCreateFolder = { name -> controller.onAction(DocumentDetailAction.CreateFolder(name)) },
        onIgnoreSmartSuggestion = { proposedFolderName, suggestedName ->
            controller.onAction(
                DocumentDetailAction.IgnoreSmartSuggestion(
                    proposedFolderName = proposedFolderName,
                    suggestedName = suggestedName
                )
            )
        },
        onAddReminder = { title, dueDate, reminderOption, source ->
            controller.onAction(
                DocumentDetailAction.AddDocumentReminder(
                    title = title,
                    dueDate = dueDate,
                    reminderOption = reminderOption,
                    source = source,
                    notificationsEnabled = reminderOption == DocumentReminderOption.NONE ||
                        context.canPostNotifications()
                )
            )
        },
        showDiscardDialog = showExitDiscardDialog,
        onRequestDiscardConfirmation = { showExitDiscardDialog = true },
        onDismissDiscardConfirmation = { showExitDiscardDialog = false },
        onReady = onReady
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PostScanReviewScreen(
    uiState: DocumentDetailUiState,
    isSaving: Boolean,
    folders: List<FolderItem>,
    preSaveHeaderRecognition: PreSaveHeaderRecognitionUiState,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onRetryOcr: () -> Unit,
    onShare: () -> Unit,
    onPrint: () -> Unit,
    onDiscard: () -> Unit,
    onSave: (
        name: String,
        folderId: Long?,
        requiresSignature: Boolean,
        signNow: Boolean,
        visibleSuggestedName: String?,
        proposedFolderName: String?,
        folderSuggestionName: String?,
        nameOutcome: SmartOutcome,
        folderOutcome: SmartOutcome
    ) -> Unit,
    createdFolderId: Long?,
    onFolderCreatedConsumed: () -> Unit,
    onCreateFolder: (String) -> Unit,
    onIgnoreSmartSuggestion: (String?, String?) -> Unit,
    onAddReminder: (String, String, DocumentReminderOption, DocumentReminderSource) -> Unit,
    showDiscardDialog: Boolean,
    onRequestDiscardConfirmation: () -> Unit,
    onDismissDiscardConfirmation: () -> Unit,
    onReady: () -> Unit
) {
    val palette = postScanPalette()
    var showReminderSheet by remember { mutableStateOf(false) }
    var reminderPrefillDate by remember { mutableStateOf<String?>(null) }
    var reminderSource by remember { mutableStateOf(DocumentReminderSource.MANUAL) }
    val openReminderSheet: (String?, DocumentReminderSource) -> Unit = { dueDate, source ->
        reminderPrefillDate = dueDate
        reminderSource = source
        showReminderSheet = true
    }
    var showDetailsSheet by remember { mutableStateOf(false) }
    Scaffold(
        containerColor = palette.bg,
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(R.string.post_scan_review_short_title))
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = BeamIcons.Back,
                            contentDescription = stringResource(R.string.cd_back_button)
                        )
                    }
                },
                actions = {
                    if (uiState is DocumentDetailUiState.Success) {
                        PostScanOverflowMenu(
                            onAddReminder = { openReminderSheet(null, DocumentReminderSource.MANUAL) },
                            onPrint = onPrint,
                            onDocumentInfo = { showDetailsSheet = true },
                            onDiscard = onRequestDiscardConfirmation
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = palette.bg,
                    titleContentColor = palette.text,
                    navigationIconContentColor = palette.text
                )
            )
        },
        // The sticky Save bar is scaffold content, not `bottomBar`, so the Scaffold
        // cannot offset the snackbar for it. Reserve the bar's height here so a
        // message never covers Save / Discard or the trust line above them.
        snackbarHost = {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val policy = BeamUi.adaptivePolicyFor(
                    width = maxWidth,
                    fontScale = LocalDensity.current.fontScale
                )
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = if (uiState is DocumentDetailUiState.Success) {
                        Modifier.padding(bottom = postScanBottomBarHeight(policy))
                    } else {
                        Modifier
                    }
                )
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (val state = uiState) {
                is DocumentDetailUiState.Loading -> LoadingContent()
                is DocumentDetailUiState.FileNotFound -> {
                    if (isSaving) {
                        LoadingContent()
                    } else {
                        ErrorContent(stringResource(R.string.error_file_missing))
                    }
                }
                is DocumentDetailUiState.Error -> {
                    if (isSaving) {
                        LoadingContent()
                    } else {
                        ErrorContent(state.message)
                    }
                }
                is DocumentDetailUiState.Success -> PostScanReviewContent(
                    document = state.document,
                    isSaving = isSaving,
                    folders = folders,
                    preSaveHeaderRecognition = preSaveHeaderRecognition,
                    onRetryOcr = onRetryOcr,
                    onShare = onShare,
                    onPrint = onPrint,
                    onDiscard = onDiscard,
                    onSave = onSave,
                    createdFolderId = createdFolderId,
                    onFolderCreatedConsumed = onFolderCreatedConsumed,
                    onCreateFolder = onCreateFolder,
                    onIgnoreSmartSuggestion = onIgnoreSmartSuggestion,
                    showDetailsSheet = showDetailsSheet,
                    onOpenDetailsSheet = { showDetailsSheet = true },
                    onDismissDetailsSheet = { showDetailsSheet = false },
                    showReminderSheet = showReminderSheet,
                    reminderPrefillDate = reminderPrefillDate,
                    reminderSource = reminderSource,
                    onOpenReminderSheet = openReminderSheet,
                    onDismissReminderSheet = { showReminderSheet = false },
                    onAddReminder = onAddReminder,
                    showDiscardDialog = showDiscardDialog,
                    onRequestDiscardConfirmation = onRequestDiscardConfirmation,
                    onDismissDiscardConfirmation = onDismissDiscardConfirmation,
                    onReady = onReady
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PostScanReviewContent(
    document: DocumentDetailUiModel,
    isSaving: Boolean,
    folders: List<FolderItem>,
    preSaveHeaderRecognition: PreSaveHeaderRecognitionUiState,
    onRetryOcr: () -> Unit,
    onShare: () -> Unit,
    onPrint: () -> Unit,
    onDiscard: () -> Unit,
    onSave: (
        name: String,
        folderId: Long?,
        requiresSignature: Boolean,
        signNow: Boolean,
        visibleSuggestedName: String?,
        proposedFolderName: String?,
        folderSuggestionName: String?,
        nameOutcome: SmartOutcome,
        folderOutcome: SmartOutcome
    ) -> Unit,
    createdFolderId: Long?,
    onFolderCreatedConsumed: () -> Unit,
    onCreateFolder: (String) -> Unit,
    onIgnoreSmartSuggestion: (String?, String?) -> Unit,
    showDetailsSheet: Boolean,
    onOpenDetailsSheet: () -> Unit,
    onDismissDetailsSheet: () -> Unit,
    showReminderSheet: Boolean,
    reminderPrefillDate: String?,
    reminderSource: DocumentReminderSource,
    onOpenReminderSheet: (String?, DocumentReminderSource) -> Unit,
    onDismissReminderSheet: () -> Unit,
    onAddReminder: (String, String, DocumentReminderOption, DocumentReminderSource) -> Unit,
    showDiscardDialog: Boolean,
    onRequestDiscardConfirmation: () -> Unit,
    onDismissDiscardConfirmation: () -> Unit,
    onReady: () -> Unit
) {
    var name by remember(document.id, document.displayName) { mutableStateOf(document.displayName) }
    var selectedFolderId by remember(document.id, document.folderId) { mutableStateOf(document.folderId) }
    // Slice 5 §7: the whole review reduces to the draft (name/selectedFolderId)
    // plus these three. Any new flag must map to a row in postScanFieldOutcome
    // (Slice 3 §4) or be pure telemetry — otherwise the logic belongs in the pure
    // layer, not in Compose state.
    var smartNameAutoApplied by remember(document.id) { mutableStateOf(false) }
    var smartFolderAutoApplied by remember(document.id) { mutableStateOf(false) }
    var smartSheetDecision by remember(document.id) { mutableStateOf(PostScanSheetDecision.None) }
    // Session-only visibility state (dismiss within one review, explicit no-folder).
    // Kept for the folder picker and Slice 7's parity gate; never a persistence
    // signal (§10).
    var smartSuggestionState by remember(document.id) {
        mutableStateOf(PostScanSmartSuggestionState.None)
    }
    var showFolderPicker by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var showOcrRecovery by remember(document.id, document.ocrStatus) { mutableStateOf(true) }
    var selectedDueDateIso by remember(document.id) { mutableStateOf<String?>(null) }
    var showOcrTextViewer by remember(document.id) { mutableStateOf(false) }
    var showFullPreview by remember { mutableStateOf(false) }
    var showSmartSuggestionSheet by remember(document.id) { mutableStateOf(false) }
    // Focus returns here when the Smart sheet closes, so TalkBack lands back on the
    // strip it was opened from, not at the top of the screen (§9).
    val smartStripFocusRequester = remember(document.id) { FocusRequester() }
    // The preview opens the artifact path the data layer resolved, never the stored column
    // value (slice 4C-3). It keys every preview state as fileUri used to, so a document whose
    // file moves still restarts the preview, and `null` means there is nothing to open.
    val previewPdfPath = document.pdfPath
    var previewBitmap by remember(document.id, previewPdfPath) { mutableStateOf<Bitmap?>(null) }
    var isPreviewLoading by remember(document.id, previewPdfPath) { mutableStateOf(false) }
    var previewAttemptFinished by remember(document.id, previewPdfPath) { mutableStateOf(false) }
    // F11: retry counter (0-based) fed into the render effect's keys, so a failed
    // open/render (file still landing after import) is retried a few times with a
    // short backoff instead of leaving a placeholder for the whole session.
    var previewAttempt by remember(document.id, previewPdfPath) { mutableStateOf(0) }
    val context = LocalContext.current
    val applicationContext = context.applicationContext
    val pdfPageRepository = remember(applicationContext) {
        PdfPageRepositoryEntryPoints.from(applicationContext)
    }
    val coroutineScope = rememberCoroutineScope()

    val proposedFolderName = document.preferredFolderName
        ?: folderSuggestionName(
            FolderSuggestionPolicy.computeFolderSuggestion(
                categoryKey = document.category,
                confidence = FolderSuggestionConfidence.fromAnalysisConfidence(document.analysisConfidence)
            )
        )
    val preSaveHeaderResult = preSaveHeaderRecognition.result
        ?.takeIf { it.hasSuggestion }
    // Raw header name — the model compares to the stable baseline, never to the
    // live draft, so a `!= name` filter here would reintroduce F3.
    val preSaveHeaderName = preSaveHeaderResult?.safeSuggestedName
    val preSaveHeaderCanAutoFill = preSaveHeaderRecognition.isHighConfidence
    val preSaveHeaderRunning = preSaveHeaderRecognition.status ==
        com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionStatus.RUNNING
    val preSaveHeaderFolderName = folderSuggestionName(
        FolderSuggestionPolicy.computeFolderSuggestion(
            categoryKey = preSaveHeaderResult?.categoryKey,
            confidence = FolderSuggestionConfidence.fromHighConfidence(preSaveHeaderCanAutoFill)
        )
    )
    val learnedTitleProposalRaw = document.learnedTitleProposal
        ?.takeIf { it.isNotBlank() }

    val analysisSummary = AnalysisSummaryUi.rememberSummary(document)
    val suggestionGate = AnalysisSummaryUi.buildSuggestionGate(
        ocrStatus = document.ocrStatus,
        confidence = document.analysisConfidence,
        hasAnalysisSummary = analysisSummary != null,
        suggestedName = document.suggestedName,
        currentName = document.displayName,
        hasCategoryLabel = document.categoryLabel != null
    )
    val namePrivacyState = AnalysisSummaryUi.buildNamePrivacyState(
        document = document,
        suggestionGate = suggestionGate,
        learnedTitleProposal = learnedTitleProposalRaw
    )

    // Slice 4: the single, draft-independent view of what Smart suggests. Every
    // field compares to document.displayName, never to the live draft (F3 gone).
    val suggestion = postScanSmartSuggestion(
        baselineName = document.displayName,
        suggestedName = document.suggestedName,
        analysisConfidence = document.analysisConfidence,
        learnedTitleProposal = learnedTitleProposalRaw,
        canAutoPrefillLearnedTitle = document.canAutoPrefillLearnedTitle,
        preSaveHeaderName = preSaveHeaderName,
        preSaveHeaderIsHighConfidence = preSaveHeaderCanAutoFill,
        proposedFolderName = proposedFolderName ?: preSaveHeaderFolderName,
        maxFolderNameLength = MAX_FOLDER_NAME_LENGTH,
        ocrStatus = document.ocrStatus,
        preSaveHeaderRunning = preSaveHeaderRunning,
        namePrivacyState = namePrivacyState
    )

    LaunchedEffect(createdFolderId) {
        val folderId = createdFolderId ?: return@LaunchedEffect
        selectedFolderId = folderId
        showFolderPicker = false
        onFolderCreatedConsumed()
    }

    LaunchedEffect(document.id, previewPdfPath, isSaving, previewAttempt) {
        if (isSaving || previewBitmap != null) return@LaunchedEffect
        previewAttemptFinished = false
        isPreviewLoading = true
        val result = try {
            val openResult = previewPdfPath?.let { path ->
                pdfPageRepository.openDocument(
                    documentId = document.id,
                    pdfPath = path,
                    purpose = ReadablePdfPurpose.POST_SCAN_PREVIEW
                )
            }
            if (openResult !is PdfPageOpenResult.Success) {
                PostScanPreviewAttemptResult.OPEN_FAILED
            } else {
                when (
                    val renderResult = pdfPageRepository.renderPage(
                        documentId = document.id,
                        pageIndex = PostScanPreviewPageIndex,
                        targetWidthPx = POST_SCAN_PREVIEW_RENDER_WIDTH,
                        priority = PdfPageRenderPriority.VISIBLE
                    )
                ) {
                    is PdfPageResult.Ready -> {
                        previewBitmap = renderResult.bitmap
                        PostScanPreviewAttemptResult.SUCCESS
                    }
                    is PdfPageResult.Error,
                    is PdfPageResult.SessionError -> PostScanPreviewAttemptResult.RENDER_FAILED
                }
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

    DisposableEffect(document.id, previewPdfPath) {
        val closeDocumentId = document.id
        val closePdfPath = previewPdfPath
        onDispose {
            coroutineScope.launch {
                pdfPageRepository.closeDocument(closeDocumentId, closePdfPath)
            }
        }
    }

    val rawSuggestedFolderName = suggestion.folderName
    val hasVisibleSmartSuggestion = suggestion.hasAnything || suggestion.namePrivacyKeptPrivate

    LaunchedEffect(document.id, hasVisibleSmartSuggestion) {
        smartSuggestionState = postScanSmartStateForSuggestionAvailability(
            current = smartSuggestionState,
            hasVisibleSuggestion = hasVisibleSmartSuggestion
        )
    }

    val selectedFolder = folders.firstOrNull { it.id == selectedFolderId }
    val suggestedFolderName = suggestion.folderName
        ?.takeIf { postScanAllowsProposedFolder(smartSuggestionState) }
    val autoSelectableFolderId =
        PostScanAutoApplyPolicy.postScanAutoSelectableFolderId(suggestion, folders)
    // The learned title is the user's own prior decision (principle 5): highest
    // trust, and it bypasses both the auto-apply gate and the Slice 7 visibility
    // policy below.
    val nameIsLearnedTitle = suggestion.name != null &&
        suggestion.name == document.learnedTitleProposal?.trim() &&
        document.canAutoPrefillLearnedTitle

    // Slice 5 §1–3 (decision A). Auto-apply writes only what the policy allows:
    // the name when analysis carries a recognized type + issuer + date/number (or
    // a learned title, principle 5), and the folder only when it matches an
    // existing one (never creates). Everything is compared to the stable baseline,
    // so a late OCR completion still applies as long as the user hasn't touched
    // the field, and a user edit or a sheet decision freezes it.
    LaunchedEffect(suggestion, folders, smartSuggestionState) {
        if (smartSuggestionState == PostScanSmartSuggestionState.Dismissed) return@LaunchedEffect
        if (smartSheetDecision != PostScanSheetDecision.None) return@LaunchedEffect
        val suggestedName = suggestion.name
        if (!smartNameAutoApplied && suggestedName != null && name == document.displayName) {
            val applyName = PostScanAutoApplyPolicy.postScanShouldAutoApplyName(
                suggestion = suggestion,
                autoApplyEnabled = PostScanAutoApplyPolicy.AUTO_APPLY_ENABLED,
                nameIsLearnedTitle = nameIsLearnedTitle,
                isRecognizedType = document.analysisType != null,
                hasIssuer = document.analysisIssuer != null,
                hasDateOrNumber = document.analysisDate != null
            )
            if (applyName) {
                name = suggestedName
                smartNameAutoApplied = true
            }
        }
        if (
            !smartFolderAutoApplied &&
            selectedFolderId == document.folderId &&
            smartSuggestionState != PostScanSmartSuggestionState.ExplicitNoFolder
        ) {
            autoSelectableFolderId?.let {
                selectedFolderId = it
                smartFolderAutoApplied = true
            }
        }
    }

    val palette = postScanPalette()
    val dueDateSuggestion = document.dueDateCandidate
    val visibleDueDateSuggestion = dueDateSuggestion?.takeIf {
        it.confidence >= VISIBLE_DUE_DATE_CONFIDENCE
    }
    val dueDateValue = selectedDueDateIso
        ?.toDisplayDueDate()
        ?: visibleDueDateSuggestion?.dueDate?.toDisplayDueDate()
    val analysisSummaryText = analysisSummary?.parts?.joinToString(" - ")
    val privacyNote = when (namePrivacyState) {
        com.rafaelpaula.beamdocs.documents.ui.contract.SmartNamePrivacyUiState.KeptPrivate ->
            stringResource(R.string.smart_name_privacy_note)
        null -> null
    }
    // Slice 7: the same persisted-suggestion visibility gate as Detail, so a
    // suggestion the user already ignored/accepted (matching fingerprint) does not
    // reappear here. Fed the same fields as Detail's DetailSmartSuggestionRow.
    val smartUiDecision = SmartSuggestionUiPolicy.evaluate(
        SmartSuggestionUiInput(
            ocrDone = document.ocrStatus == OcrStatus.DONE,
            analysisConfidence = document.analysisConfidence,
            suggestedName = document.suggestedName,
            currentName = document.displayName,
            proposedFolderName = suggestion.folderName,
            currentFolderId = selectedFolderId,
            category = document.category,
            ignoredFingerprintKeys = document.ignoredSmartFingerprintKeys,
            acceptedFingerprintKeys = document.acceptedSmartFingerprintKeys
        )
    )
    val policyAllowsStrip = postScanPolicyAllowsStrip(
        policyShouldShow = smartUiDecision.shouldShow,
        ocrDone = document.ocrStatus == OcrStatus.DONE,
        isAnalyzing = suggestion.isAnalyzing,
        keptPrivate = suggestion.namePrivacyKeptPrivate,
        nameIsLearnedTitle = nameIsLearnedTitle
    )
    // One strip, two presentation states, one destination (the Smart sheet).
    val stripRole = postScanSmartStripRole(
        state = smartSuggestionState,
        sheetDecision = smartSheetDecision,
        policyAllowsStrip = policyAllowsStrip,
        hasSuggestionOrAnalyzing = suggestion.hasAnything ||
            suggestion.isAnalyzing ||
            suggestion.namePrivacyKeptPrivate
    )
    val saveReview: (Boolean, Boolean) -> Unit = { requiresSignature, signNow ->
        if (!isSaving) {
            // Lazy folder creation only; gated so reject / explicit-no-folder never
            // resurrect a folder.
            val effectiveProposed = postScanSaveProposedFolderName(
                state = smartSuggestionState,
                selectedFolderId = selectedFolderId,
                proposedFolderName = suggestion.folderName
            )
            val nameOutcome = postScanFieldOutcome(
                hadVisibleSuggestion = suggestion.name != null,
                autoApplied = smartNameAutoApplied,
                sheetDecision = smartSheetDecision,
                draftMatchesSuggestion = suggestion.name != null &&
                    name.trim() == suggestion.name.trim()
            )
            val folderOutcome = postScanFieldOutcome(
                hadVisibleSuggestion = suggestion.folderName != null,
                autoApplied = smartFolderAutoApplied,
                sheetDecision = smartSheetDecision,
                draftMatchesSuggestion = selectedFolderId != null &&
                    selectedFolderId == autoSelectableFolderId
            )
            // The suggested folder name is the fingerprint key for the folder
            // decision (accepted or ignored); kept separate from effectiveProposed,
            // which only drives lazy creation.
            val folderFingerprintName = suggestion.folderName
                ?.takeIf { folderOutcome != SmartOutcome.NONE }
            onSave(
                name.trim(),
                selectedFolderId,
                requiresSignature,
                signNow,
                suggestion.name,
                effectiveProposed,
                folderFingerprintName,
                nameOutcome,
                folderOutcome
            )
        }
    }

    PostScanReviewFormColumn(
        document = document,
        previewBitmap = previewBitmap,
        isSaving = isSaving,
        isNameValid = name.isNotBlank(),
        stripRole = stripRole,
        suggestion = suggestion,
        smartNameAutoApplied = smartNameAutoApplied,
        stripProposedFolderName = suggestedFolderName.takeIf { selectedFolder == null },
        smartStripFocusRequester = smartStripFocusRequester,
        showOcrRecovery = showOcrRecovery,
        dueDateValue = dueDateValue,
        dueDateIsSuggested = selectedDueDateIso == null && visibleDueDateSuggestion != null,
        onOpenFullPreview = { showFullPreview = true },
        onOpenOcrTextViewer = { showOcrTextViewer = true },
        onOpenSmartSheet = { showSmartSuggestionSheet = true },
        onRetryOcr = onRetryOcr,
        onContinueOcrManually = { showOcrRecovery = false },
        onShare = onShare,
        onAddReminder = { onOpenReminderSheet(null, DocumentReminderSource.MANUAL) },
        onSign = { saveReview(false, true) },
        onDueDateClick = {
            onOpenReminderSheet(
                visibleDueDateSuggestion?.dueDate,
                visibleDueDateSuggestion?.let {
                    DocumentReminderSource.OCR_SUGGESTED
                } ?: DocumentReminderSource.MANUAL
            )
        },
        onSave = { saveReview(false, false) },
        onDiscard = onRequestDiscardConfirmation
    )

    PostScanFolderOverlays(
        showFolderPicker = showFolderPicker,
        showCreateFolderDialog = showCreateFolderDialog,
        folders = folders,
        selectedFolderId = selectedFolderId,
        onPickFolder = { folderId ->
            // Manual folder choice ends the Smart folder flow for this review:
            // the session state (Dismissed / ExplicitNoFolder) blocks folder
            // auto-apply, and the save-time outcome reflects the user's pick.
            selectedFolderId = folderId
            smartFolderAutoApplied = false
            if (folderId == null) {
                smartSuggestionState = PostScanSmartSuggestionState.ExplicitNoFolder
            } else {
                smartSuggestionState = PostScanSmartSuggestionState.Dismissed
            }
            showFolderPicker = false
        },
        onCreateFolderClick = {
            showFolderPicker = false
            showCreateFolderDialog = true
        },
        onDismissFolderPicker = { showFolderPicker = false },
        onCreateFolder = onCreateFolder,
        onDismissCreateFolderDialog = { showCreateFolderDialog = false }
    )

    if (showReminderSheet) {
        AddReminderSheet(
            defaultTitle = name.ifBlank { document.displayName },
            initialDueDate = reminderPrefillDate,
            source = reminderSource,
            onDismiss = onDismissReminderSheet,
            onSave = { title, dueDate, offsetDays, source ->
                onAddReminder(title, dueDate, offsetDays, source)
                selectedDueDateIso = dueDate
                onDismissReminderSheet()
            }
        )
    }

    if (showDetailsSheet) {
        val folderPresentation = postScanDocumentInfoFolderPresentation(
            state = smartSuggestionState,
            selectedFolderName = selectedFolder?.name,
            proposedFolderName = suggestedFolderName
        )
        PostScanDetailsSheet(
            name = name,
            onNameChange = {
                // Editing outside the sheet is picked up at save time: a
                // corrected auto-applied name lands as CORRECTED, an untouched
                // proposal as IGNORED_IMPLICIT (postScanFieldOutcome), so no flag
                // is needed here. The baseline guard in the auto-apply effect
                // keeps Smart from overwriting the edit.
                name = it
            },
            selectedFolderName = folderPresentation.selectedFolderName,
            proposedFolderName = folderPresentation.proposedFolderName,
            dueDateValue = dueDateValue,
            dueDateIsSuggested = selectedDueDateIso == null && visibleDueDateSuggestion != null,
            onDismiss = onDismissDetailsSheet,
            onFolderClick = {
                onDismissDetailsSheet()
                showFolderPicker = true
            },
            onDueDateClick = {
                onDismissDetailsSheet()
                onOpenReminderSheet(
                    visibleDueDateSuggestion?.dueDate,
                    visibleDueDateSuggestion?.let {
                        DocumentReminderSource.OCR_SUGGESTED
                    } ?: DocumentReminderSource.MANUAL
                )
            }
        )
    }

    if (showSmartSuggestionSheet) {
        PostScanSmartSuggestionSheet(
            suggestedName = suggestion.name,
            proposedFolderName = suggestedFolderName.takeIf { selectedFolder == null },
            folders = folders,
            selectedFolderId = selectedFolderId,
            isAnalyzing = suggestion.isAnalyzing,
            currentName = name,
            // Übernehmen: keep or fix. Corrected when the user edited the name or
            // folder inside the sheet.
            onConfirm = { draftName, folderId, explicitNoFolder, corrected ->
                name = draftName
                selectedFolderId = folderId
                smartSheetDecision = if (corrected) {
                    PostScanSheetDecision.Corrected
                } else {
                    PostScanSheetDecision.Confirmed
                }
                smartSuggestionState = when {
                    explicitNoFolder -> PostScanSmartSuggestionState.ExplicitNoFolder
                    else -> smartSuggestionState
                }
                showSmartSuggestionSheet = false
                runCatching { smartStripFocusRequester.requestFocus() }
            },
            // Vorschlag ablehnen: revert the draft to baseline AND persist an
            // ignored fingerprint (both keys) so the suggestion does not return in
            // Detail. A permanent effect, distinct from Abbrechen (§1).
            onReject = {
                val patch = postScanRejectSuggestionPatch(
                    baselineName = document.displayName,
                    baselineFolderId = document.folderId
                )
                name = patch.name
                selectedFolderId = patch.folderId
                smartNameAutoApplied = false
                smartFolderAutoApplied = false
                smartSheetDecision = PostScanSheetDecision.Rejected
                smartSuggestionState = PostScanSmartSuggestionState.Dismissed
                onIgnoreSmartSuggestion(rawSuggestedFolderName, suggestion.name)
                showSmartSuggestionSheet = false
                runCatching { smartStripFocusRequester.requestFocus() }
            },
            // Abbrechen / drag-to-dismiss: no decision, no effect on the outcome.
            onDismiss = {
                showSmartSuggestionSheet = false
                runCatching { smartStripFocusRequester.requestFocus() }
            }
        )
    }

    if (showDiscardDialog) {
        DiscardScanDialog(
            sourceType = document.sourceType,
            onDismiss = onDismissDiscardConfirmation,
            onConfirm = {
                onDismissDiscardConfirmation()
                onDiscard()
            }
        )
    }

    PostScanPreviewOverlays(
        document = document,
        title = name.ifBlank { document.displayName },
        previewBitmap = previewBitmap,
        isPreviewLoading = isPreviewLoading,
        showFullPreview = showFullPreview,
        showOcrTextViewer = showOcrTextViewer,
        analysisSummaryText = analysisSummaryText,
        privacyNote = privacyNote,
        onDismissFullPreview = { showFullPreview = false },
        onDismissOcrTextViewer = { showOcrTextViewer = false },
        onShare = onShare,
        onPrint = onPrint,
        onRetryOcr = onRetryOcr
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddReminderSheet(
    defaultTitle: String,
    initialDueDate: String?,
    source: DocumentReminderSource,
    onDismiss: () -> Unit,
    onSave: (String, String, DocumentReminderOption, DocumentReminderSource) -> Unit
) {
    var title by remember(defaultTitle) { mutableStateOf(defaultTitle) }
    val today = remember { LocalDate.now() }
    var dueDate by remember(initialDueDate) {
        mutableStateOf(reminderInitialDueDate(initialDueDate, today))
    }
    var reminderOption by remember { mutableStateOf(DocumentReminderOption.ONE_DAY) }
    var showDatePicker by remember { mutableStateOf(false) }
    var hasTriedSave by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isTitleValid = title.isNotBlank()
    val formattedDueDate = remember(dueDate) { dueDate.formatLocalizedDate() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BeamBottomSheetDragHandle() },
        shape = RoundedCornerShape(topStart = BeamUi.sheetTopRadius, topEnd = BeamUi.sheetTopRadius),
        containerColor = BeamColors.current.surfaceHigh,
        contentColor = BeamColors.current.text
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.compactPadding, vertical = BeamUi.space8)
                .padding(bottom = BeamUi.bottomSheetBottomPadding),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            Text(
                text = stringResource(R.string.reminder_sheet_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(R.string.reminder_sheet_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.reminder_title_label)) },
                singleLine = false,
                maxLines = 2,
                isError = hasTriedSave && !isTitleValid
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(BeamRadius.md)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showDatePicker = true }
                        .padding(BeamUi.space12),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
                ) {
                    Icon(
                        imageVector = BeamIcons.Reminder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space4)) {
                        Text(
                            text = stringResource(R.string.reminder_due_date_label),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = formattedDueDate,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Icon(
                        imageVector = BeamIcons.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = stringResource(R.string.reminder_offset_title),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
            ) {
                DocumentReminderOption.entries.forEach { option ->
                    ReminderOptionRow(
                        option = option,
                        selected = reminderOption == option,
                        onClick = { reminderOption = option }
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.cancel))
                }
                Button(
                    onClick = {
                        hasTriedSave = true
                        if (isTitleValid) {
                            onSave(title.trim(), dueDate.toReminderIsoDate(), reminderOption, source)
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.reminder_save))
                }
            }
        }
    }

    if (showDatePicker) {
        ReminderDatePickerDialog(
            selectedDate = dueDate,
            minDate = today,
            onDismiss = { showDatePicker = false },
            onConfirm = { selectedDate ->
                dueDate = selectedDate
                showDatePicker = false
            }
        )
    }
}

private fun Context.canPostNotifications(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

internal fun reminderInitialDueDate(initialDueDate: String?, today: LocalDate = LocalDate.now()): LocalDate {
    val fallback = today.plusDays(1)
    val parsed = initialDueDate
        ?.takeIf { it.isNotBlank() }
        ?.let {
            try {
                LocalDate.parse(it)
            } catch (_: DateTimeParseException) {
                null
            }
        }
    return parsed
        ?.takeIf { !it.isBefore(today) }
        ?: fallback
}

private fun String.toDisplayDueDate(): String =
    try {
        LocalDate.parse(this).formatLocalizedDate()
    } catch (_: DateTimeParseException) {
        this
    }

