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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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
import com.rafaelpaula.beamdocs.documents.ui.detail.SmartOutcome
import com.rafaelpaula.beamdocs.documents.ui.detail.SmartSuggestionUiInput
import com.rafaelpaula.beamdocs.documents.ui.detail.SmartSuggestionUiPolicy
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
    var previewBitmap by remember(document.id, document.fileUri) { mutableStateOf<Bitmap?>(null) }
    var isPreviewLoading by remember(document.id, document.fileUri) { mutableStateOf(false) }
    var previewAttemptFinished by remember(document.id, document.fileUri) { mutableStateOf(false) }
    // F11: retry counter (0-based) fed into the render effect's keys, so a failed
    // open/render (file still landing after import) is retried a few times with a
    // short backoff instead of leaving a placeholder for the whole session.
    var previewAttempt by remember(document.id, document.fileUri) { mutableStateOf(0) }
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

    LaunchedEffect(document.id, document.fileUri, isSaving, previewAttempt) {
        if (isSaving || previewBitmap != null) return@LaunchedEffect
        previewAttemptFinished = false
        isPreviewLoading = true
        val result = try {
            val openResult = pdfPageRepository.openDocument(
                documentId = document.id,
                pdfPath = document.fileUri,
                purpose = ReadablePdfPurpose.POST_SCAN_PREVIEW
            )
            if (openResult !is PdfPageOpenResult.Success) {
                PostScanPreviewAttemptResult.OPEN_FAILED
            } else {
                when (
                    val renderResult = pdfPageRepository.renderPage(
                        documentId = document.id,
                        pageIndex = 0,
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

    DisposableEffect(document.id, document.fileUri) {
        val closeDocumentId = document.id
        val closePdfPath = document.fileUri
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
        com.rafaelpaula.beamdocs.documents.ui.intelligence.SmartNamePrivacyUiState.KeptPrivate ->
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

        if (stripRole == PostScanSmartStripRole.Smart) {
            // One strip: whether Smart auto-named the document or only proposes a
            // value, the whole strip and its single text action open the Smart
            // sheet. Never Dokumentinfo (F2), never inline folder creation (F14).
            SmartReviewStrip(
                modifier = Modifier.focusRequester(smartStripFocusRequester),
                isAnalyzing = suggestion.isAnalyzing,
                autoApplied = smartNameAutoApplied,
                suggestedName = suggestion.name,
                proposedFolderName = suggestedFolderName.takeIf { selectedFolder == null },
                keptPrivate = suggestion.namePrivacyKeptPrivate,
                onOpenSheet = { showSmartSuggestionSheet = true }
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
            // "Sign now" saves + opens signing, but no longer flags the doc for the
            // removed "to sign" queue (requiresSignature stays a dormant, always-false
            // column).
            onSign = { saveReview(false, true) },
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
            canCreateFolder = true,
            onPick = { folderId ->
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
    onConfirm: (name: String, folderId: Long?, explicitNoFolder: Boolean, corrected: Boolean) -> Unit,
    onReject: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val palette = BeamColors.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val initialFolderOption = remember(proposedFolderName, selectedFolderId) {
        when {
            !proposedFolderName.isNullOrBlank() -> PostScanSmartFolderOption.Proposed
            selectedFolderId != null -> PostScanSmartFolderOption.Existing(selectedFolderId)
            else -> PostScanSmartFolderOption.NoFolder
        }
    }
    // Slice 4: the field is never empty when the document has a name. Falls back to
    // the current draft when there is no suggested name.
    val initialDraftName = remember(suggestedName, currentName) {
        suggestedName?.trim()?.takeIf { it.isNotBlank() } ?: currentName
    }
    var draftName by remember(initialDraftName) { mutableStateOf(initialDraftName) }
    var selectedFolderOption by remember(initialFolderOption) { mutableStateOf(initialFolderOption) }
    val canConfirm = !isAnalyzing && (
        draftName.isNotBlank() ||
            proposedFolderName?.isNotBlank() == true ||
            selectedFolderOption is PostScanSmartFolderOption.Existing ||
            selectedFolderOption == PostScanSmartFolderOption.NoFolder
        )
    val confirm = {
        val explicitNoFolder = selectedFolderOption == PostScanSmartFolderOption.NoFolder
        val resolvedFolderId = when (val opt = selectedFolderOption) {
            is PostScanSmartFolderOption.Existing -> opt.folderId
            PostScanSmartFolderOption.NoFolder,
            PostScanSmartFolderOption.Proposed -> null
        }
        val nameEdited = draftName.trim() != initialDraftName.trim()
        val folderEdited = selectedFolderOption != initialFolderOption
        onConfirm(draftName.trim(), resolvedFolderId, explicitNoFolder, nameEdited || folderEdited)
    }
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
                // Done only dismisses the keyboard — it must never trigger
                // Übernehmen. Keyboard submit with three differently-consequential
                // actions is an easy path to an accidental accept (§9).
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { keyboardController?.hide() }),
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

            // Übernehmen (primary) / Vorschlag ablehnen (secondary, highlighted) /
            // Abbrechen (secondary, neutral). Reject carries a permanent effect
            // (ignored fingerprint), so it is visually and verbally distinct from
            // Abbrechen but not destructive-red — nothing is deleted (§9).
            Button(
                onClick = confirm,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = BeamUi.buttonHeight),
                enabled = canConfirm,
                shape = RoundedCornerShape(BeamUi.dialogButtonRadius)
            ) {
                Text(stringResource(R.string.smart_apply))
            }
            OutlinedButton(
                onClick = onReject,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = BeamUi.minTouchTarget),
                shape = RoundedCornerShape(BeamUi.dialogButtonRadius)
            ) {
                Text(
                    text = stringResource(R.string.smart_reject_suggestion),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = BeamUi.minTouchTarget)
            ) {
                Text(stringResource(R.string.cancel))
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
