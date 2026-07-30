package com.rafaelpaula.beamdocs.documents.ui.postscan

import android.content.ActivityNotFoundException
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.print.PrintAttributes
import android.print.PrintManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.core.content.ContextCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.file.PdfPageOpenResult
import com.rafaelpaula.beamdocs.core.file.PdfPageRenderPriority
import com.rafaelpaula.beamdocs.core.file.PdfPageRepositoryEntryPoints
import com.rafaelpaula.beamdocs.core.file.PdfPageResult
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.ShareManager
import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomSheetDragHandle
import com.rafaelpaula.beamdocs.core.ui.components.BeamDropdownMenu
import com.rafaelpaula.beamdocs.core.ui.components.BeamQuickAction
import com.rafaelpaula.beamdocs.core.ui.components.BeamQuickActions
import com.rafaelpaula.beamdocs.core.ui.components.BeamMenuDivider
import com.rafaelpaula.beamdocs.core.ui.components.BeamMenuRow
import com.rafaelpaula.beamdocs.core.ui.debug.DebugTimelineLogger
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.model.MAX_FOLDER_NAME_LENGTH
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.toShareableDocument
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderSuggestionConfidence
import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderSuggestionPolicy
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailController
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailEvent
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.detail.PreSaveHeaderRecognitionSeed
import com.rafaelpaula.beamdocs.documents.ui.detail.PreSaveHeaderRecognitionUiState
import com.rafaelpaula.beamdocs.documents.ui.intelligence.AnalysisSummaryUi
import com.rafaelpaula.beamdocs.documents.ui.detail.components.OcrTextViewerSheetContent
import com.rafaelpaula.beamdocs.documents.ui.needsRecovery
import com.rafaelpaula.beamdocs.documents.ui.components.CreateFolderDialog
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.*
import com.rafaelpaula.beamdocs.documents.ui.rememberShareManager
import com.rafaelpaula.beamdocs.documents.ui.smart.folderSuggestionName
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateLayer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.FormatStyle

private const val VISIBLE_DUE_DATE_CONFIDENCE = 0.7f
private const val POST_SCAN_LOADING_SPINNER_DELAY_MILLIS = 350L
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
                is DocumentDetailEvent.ShareDocument -> handleShare(context, event.uiModel, controller, shareManager)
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
                recordTitleCorrection,
                smartNameApplied,
                acceptedSmartFolderName,
                proposedFolderName ->
            if (!isSavingReview && !isLeavingReview) {
                isSavingReview = true
                if (!signNow) {
                    onReviewExitStarted()
                }
                controller.onAction(
                    DocumentDetailAction.SavePostScanReview(
                        name = name,
                        folderId = folderId,
                        requiresSignature = requiresSignature,
                        signNow = signNow,
                        recordTitleCorrection = recordTitleCorrection,
                        smartNameApplied = smartNameApplied,
                        acceptedSmartFolderName = acceptedSmartFolderName,
                        proposedFolderName = proposedFolderName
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
        recordTitleCorrection: Boolean,
        smartNameApplied: Boolean,
        acceptedSmartFolderName: String?,
        proposedFolderName: String?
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
        snackbarHost = { SnackbarHost(snackbarHostState) }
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
        recordTitleCorrection: Boolean,
        smartNameApplied: Boolean,
        acceptedSmartFolderName: String?,
        proposedFolderName: String?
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
    var hasAutoPrefilledName by remember(document.id) { mutableStateOf(false) }
    var hasAutoPrefilledFolder by remember(document.id) { mutableStateOf(false) }
    var autoPrefilledNameValue by remember(document.id) { mutableStateOf<String?>(null) }
    var autoPrefilledFromPreSaveHeader by remember(document.id) { mutableStateOf(false) }
    var acceptedSmartFolderName by remember(document.id) { mutableStateOf<String?>(null) }
    var canUndoAutoPrefill by remember(document.id) { mutableStateOf(false) }
    var titleCorrectionIsExplicit by remember(document.id) { mutableStateOf(false) }
    var folderSelectionIsExplicit by remember(document.id) { mutableStateOf(false) }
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
    var previewBitmap by remember(document.id, document.fileUri) { mutableStateOf<Bitmap?>(null) }
    var isPreviewLoading by remember(document.id, document.fileUri) { mutableStateOf(false) }
    var previewAttemptFinished by remember(document.id, document.fileUri) { mutableStateOf(false) }
    val context = LocalContext.current
    val applicationContext = context.applicationContext
    val pdfPageRepository = remember(applicationContext) {
        PdfPageRepositoryEntryPoints.from(applicationContext)
    }
    val coroutineScope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current
    val textCopiedMessage = stringResource(R.string.ocr_text_copied)

    val proposedFolderName = document.preferredFolderName
        ?: folderSuggestionName(
            FolderSuggestionPolicy.computeFolderSuggestion(
                categoryKey = document.category,
                confidence = FolderSuggestionConfidence.fromAnalysisConfidence(document.analysisConfidence)
            )
        )
    val suggestedName = document.suggestedName
        ?.takeIf { it.isNotBlank() && it != document.displayName }
    val preSaveHeaderResult = preSaveHeaderRecognition.result
        ?.takeIf { it.hasSuggestion }
    val preSaveHeaderName = preSaveHeaderResult
        ?.safeSuggestedName
        ?.takeIf { it.isNotBlank() && it != document.displayName && it != name }
    val preSaveHeaderCanAutoFill = preSaveHeaderRecognition.isHighConfidence
    val preSaveHeaderFolderName = folderSuggestionName(
        FolderSuggestionPolicy.computeFolderSuggestion(
            categoryKey = preSaveHeaderResult?.categoryKey,
            confidence = FolderSuggestionConfidence.fromHighConfidence(preSaveHeaderCanAutoFill)
        )
    )
    val learnedTitleProposal = document.learnedTitleProposal
        ?.takeIf { it.isNotBlank() && it != name }

    val analysisSummary = AnalysisSummaryUi.rememberSummary(document)
    val suggestionGate = AnalysisSummaryUi.buildSuggestionGate(
        ocrStatus = document.ocrStatus,
        confidence = document.analysisConfidence,
        hasAnalysisSummary = analysisSummary != null,
        suggestedName = suggestedName,
        currentName = document.displayName,
        hasCategoryLabel = document.categoryLabel != null
    )

    LaunchedEffect(createdFolderId) {
        val folderId = createdFolderId ?: return@LaunchedEffect
        selectedFolderId = folderId
        showFolderPicker = false
        onFolderCreatedConsumed()
    }

    LaunchedEffect(document.id, document.fileUri, isSaving) {
        if (isSaving || previewBitmap != null || isPreviewLoading) return@LaunchedEffect
        previewAttemptFinished = false
        isPreviewLoading = true
        try {
            val openResult = pdfPageRepository.openDocument(
                documentId = document.id,
                pdfPath = document.fileUri,
                purpose = ReadablePdfPurpose.POST_SCAN_PREVIEW
            )
            if (openResult is PdfPageOpenResult.Success) {
                previewBitmap = when (
                    val renderResult = pdfPageRepository.renderPage(
                        documentId = document.id,
                        pageIndex = 0,
                        targetWidthPx = POST_SCAN_PREVIEW_RENDER_WIDTH,
                        priority = PdfPageRenderPriority.VISIBLE
                    )
                ) {
                    is PdfPageResult.Ready -> renderResult.bitmap
                    is PdfPageResult.Error,
                    is PdfPageResult.SessionError -> null
                }
            }
        } finally {
            isPreviewLoading = false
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

    DisposableEffect(document.id, document.fileUri) {
        val closeDocumentId = document.id
        val closePdfPath = document.fileUri
        onDispose {
            coroutineScope.launch {
                pdfPageRepository.closeDocument(closeDocumentId, closePdfPath)
            }
        }
    }

    val rawSuggestedFolderName = (proposedFolderName ?: preSaveHeaderFolderName)
        ?.takeIf { it.isNotBlank() && it.length <= MAX_FOLDER_NAME_LENGTH }
    val hasVisibleSmartSuggestion =
        suggestedName != null ||
            preSaveHeaderName != null ||
            learnedTitleProposal != null ||
            rawSuggestedFolderName != null

    LaunchedEffect(document.id, hasVisibleSmartSuggestion) {
        smartSuggestionState = postScanSmartStateForSuggestionAvailability(
            current = smartSuggestionState,
            hasVisibleSuggestion = hasVisibleSmartSuggestion
        )
    }

    val selectedFolder = folders.firstOrNull { it.id == selectedFolderId }
    val canCreateFolder = true
    val suggestedFolderName = rawSuggestedFolderName
        ?.takeIf { postScanAllowsProposedFolder(smartSuggestionState) }
    LaunchedEffect(
        document.id,
        document.ocrStatus,
        suggestedName,
        preSaveHeaderName,
        preSaveHeaderFolderName,
        preSaveHeaderCanAutoFill,
        suggestedFolderName,
        learnedTitleProposal,
        folders,
        smartSuggestionState
    ) {
        if (
            smartSuggestionState == PostScanSmartSuggestionState.Dismissed ||
            smartSuggestionState == PostScanSmartSuggestionState.ExplicitNoFolder
        ) {
            return@LaunchedEffect
        }
        var applied = false
        val fullOcrName = learnedTitleProposal
            ?.takeIf { document.canAutoPrefillLearnedTitle }
            ?: suggestedName
        val headerName = preSaveHeaderName?.takeIf { preSaveHeaderCanAutoFill }
        val autoName = fullOcrName ?: headerName
        val canReplacePreSaveHeaderName = hasAutoPrefilledName &&
            autoPrefilledFromPreSaveHeader &&
            !fullOcrName.isNullOrBlank() &&
            name == autoPrefilledNameValue
        if (
            !titleCorrectionIsExplicit &&
            !autoName.isNullOrBlank() &&
            autoName != name &&
            (!hasAutoPrefilledName || canReplacePreSaveHeaderName)
        ) {
            name = autoName
            hasAutoPrefilledName = true
            autoPrefilledNameValue = autoName
            autoPrefilledFromPreSaveHeader = fullOcrName == null && headerName != null
            titleCorrectionIsExplicit = false
            applied = true
        }
        if (
            postScanShouldAutoApplyFolder(
                hasAutoPrefilledFolder = hasAutoPrefilledFolder,
                folderSelectionIsExplicit = folderSelectionIsExplicit,
                suggestedFolderName = suggestedFolderName
            )
        ) {
            val matchedFolder = folders.firstOrNull {
                it.name.equals(suggestedFolderName, ignoreCase = true)
            }
            selectedFolderId = matchedFolder?.id
            hasAutoPrefilledFolder = true
            applied = true
        }
        if (applied) {
            canUndoAutoPrefill = true
            smartSuggestionState = PostScanSmartSuggestionState.AutoApplied
        }
    }

    val palette = postScanPalette()
    val namePrivacyState = AnalysisSummaryUi.buildNamePrivacyState(
        document = document,
        suggestionGate = suggestionGate,
        learnedTitleProposal = learnedTitleProposal
    )
    val dueDateSuggestion = document.dueDateCandidate
    val visibleDueDateSuggestion = dueDateSuggestion?.takeIf {
        it.confidence >= VISIBLE_DUE_DATE_CONFIDENCE
    }
    val dueDateValue = selectedDueDateIso
        ?.toDisplayDueDate()
        ?: visibleDueDateSuggestion?.dueDate?.toDisplayDueDate()
    val analysisSummaryText = analysisSummary?.parts?.joinToString(" - ")
    val privacyNote = when (namePrivacyState) {
        com.rafaelpaula.beamdocs.documents.ui.intelligence.SmartNamePrivacyUiState.KeptPrivate ->
            stringResource(R.string.smart_name_privacy_note)
        null -> null
    }
    val effectiveFolderLabel = selectedFolder?.name ?: suggestedFolderName
    val autoPrefillSummary = listOfNotNull(
        effectiveFolderLabel,
        name.takeIf { it.isNotBlank() && it != document.displayName }
    ).joinToString(" - ")
    val showAutoPrefillStrip = canUndoAutoPrefill && autoPrefillSummary.isNotBlank()
    val smartCardSuggestedName = suggestedName ?: preSaveHeaderName
    val smartCardStatus = when {
        preSaveHeaderRecognition.status == com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionStatus.RUNNING ->
            OcrStatus.PENDING
        preSaveHeaderResult != null -> OcrStatus.DONE
        else -> document.ocrStatus
    }
    val hasSmartReviewSuggestion = smartCardStatus == OcrStatus.PENDING ||
        smartCardSuggestedName != null ||
        suggestedFolderName != null
    val smartStripRole = postScanSmartStripRole(
        state = smartSuggestionState,
        hasAutoPrefillUndo = showAutoPrefillStrip,
        hasReviewSuggestion = hasSmartReviewSuggestion
    )
    val saveReview: (Boolean, Boolean) -> Unit = { requiresSignature, signNow ->
        if (!isSaving) {
            val effectiveProposed = postScanSaveProposedFolderName(
                state = smartSuggestionState,
                selectedFolderId = selectedFolderId,
                proposedFolderName = suggestedFolderName
            )
            val smartFolderNameToPersist = postScanSmartFolderNameToPersist(
                acceptedSmartFolderName = acceptedSmartFolderName,
                rawSuggestedFolderName = rawSuggestedFolderName,
                hasAutoPrefilledFolder = hasAutoPrefilledFolder,
                folderSelectionIsExplicit = folderSelectionIsExplicit,
                state = smartSuggestionState
            )
            val smartNameApplied = postScanSmartNameApplied(
                hasAutoPrefilledName = hasAutoPrefilledName,
                titleCorrectionIsExplicit = titleCorrectionIsExplicit
            )
            onSave(
                name.trim(),
                selectedFolderId,
                requiresSignature,
                signNow,
                titleCorrectionIsExplicit,
                smartNameApplied,
                smartFolderNameToPersist,
                effectiveProposed
            )
        }
    }

    BeamAdaptiveContent { metrics ->
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            // Compute the preview from the height left for scrolling content once
            // the sticky Save bar has taken its share, so a large font scale makes
            // content scroll instead of the preview crowding out Save.
            val availableContentHeight =
                (maxHeight - postScanBottomBarHeight(metrics.adaptivePolicy))
                    .coerceAtLeast(0.dp)
            val previewHeight = postScanPreviewHeight(
                availableContentHeight = availableContentHeight,
                preferredPreviewHeight = BeamUi.Preview.documentDetailHeight,
                minimumPreviewHeight = BeamUi.Preview.postScanHeight
            )

        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .background(palette.bg)
                    .padding(
                        horizontal = metrics.screenPaddingHorizontal,
                        vertical = BeamUi.space8
                    ),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
            ) {
            PreviewBox(
                document = document,
                height = previewHeight,
                pageBitmap = previewBitmap,
                onClick = { showFullPreview = true },
                showTextChip = !document.extractedText.isNullOrBlank(),
                onTextClick = { showOcrTextViewer = true }
            )

        if (smartStripRole == PostScanSmartStripRole.AutoPrefillUndo) {
            SmartAutoPrefillStrip(
                summary = autoPrefillSummary,
                onClick = onOpenDetailsSheet,
                onUndo = {
                    // Undo is a form patch: revert only the fields Smart auto-set,
                    // leaving any manually chosen name/folder untouched.
                    val patch = postScanUndoPatch(
                        nameAutoFilled = hasAutoPrefilledName,
                        folderAutoFilled = hasAutoPrefilledFolder,
                        currentName = name,
                        currentFolderId = selectedFolderId,
                        baselineName = document.displayName,
                        baselineFolderId = document.folderId
                    )
                    name = patch.name
                    selectedFolderId = patch.folderId
                    hasAutoPrefilledName = false
                    hasAutoPrefilledFolder = false
                    autoPrefilledNameValue = null
                    autoPrefilledFromPreSaveHeader = false
                    acceptedSmartFolderName = null
                    canUndoAutoPrefill = false
                    titleCorrectionIsExplicit = false
                    folderSelectionIsExplicit = false
                    if (patch.clearProposedFolder) {
                        smartSuggestionState = PostScanSmartSuggestionState.Dismissed
                    }
                }
            )
        }

        if (smartStripRole == PostScanSmartStripRole.ReviewSuggestion) {
            SmartReviewStrip(
                ocrStatus = smartCardStatus,
                suggestedName = smartCardSuggestedName,
                learnedTitleProposal = learnedTitleProposal,
                proposedFolderName = suggestedFolderName.takeIf { selectedFolder == null },
                namePrivacyState = namePrivacyState,
                canCreateSuggestedFolder = selectedFolder == null &&
                    !suggestedFolderName.isNullOrBlank() &&
                    folders.none { it.name.equals(suggestedFolderName, ignoreCase = true) } &&
                    canCreateFolder,
                onReview = { showSmartSuggestionSheet = true },
                onCreateSuggestedFolder = {
                    suggestedFolderName?.let(onCreateFolder)
                }
            )
        }

        if (document.ocrStatus.needsRecovery && showOcrRecovery) {
            InlineOcrRecovery(
                status = document.ocrStatus,
                hasReadableText = !document.extractedText.isNullOrBlank(),
                onRetry = onRetryOcr,
                onContinueManually = { showOcrRecovery = false }
            )
        }

        PostScanToolRail(
            onShare = onShare,
            // F6: the bell-icon "Remind" action must open the reminder sheet,
            // not Dokumentinfo.
            onAdd = { onOpenReminderSheet(null, DocumentReminderSource.MANUAL) },
            onSign = { saveReview(true, true) },
            canSign = name.isNotBlank()
        )

        if (dueDateValue != null) {
            PostScanDueDateRow(
                dueDateValue = dueDateValue,
                dueDateIsSuggested = selectedDueDateIso == null && visibleDueDateSuggestion != null,
                onClick = {
                    onOpenReminderSheet(
                        visibleDueDateSuggestion?.dueDate,
                        visibleDueDateSuggestion?.let {
                            DocumentReminderSource.OCR_SUGGESTED
                        } ?: DocumentReminderSource.MANUAL
                    )
                }
            )
        }

        if (document.sourceType == SOURCE_TYPE_IMPORT) {
            Text(
                text = stringResource(R.string.import_original_unchanged),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        }

            Surface(
                shadowElevation = BeamUi.stickyBottomElevation,
                color = palette.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = metrics.screenPaddingHorizontal, vertical = BeamUi.space8)
                        .padding(bottom = metrics.adaptivePolicy.bottomBarContentPadding),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    SaveActions(
                        isNameValid = name.isNotBlank(),
                        isSaving = isSaving,
                        onSave = { saveReview(false, false) },
                        onDiscard = onRequestDiscardConfirmation
                    )
                }
            }
        }
    }
    }

    if (showFolderPicker) {
        FolderPickerSheet(
            folders = folders,
            selectedFolderId = selectedFolderId,
            canCreateFolder = canCreateFolder,
            onPick = { folderId ->
                selectedFolderId = folderId
                folderSelectionIsExplicit = true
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
            onDismiss = { showFolderPicker = false }
        )
    }

    if (showCreateFolderDialog) {
        CreateFolderDialog(
            onDismiss = { showCreateFolderDialog = false },
            onConfirm = { folderName ->
                onCreateFolder(folderName)
                showCreateFolderDialog = false
            }
        )
    }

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
                name = it
                titleCorrectionIsExplicit = true
                canUndoAutoPrefill = false
                smartSuggestionState = PostScanSmartSuggestionState.Dismissed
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
            suggestedName = learnedTitleProposal ?: smartCardSuggestedName,
            proposedFolderName = suggestedFolderName.takeIf { selectedFolder == null },
            folders = folders,
            selectedFolderId = selectedFolderId,
            isAnalyzing = smartCardStatus == OcrStatus.PENDING,
            currentName = name,
            onApply = { patch ->
                name = patch.name
                selectedFolderId = patch.folderId
                titleCorrectionIsExplicit = patch.nameApplied && !patch.nameAccepted
                folderSelectionIsExplicit =
                    patch.folderId != null ||
                        patch.smartState == PostScanSmartSuggestionState.ExplicitNoFolder
                hasAutoPrefilledName = patch.nameAccepted
                hasAutoPrefilledFolder = patch.folderApplied
                autoPrefilledNameValue = patch.name.takeIf { patch.nameAccepted }
                autoPrefilledFromPreSaveHeader = false
                acceptedSmartFolderName = patch.handledProposedFolderName
                canUndoAutoPrefill = patch.nameAccepted || patch.folderApplied
                smartSuggestionState = patch.smartState
                showSmartSuggestionSheet = false
            },
            onIgnore = {
                onIgnoreSmartSuggestion(rawSuggestedFolderName, learnedTitleProposal ?: smartCardSuggestedName)
                smartSuggestionState = PostScanSmartSuggestionState.Dismissed
                hasAutoPrefilledName = false
                hasAutoPrefilledFolder = false
                autoPrefilledNameValue = null
                autoPrefilledFromPreSaveHeader = false
                acceptedSmartFolderName = null
                canUndoAutoPrefill = false
                showSmartSuggestionSheet = false
            },
            onDismiss = { showSmartSuggestionSheet = false }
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

    if (showFullPreview) {
        FullDocumentPreviewDialog(
            title = name.ifBlank { document.displayName },
            pageCount = document.pageCount,
            pageBitmap = previewBitmap,
            thumbnailUri = document.thumbnailUri,
            isLoading = isPreviewLoading,
            onDismiss = { showFullPreview = false },
            onShare = onShare,
            onPrint = onPrint
        )
    }

    if (showOcrTextViewer) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showOcrTextViewer = false },
            sheetState = sheetState,
            modifier = Modifier.fillMaxHeight(0.92f),
            dragHandle = { BeamBottomSheetDragHandle() },
            shape = RoundedCornerShape(topStart = BeamUi.sheetTopRadius, topEnd = BeamUi.sheetTopRadius),
            containerColor = BeamColors.current.surfaceHigh,
            contentColor = BeamColors.current.text
        ) {
            OcrTextViewerSheetContent(
                modifier = Modifier.fillMaxHeight(),
                title = stringResource(R.string.ocr_text_title),
                text = document.extractedText,
                ocrStatus = document.ocrStatus,
                layoutJson = document.ocrLayoutJson,
                smartSummary = analysisSummaryText,
                suggestedName = document.suggestedName,
                folderName = document.preferredFolderName ?: document.folderName,
                privacyNote = privacyNote,
                canRetryOcr = document.ocrStatus.needsRecovery,
                onCopyAll = { text ->
                    clipboardManager.setText(AnnotatedString(text))
                    Toast.makeText(context, textCopiedMessage, Toast.LENGTH_SHORT).show()
                },
                onShareText = { text -> sharePlainText(context, text) },
                onRetryOcr = {
                    showOcrTextViewer = false
                    onRetryOcr()
                }
            )
        }
    }
}

@Composable
internal fun PostScanToolRail(
    onShare: () -> Unit,
    onAdd: () -> Unit,
    onSign: () -> Unit,
    canSign: Boolean
) {
    val palette = postScanPalette()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = palette.surface,
        shape = RoundedCornerShape(BeamRadius.lg),
        border = BorderStroke(BeamUi.borderThin, palette.borderSoft)
    ) {
        BeamQuickActions(
            modifier = Modifier
                .fillMaxWidth()
                .padding(BeamUi.space8),
            preferredColumns = 3,
            actions = listOf(
                BeamQuickAction(
                    label = stringResource(R.string.post_scan_action_share),
                    icon = BeamIcons.Share,
                    onClick = onShare
                ),
                BeamQuickAction(
                    label = stringResource(R.string.post_scan_action_add_reminder),
                    icon = BeamIcons.Reminder,
                    onClick = onAdd
                ),
                BeamQuickAction(
                    label = stringResource(R.string.sign_document_action_short),
                    icon = BeamIcons.Signature,
                    onClick = onSign,
                    enabled = canSign
                )
            )
        )
    }
}

@Composable
private fun PostScanDueDateRow(
    dueDateValue: String?,
    dueDateIsSuggested: Boolean,
    onClick: () -> Unit
) {
    val palette = postScanPalette()
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        color = palette.surface,
        shape = RoundedCornerShape(BeamRadius.lg),
        border = BorderStroke(BeamUi.borderThin, palette.borderSoft)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = BeamUi.minTouchTarget)
                .padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            Icon(
                imageVector = BeamIcons.Reminder,
                contentDescription = null,
                tint = palette.primary,
                modifier = Modifier.size(BeamUi.iconMd)
            )
            Text(
                text = stringResource(R.string.reminder_due_date_label),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = dueDateValue ?: stringResource(R.string.post_scan_due_date_add),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                color = if (dueDateValue == null) palette.textMuted else palette.text,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (dueDateIsSuggested) {
                Text(
                    text = stringResource(R.string.reminder_ocr_suggestion_title),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = stringResource(R.string.change_signature_photo),
                style = MaterialTheme.typography.labelMedium,
                color = palette.primary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PostScanDetailsSheet(
    name: String,
    onNameChange: (String) -> Unit,
    selectedFolderName: String?,
    proposedFolderName: String?,
    dueDateValue: String?,
    dueDateIsSuggested: Boolean,
    onDismiss: () -> Unit,
    onFolderClick: () -> Unit,
    onDueDateClick: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
                .padding(horizontal = BeamUi.space20)
                .padding(bottom = BeamUi.space24),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            Text(
                text = stringResource(R.string.post_scan_action_document_info),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            PostScanDetailsCard(
                name = name,
                onNameChange = onNameChange,
                selectedFolderName = selectedFolderName,
                proposedFolderName = proposedFolderName,
                dueDateValue = dueDateValue,
                dueDateIsSuggested = dueDateIsSuggested,
                onFolderClick = onFolderClick,
                onDueDateClick = onDueDateClick
            )
        }
    }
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

@Composable
private fun ReminderOptionRow(
    option: DocumentReminderOption,
    selected: Boolean,
    onClick: () -> Unit
) {
    val stateLayer = BeamStateLayer.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        color = if (selected) {
            stateLayer.selectedContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        shape = RoundedCornerShape(BeamRadius.md)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = BeamUi.minTouchTarget)
                .padding(horizontal = BeamUi.space8, vertical = BeamUi.space4),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            RadioButton(
                selected = selected,
                onClick = onClick
            )
            Text(
                text = stringResource(option.labelRes()),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderDatePickerDialog(
    selectedDate: LocalDate,
    minDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit
) {
    val minDateMillis = remember(minDate) { minDate.toUtcDatePickerMillis() }
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = selectedDate.coerceAtLeast(minDate).toUtcDatePickerMillis(),
        selectableDates = remember(minDateMillis) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    utcTimeMillis >= minDateMillis
            }
        }
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val picked = datePickerState.selectedDateMillis
                        ?.toLocalDateFromUtcDatePickerMillis()
                        ?: selectedDate
                    onConfirm(picked)
                }
            ) {
                Text(stringResource(R.string.confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    ) {
        DatePicker(state = datePickerState)
    }
}

@Composable
private fun PostScanOverflowMenu(
    onAddReminder: () -> Unit,
    onPrint: () -> Unit,
    onDocumentInfo: () -> Unit,
    onDiscard: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    IconButton(onClick = { expanded = true }) {
        Icon(
            imageVector = BeamIcons.MoreVertical,
            contentDescription = stringResource(R.string.post_scan_more_actions)
        )
    }
    BeamDropdownMenu(
        expanded = expanded,
        onDismissRequest = { expanded = false }
    ) {
        PostScanActionsMenuItems(
            onAddReminder = {
                expanded = false
                onAddReminder()
            },
            onPrint = {
                expanded = false
                onPrint()
            },
            onDocumentInfo = {
                expanded = false
                onDocumentInfo()
            },
            onDiscard = {
                expanded = false
                onDiscard()
            }
        )
    }
}

@Composable
private fun PostScanActionsMenuItems(
    onAddReminder: () -> Unit,
    onPrint: () -> Unit,
    onDocumentInfo: () -> Unit,
    onDiscard: () -> Unit
) {
    BeamMenuRow(
        icon = BeamIcons.Reminder,
        label = stringResource(R.string.post_scan_action_add_reminder),
        onClick = onAddReminder
    )
    BeamMenuRow(
        icon = BeamIcons.Print,
        label = stringResource(R.string.post_scan_action_print),
        onClick = onPrint
    )
    BeamMenuDivider()
    BeamMenuRow(
        icon = BeamIcons.Delete,
        label = stringResource(R.string.post_scan_action_discard),
        onClick = onDiscard,
        isDestructive = true
    )
    BeamMenuDivider()
    BeamMenuRow(
        icon = BeamIcons.Info,
        label = stringResource(R.string.post_scan_action_document_info),
        onClick = onDocumentInfo
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PostScanSmartSuggestionSheet(
    suggestedName: String?,
    proposedFolderName: String?,
    folders: List<FolderItem>,
    selectedFolderId: Long?,
    isAnalyzing: Boolean,
    currentName: String,
    onApply: (PostScanSmartSuggestionApplyPatch) -> Unit,
    onIgnore: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val palette = BeamColors.current
    val initialFolderOption = remember(proposedFolderName, selectedFolderId) {
        when {
            !proposedFolderName.isNullOrBlank() -> PostScanSmartFolderOption.Proposed
            selectedFolderId != null -> PostScanSmartFolderOption.Existing(selectedFolderId)
            else -> PostScanSmartFolderOption.NoFolder
        }
    }
    var draftName by remember(suggestedName) { mutableStateOf(suggestedName.orEmpty()) }
    var selectedFolderOption by remember(initialFolderOption) { mutableStateOf(initialFolderOption) }
    val canApply = !isAnalyzing && (
        draftName.isNotBlank() ||
            proposedFolderName?.isNotBlank() == true ||
            selectedFolderOption is PostScanSmartFolderOption.Existing ||
            selectedFolderOption == PostScanSmartFolderOption.NoFolder
        )
    val listItemColors = ListItemDefaults.colors(
        containerColor = Color.Transparent,
        headlineColor = palette.text,
        supportingColor = palette.textSub,
        leadingIconColor = palette.textSub,
        trailingIconColor = palette.secondary
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BeamBottomSheetDragHandle() },
        shape = RoundedCornerShape(topStart = BeamUi.sheetTopRadius, topEnd = BeamUi.sheetTopRadius),
        containerColor = palette.surfaceHigh,
        contentColor = palette.text
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.sheetHorizontalPadding)
                .padding(bottom = BeamUi.space24),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
            ) {
                Icon(
                    imageVector = BeamIcons.Sparkle,
                    contentDescription = null,
                    tint = palette.secondary,
                    modifier = Modifier.size(BeamUi.iconMd)
                )
                Text(
                    text = stringResource(R.string.smart_edit_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.text,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = if (isAnalyzing) {
                    stringResource(R.string.smart_analyzing_body)
                } else {
                    stringResource(R.string.smart_postscan_sheet_body)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSub
            )

            OutlinedTextField(
                value = draftName,
                onValueChange = { draftName = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.review_document_name_label)) },
                singleLine = false,
                maxLines = 2,
                enabled = !isAnalyzing,
                supportingText = if (!isAnalyzing && suggestedName.isNullOrBlank()) {
                    {
                        Text(
                            text = stringResource(R.string.smart_no_strong_suggestion),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    null
                }
            )

            Text(
                text = stringResource(R.string.review_folder_label),
                style = MaterialTheme.typography.labelLarge,
                color = palette.text,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = BeamUi.space4)
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = palette.surface,
                shape = RoundedCornerShape(BeamRadius.lg),
                border = BorderStroke(BeamUi.borderThin, palette.borderSoft)
            ) {
                LazyColumn(
                    modifier = Modifier.heightIn(max = BeamUi.folderSheetListMaxHeight)
                ) {
                    if (!proposedFolderName.isNullOrBlank()) {
                        item {
                            PostScanSmartFolderOptionRow(
                                label = proposedFolderName,
                                supportingText = stringResource(R.string.smart_proposed_folder),
                                icon = BeamIcons.Sparkle,
                                selected = selectedFolderOption == PostScanSmartFolderOption.Proposed,
                                colors = listItemColors,
                                enabled = !isAnalyzing,
                                onClick = { selectedFolderOption = PostScanSmartFolderOption.Proposed }
                            )
                        }
                    }
                    item {
                        PostScanSmartFolderOptionRow(
                            label = stringResource(R.string.no_folder),
                            supportingText = stringResource(R.string.smart_no_folder_option_body),
                            icon = BeamIcons.FolderSelected,
                            selected = selectedFolderOption == PostScanSmartFolderOption.NoFolder,
                            colors = listItemColors,
                            enabled = !isAnalyzing,
                            onClick = { selectedFolderOption = PostScanSmartFolderOption.NoFolder }
                        )
                    }
                    items(folders, key = { it.id }) { folder ->
                        PostScanSmartFolderOptionRow(
                            label = folder.name,
                            supportingText = null,
                            icon = BeamIcons.Folder,
                            selected = selectedFolderOption == PostScanSmartFolderOption.Existing(folder.id),
                            colors = listItemColors,
                            enabled = !isAnalyzing,
                            onClick = { selectedFolderOption = PostScanSmartFolderOption.Existing(folder.id) }
                        )
                    }
                }
            }

            if (!isAnalyzing && suggestedName.isNullOrBlank() && proposedFolderName.isNullOrBlank()) {
                Text(
                    text = stringResource(R.string.smart_no_strong_suggestion),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSub
                )
            }

            Button(
                onClick = {
                    onApply(
                        postScanApplySmartSuggestionPatch(
                            currentName = currentName,
                            draftName = draftName,
                            suggestedName = suggestedName,
                            selectedFolderOption = selectedFolderOption,
                            proposedFolderName = proposedFolderName
                        )
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = BeamUi.buttonHeight),
                enabled = canApply,
                shape = RoundedCornerShape(BeamUi.dialogButtonRadius)
            ) {
                Text(stringResource(R.string.smart_apply))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space8, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onIgnore,
                    modifier = Modifier.heightIn(min = BeamUi.minTouchTarget)
                ) {
                    Text(stringResource(R.string.smart_ignore))
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = BeamUi.minTouchTarget)
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        }
    }
}

@Composable
private fun PostScanSmartFolderOptionRow(
    label: String,
    supportingText: String?,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    colors: ListItemColors,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val palette = BeamColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { this.selected = selected },
        onClick = onClick,
        enabled = enabled,
        color = if (selected) palette.secondaryCont else Color.Transparent
    ) {
        ListItem(
            headlineContent = {
                Text(
                    text = label,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                )
            },
            supportingContent = supportingText?.let {
                {
                    Text(
                        text = it,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            leadingContent = {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) palette.secondary else palette.textSub
                )
            },
            trailingContent = {
                RadioButton(
                    selected = selected,
                    onClick = onClick,
                    enabled = enabled
                )
            },
            colors = colors
        )
    }
}

@Composable
private fun PostScanDetailsCard(
    name: String,
    onNameChange: (String) -> Unit,
    selectedFolderName: String?,
    proposedFolderName: String?,
    dueDateValue: String?,
    dueDateIsSuggested: Boolean,
    onFolderClick: () -> Unit,
    onDueDateClick: () -> Unit
) {
    val palette = postScanPalette()
    val hasProposedFolder = selectedFolderName == null && proposedFolderName != null
    val folderValue = selectedFolderName
        ?: proposedFolderName
        ?: stringResource(R.string.no_folder)
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val policy = BeamUi.adaptivePolicyFor(
            width = maxWidth,
            fontScale = LocalDensity.current.fontScale
        )
        val rowMinHeight = if (policy.useLargeTextRows) BeamUi.largeTextRowMinHeight else BeamUi.minTouchTarget

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = palette.surface,
            shape = RoundedCornerShape(BeamRadius.lg),
            border = BorderStroke(BeamUi.borderThin, palette.borderSoft)
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = rowMinHeight)
                        .padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
                ) {
                    Icon(
                        imageVector = BeamIcons.PdfDocument,
                        contentDescription = null,
                        tint = palette.textMuted,
                        modifier = Modifier.size(BeamUi.iconSm)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
                    ) {
                        Text(
                            text = stringResource(R.string.review_document_name_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = if (policy.allowFunctionalTextWrap) 2 else 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        BasicTextField(
                            value = name,
                            onValueChange = onNameChange,
                            singleLine = false,
                            maxLines = 2,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = palette.text,
                                fontWeight = FontWeight.SemiBold
                            ),
                            modifier = Modifier.fillMaxWidth(),
                            decorationBox = { innerTextField ->
                                Box {
                                    if (name.isBlank()) {
                                        Text(
                                            text = stringResource(R.string.rename_empty_error),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.danger,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    innerTextField()
                                }
                            }
                        )
                    }
                    Icon(
                        imageVector = BeamIcons.Edit,
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(BeamUi.iconSm)
                    )
                }

                HorizontalDivider(color = palette.borderSoft)

                Surface(
                    onClick = onFolderClick,
                    color = palette.surface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = rowMinHeight)
                            .padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
                    ) {
                        Icon(
                            imageVector = BeamIcons.Folder,
                            contentDescription = null,
                            tint = palette.textMuted,
                            modifier = Modifier.size(BeamUi.iconSm)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
                        ) {
                            Text(
                                text = stringResource(R.string.review_folder_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = if (policy.allowFunctionalTextWrap) 2 else 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = folderValue,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selectedFolderName == null && !hasProposedFolder) {
                                    palette.textMuted
                                } else {
                                    palette.text
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (hasProposedFolder) {
                                Text(
                                    text = stringResource(R.string.smart_proposed_folder),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.primary,
                                    maxLines = if (policy.allowFunctionalTextWrap) 2 else 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Icon(
                            imageVector = BeamIcons.ChevronRight,
                            contentDescription = null,
                            tint = palette.textTertiary,
                            modifier = Modifier.size(BeamUi.iconSm)
                        )
                    }
                }

                HorizontalDivider(color = palette.borderSoft)

                Surface(
                    onClick = onDueDateClick,
                    color = palette.surface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = rowMinHeight)
                            .padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
                    ) {
                        Icon(
                            imageVector = BeamIcons.Reminder,
                            contentDescription = null,
                            tint = palette.textMuted,
                            modifier = Modifier.size(BeamUi.iconSm)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
                        ) {
                            Text(
                                text = stringResource(R.string.reminder_due_date_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = if (policy.allowFunctionalTextWrap) 2 else 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = dueDateValue ?: stringResource(R.string.post_scan_due_date_add),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (dueDateValue == null) palette.textMuted else palette.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (dueDateIsSuggested) {
                                Text(
                                    text = stringResource(R.string.reminder_ocr_suggestion_title),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.primary,
                                    maxLines = if (policy.allowFunctionalTextWrap) 2 else 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Icon(
                            imageVector = BeamIcons.ChevronRight,
                            contentDescription = null,
                            tint = palette.textTertiary,
                            modifier = Modifier.size(BeamUi.iconSm)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingContent() {
    var showSpinner by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(POST_SCAN_LOADING_SPINNER_DELAY_MILLIS)
        showSpinner = true
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (showSpinner) {
            CircularProgressIndicator()
        }
    }
}

@Composable
private fun ErrorContent(message: String) {
    Box(Modifier.fillMaxSize().padding(BeamUi.space32), contentAlignment = Alignment.Center) {
        Text(message, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun DiscardScanDialog(
    sourceType: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val isImport = sourceType == SOURCE_TYPE_IMPORT
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (isImport) R.string.post_scan_discard_import_title else R.string.post_scan_discard_title
                )
            )
        },
        text = {
            Text(
                stringResource(
                    if (isImport) R.string.post_scan_discard_import_body else R.string.post_scan_discard_body
                )
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = stringResource(
                        if (isImport) R.string.post_scan_discard_import_confirm else R.string.post_scan_discard_confirm
                    ),
                    color = MaterialTheme.colorScheme.error
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

private suspend fun handleShare(
    context: Context,
    doc: DocumentDetailUiModel,
    controller: DocumentDetailController,
    shareManager: ShareManager
) {
    val intent = shareManager.buildShareIntent(doc.toDomainForPostScan().toShareableDocument(), awaitPrepared = false)
    if (intent != null) {
        try {
            context.startActivity(Intent.createChooser(intent, null))
            controller.onShareCompleted()
        } catch (e: ActivityNotFoundException) {
            controller.onShareFailed("no_share_app")
        } catch (e: Exception) {
            controller.onShareFailed("start_activity_failed")
        }
    } else {
        controller.onShareFailed("no_app_or_file_missing")
    }
}

private suspend fun handleOpen(
    context: Context,
    doc: DocumentDetailUiModel,
    controller: DocumentDetailController,
    shareManager: ShareManager
) {
    val intent = shareManager.buildViewIntentAsync(doc.toDomainForPostScan().toShareableDocument())
    if (intent == null) {
        controller.onOpenFailed("file_missing_or_uri_failed")
        return
    }
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        controller.onOpenFailed("no_pdf_viewer")
    } catch (e: Exception) {
        controller.onOpenFailed("start_activity_failed")
    }
}

private suspend fun handlePrint(
    context: Context,
    doc: DocumentDetailUiModel,
    controller: DocumentDetailController,
    shareManager: ShareManager
) {
    val domainDoc = doc.toDomainForPostScan()
    val adapter = shareManager.buildPrintAdapterAsync(domainDoc.toShareableDocument(), doc.displayName)
    if (adapter == null) {
        controller.onPrintFailed("file_missing_or_uri_failed")
        return
    }

    try {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        printManager.print(
            doc.displayName,
            adapter,
            PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
                .build()
        )
    } catch (e: Exception) {
        controller.onPrintFailed("print_start_failed")
    }
}

private fun sharePlainText(context: Context, text: String) {
    if (text.isBlank()) return
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    try {
        context.startActivity(Intent.createChooser(intent, null))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, context.getString(R.string.error_share_no_app), Toast.LENGTH_SHORT).show()
    }
}

private fun DocumentDetailUiModel.toDomainForPostScan() = DocumentItem(
    id = id,
    fileName = fileName,
    nameSource = nameSource,
    fileUri = fileUri,
    thumbnailUri = thumbnailUri,
    createdAt = 0L,
    pageCount = pageCount
)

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

internal fun LocalDate.toReminderIsoDate(): String =
    format(DateTimeFormatter.ISO_DATE)

private fun LocalDate.formatLocalizedDate(): String =
    format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))

private fun String.toDisplayDueDate(): String =
    try {
        LocalDate.parse(this).formatLocalizedDate()
    } catch (_: DateTimeParseException) {
        this
    }

internal fun LocalDate.toUtcDatePickerMillis(): Long =
    atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

internal fun Long.toLocalDateFromUtcDatePickerMillis(): LocalDate =
    Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

private fun DocumentReminderOption.labelRes(): Int = when (this) {
    DocumentReminderOption.NONE -> R.string.reminder_option_none
    DocumentReminderOption.SAME_DAY -> R.string.reminder_option_same_day
    DocumentReminderOption.ONE_DAY -> R.string.reminder_option_one_day
    DocumentReminderOption.THREE_DAYS -> R.string.reminder_option_three_days
    DocumentReminderOption.SEVEN_DAYS -> R.string.reminder_option_seven_days
}
