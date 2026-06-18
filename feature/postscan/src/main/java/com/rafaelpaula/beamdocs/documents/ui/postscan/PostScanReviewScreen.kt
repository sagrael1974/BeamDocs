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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TipsAndUpdates
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.billing.FeatureManager
import com.rafaelpaula.beamdocs.core.file.PdfPageRenderer
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStoreFactory
import com.rafaelpaula.beamdocs.core.file.ShareManager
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
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailController
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailEvent
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.intelligence.AnalysisSummaryUi
import com.rafaelpaula.beamdocs.documents.ui.detail.components.OcrTextViewerSheetContent
import com.rafaelpaula.beamdocs.documents.ui.needsRecovery
import com.rafaelpaula.beamdocs.documents.ui.components.CreateFolderDialog
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.*
import com.rafaelpaula.beamdocs.documents.ui.rememberShareManager
import com.rafaelpaula.beamdocs.documents.ui.smart.categoryFolderName
import kotlinx.coroutines.launch
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.FormatStyle

@Composable
fun PostScanReviewRoute(
    documentId: Long,
    onNavigateBack: () -> Unit,
    onNavigateToDocuments: () -> Unit,
    onNavigateToPaywall: (String) -> Unit,
    onNavigateToSignDocument: (Long) -> Unit,
    controller: DocumentDetailController
) {
    val context = LocalContext.current
    val uiState by controller.uiState.collectAsStateWithLifecycle()
    val isPro by controller.isPro.collectAsStateWithLifecycle()
    val folders by controller.folders.collectAsStateWithLifecycle()
    val scanPageQuota by controller.scanPageQuota.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val shareManager = rememberShareManager(context)
    val reviewDocument = (uiState as? DocumentDetailUiState.Success)?.document
    var showExitDiscardDialog by remember(reviewDocument?.id) { mutableStateOf(false) }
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
        controller.loadDocument(documentId)
    }

    var createdFolderId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(Unit) {
        controller.events.collect { event ->
            when (event) {
                is DocumentDetailEvent.NavigateBack -> onNavigateBack()
                is DocumentDetailEvent.PostScanReviewSaved -> onNavigateToDocuments()
                is DocumentDetailEvent.PostScanReviewDiscarded -> onNavigateToDocuments()
                is DocumentDetailEvent.ShareDocument -> handleShare(context, event.uiModel, controller, shareManager)
                is DocumentDetailEvent.OpenDocument -> handleOpen(context, event.uiModel, controller, shareManager)
                is DocumentDetailEvent.PrintDocument -> handlePrint(context, event.uiModel, controller, shareManager)
                is DocumentDetailEvent.NavigateToSignDocument -> onNavigateToSignDocument(event.documentId)
                is DocumentDetailEvent.NavigateToPaywall -> onNavigateToPaywall(event.source)
                is DocumentDetailEvent.ShowError -> {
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
        isPro = isPro,
        remainingScanPages = scanPageQuota.remainingPages,
        scanPageLimit = scanPageQuota.limitPages,
        folders = folders,
        snackbarHostState = snackbarHostState,
        onBack = requestBack,
        onRetryOcr = { controller.onAction(DocumentDetailAction.RetryOcr) },
        onShare = { controller.onAction(DocumentDetailAction.ShareClick) },
        onPrint = { controller.onAction(DocumentDetailAction.PrintClick) },
        onDiscard = { controller.onAction(DocumentDetailAction.DiscardPostScanReview) },
        onSave = { name, folderId, requiresSignature, signNow, recordTitleCorrection, proposedFolderName ->
            controller.onAction(
                DocumentDetailAction.SavePostScanReview(
                    name = name,
                    folderId = folderId,
                    requiresSignature = requiresSignature,
                    signNow = signNow,
                    recordTitleCorrection = recordTitleCorrection,
                    proposedFolderName = proposedFolderName
                )
            )
        },
        createdFolderId = createdFolderId,
        onFolderCreatedConsumed = { createdFolderId = null },
        onCreateFolder = { name -> controller.onAction(DocumentDetailAction.CreateFolder(name)) },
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
        onDismissDiscardConfirmation = { showExitDiscardDialog = false }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PostScanReviewScreen(
    uiState: DocumentDetailUiState,
    isPro: Boolean,
    remainingScanPages: Int,
    scanPageLimit: Int,
    folders: List<FolderItem>,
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
        proposedFolderName: String?
    ) -> Unit,
    createdFolderId: Long?,
    onFolderCreatedConsumed: () -> Unit,
    onCreateFolder: (String) -> Unit,
    onAddReminder: (String, String, DocumentReminderOption, DocumentReminderSource) -> Unit,
    showDiscardDialog: Boolean,
    onRequestDiscardConfirmation: () -> Unit,
    onDismissDiscardConfirmation: () -> Unit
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
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back_button)
                        )
                    }
                },
                actions = {
                    if (uiState is DocumentDetailUiState.Success) {
                        PostScanOverflowMenu(
                            onAddReminder = { openReminderSheet(null, DocumentReminderSource.MANUAL) },
                            onSmartSuggestions = {},
                            onDocumentInfo = {},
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
                is DocumentDetailUiState.FileNotFound -> ErrorContent(stringResource(R.string.error_file_missing))
                is DocumentDetailUiState.Error -> ErrorContent(state.message)
                is DocumentDetailUiState.Success -> PostScanReviewContent(
                    document = state.document,
                    isPro = isPro,
                    remainingScanPages = remainingScanPages,
                    scanPageLimit = scanPageLimit,
                    folders = folders,
                    onRetryOcr = onRetryOcr,
                    onShare = onShare,
                    onPrint = onPrint,
                    onDiscard = onDiscard,
                    onSave = onSave,
                    createdFolderId = createdFolderId,
                    onFolderCreatedConsumed = onFolderCreatedConsumed,
                    onCreateFolder = onCreateFolder,
                    showReminderSheet = showReminderSheet,
                    reminderPrefillDate = reminderPrefillDate,
                    reminderSource = reminderSource,
                    onOpenReminderSheet = openReminderSheet,
                    onDismissReminderSheet = { showReminderSheet = false },
                    onAddReminder = onAddReminder,
                    showDiscardDialog = showDiscardDialog,
                    onRequestDiscardConfirmation = onRequestDiscardConfirmation,
                    onDismissDiscardConfirmation = onDismissDiscardConfirmation
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PostScanReviewContent(
    document: DocumentDetailUiModel,
    isPro: Boolean,
    remainingScanPages: Int,
    scanPageLimit: Int,
    folders: List<FolderItem>,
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
        proposedFolderName: String?
    ) -> Unit,
    createdFolderId: Long?,
    onFolderCreatedConsumed: () -> Unit,
    onCreateFolder: (String) -> Unit,
    showReminderSheet: Boolean,
    reminderPrefillDate: String?,
    reminderSource: DocumentReminderSource,
    onOpenReminderSheet: (String?, DocumentReminderSource) -> Unit,
    onDismissReminderSheet: () -> Unit,
    onAddReminder: (String, String, DocumentReminderOption, DocumentReminderSource) -> Unit,
    showDiscardDialog: Boolean,
    onRequestDiscardConfirmation: () -> Unit,
    onDismissDiscardConfirmation: () -> Unit
) {
    var name by remember(document.id, document.displayName) { mutableStateOf(document.displayName) }
    var selectedFolderId by remember(document.id, document.folderId) { mutableStateOf(document.folderId) }
    var hasAutoPrefilledSuggestion by remember(document.id) { mutableStateOf(false) }
    var canUndoAutoPrefill by remember(document.id) { mutableStateOf(false) }
    var titleCorrectionIsExplicit by remember(document.id) { mutableStateOf(false) }
    var autoPrefilledFolder by remember(document.id) { mutableStateOf(false) }
    var showProposedFolder by remember(document.id) { mutableStateOf(true) }
    var showFolderPicker by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var showOcrRecovery by remember(document.id, document.ocrStatus) { mutableStateOf(true) }
    var selectedDueDateIso by remember(document.id) { mutableStateOf<String?>(null) }
    var showOcrTextViewer by remember(document.id) { mutableStateOf(false) }
    var showFullPreview by remember { mutableStateOf(false) }
    var showMoreActions by remember { mutableStateOf(false) }
    var previewBitmap by remember(document.id) { mutableStateOf<Bitmap?>(null) }
    var isPreviewLoading by remember(document.id) { mutableStateOf(false) }
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val textCopiedMessage = stringResource(R.string.ocr_text_copied)
    val documentStore = remember(context) { SecureDocumentStoreFactory.create(context) }

    val proposedFolderName = document.preferredFolderName
        ?: document.category?.let { categoryFolderName(it) }
    val suggestedName = document.suggestedName
        ?.takeIf { it.isNotBlank() && it != document.displayName }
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

    LaunchedEffect(
        document.id,
        document.ocrStatus,
        learnedTitleProposal,
        document.canAutoPrefillLearnedTitle
    ) {
        val canAutoPrefill = isPro &&
            document.canAutoPrefillLearnedTitle &&
            learnedTitleProposal != null
        if (!canAutoPrefill || hasAutoPrefilledSuggestion) return@LaunchedEffect
        name = learnedTitleProposal
        hasAutoPrefilledSuggestion = true
        canUndoAutoPrefill = true
    }

    LaunchedEffect(createdFolderId) {
        val folderId = createdFolderId ?: return@LaunchedEffect
        selectedFolderId = folderId
        showFolderPicker = false
        onFolderCreatedConsumed()
    }

    LaunchedEffect(showFullPreview, document.fileUri) {
        if (!showFullPreview || previewBitmap != null || isPreviewLoading) return@LaunchedEffect
        isPreviewLoading = true
        previewBitmap = PdfPageRenderer.renderFirstPage(
            pdfPath = document.fileUri,
            documentStore = documentStore
        )
        isPreviewLoading = false
    }

    val selectedFolder = folders.firstOrNull { it.id == selectedFolderId }
    val canCreateFolder = isPro || folders.size < FeatureManager.FREE_CUSTOM_FOLDER_LIMIT
    val suggestedFolderName = proposedFolderName
        ?.takeIf { showProposedFolder }
        ?.takeIf { it.isNotBlank() && it.length <= MAX_FOLDER_NAME_LENGTH }
    val suggestedFolderExists = suggestedFolderName != null &&
        folders.any { it.name.equals(suggestedFolderName, ignoreCase = true) }
    val canCreateSuggestedFolder = isPro &&
        canCreateFolder &&
        suggestedFolderName != null &&
        !suggestedFolderExists

    val palette = postScanPalette()
    val smartSuggestedName = suggestedName.takeIf { suggestionGate.showSmartSuggestion }
    val smartProposedFolderName = proposedFolderName.takeIf { suggestionGate.showSmartSuggestion }
    val smartCategoryLabel = document.categoryLabel.takeIf {
        suggestionGate.showSmartSuggestion || (!isPro && suggestionGate.showFreeHint)
    }
    val smartRecognitionState = AnalysisSummaryUi.rememberRecognitionState(
        document = document,
        hasUserFacingSmartSuggestion = suggestionGate.showSmartSuggestion
    )
    val namePrivacyState = AnalysisSummaryUi.buildNamePrivacyState(
        document = document,
        suggestionGate = suggestionGate,
        learnedTitleProposal = learnedTitleProposal.takeIf { isPro }
    )
    val dueDateSuggestion = document.dueDateCandidate
    val dueDateValue = selectedDueDateIso
        ?.toDisplayDueDate()
        ?: dueDateSuggestion?.dueDate?.toDisplayDueDate()
    val analysisSummaryText = analysisSummary?.parts?.joinToString(" - ")
    val privacyNote = when (namePrivacyState) {
        com.rafaelpaula.beamdocs.documents.ui.intelligence.SmartNamePrivacyUiState.KeptPrivate ->
            stringResource(R.string.smart_name_privacy_note)
        null -> null
    }

    BeamAdaptiveContent { metrics ->
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val previewHeight = (maxHeight * 0.52f).coerceAtLeast(BeamUi.Preview.postScanHeight)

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
                onClick = { showFullPreview = true }
            )

        val metadataText = "${document.formattedDate} · ${
            pluralStringResource(R.plurals.page_count, document.pageCount, document.pageCount)
        }"
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            OcrStatusPill(document.ocrStatus)
            if (!document.extractedText.isNullOrBlank()) {
                TextButton(onClick = { showOcrTextViewer = true }) {
                    Text(
                        text = stringResource(R.string.post_scan_action_view_text),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = metadataText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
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
            onPrint = onPrint,
            onMore = { showMoreActions = true }
        )

        PostScanDueDateRow(
            dueDateValue = dueDateValue,
            dueDateIsSuggested = selectedDueDateIso == null && dueDateSuggestion != null,
            onClick = {
                onOpenReminderSheet(dueDateSuggestion?.dueDate, dueDateSuggestion?.let {
                    DocumentReminderSource.OCR_SUGGESTED
                } ?: DocumentReminderSource.MANUAL)
            }
        )

        if (document.sourceType == SOURCE_TYPE_SCAN && !isPro) {
            Text(
                text = stringResource(R.string.scan_pages_remaining, remainingScanPages, scanPageLimit),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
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
                        .padding(horizontal = metrics.screenPaddingHorizontal, vertical = BeamUi.space12)
                        .padding(bottom = metrics.adaptivePolicy.bottomBarContentPadding),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    SaveActions(
                        isNameValid = name.isNotBlank(),
                        onSave = {
                            val effectiveProposed = suggestedFolderName.takeIf { selectedFolderId == null }
                            onSave(
                                name.trim(),
                                selectedFolderId,
                                false,
                                false,
                                titleCorrectionIsExplicit,
                                effectiveProposed
                            )
                        }
                    )
                    TextButton(
                        onClick = onRequestDiscardConfirmation,
                        modifier = Modifier.padding(top = BeamUi.space4)
                    ) {
                        Text(
                            text = stringResource(R.string.post_scan_discard_draft),
                            color = palette.danger
                        )
                    }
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

    if (showMoreActions) {
        PostScanMoreActionsSheet(
            name = name,
            onNameChange = {
                name = it
                titleCorrectionIsExplicit = true
                canUndoAutoPrefill = false
            },
            selectedFolderName = selectedFolder?.name,
            proposedFolderName = suggestedFolderName.takeIf { selectedFolder == null },
            onDismiss = { showMoreActions = false },
            onFolderClick = {
                showMoreActions = false
                showFolderPicker = true
            },
            onAddReminder = {
                showMoreActions = false
                onOpenReminderSheet(null, DocumentReminderSource.MANUAL)
            },
            onDiscard = {
                showMoreActions = false
                onRequestDiscardConfirmation()
            },
            smartContent = {
                SmartHintRow(
                    isPro = isPro,
                    ocrStatus = document.ocrStatus,
                    suggestedName = smartSuggestedName,
                    learnedTitleProposal = learnedTitleProposal.takeIf { isPro },
                    proposedFolderName = smartProposedFolderName,
                    categoryLabelRes = smartCategoryLabel,
                    analysisSummary = analysisSummary.takeIf {
                        suggestionGate.showSmartSuggestion || (!isPro && suggestionGate.showFreeHint)
                    },
                    recognitionState = smartRecognitionState,
                    namePrivacyState = namePrivacyState,
                    canUndoAutoPrefill = canUndoAutoPrefill,
                    autoPrefilledFolder = autoPrefilledFolder,
                    canCreateSuggestedFolder = canCreateSuggestedFolder,
                    onUndoAutoPrefill = {
                        name = document.displayName
                        selectedFolderId = document.folderId
                        canUndoAutoPrefill = false
                        autoPrefilledFolder = false
                        titleCorrectionIsExplicit = false
                        showProposedFolder = false
                    },
                    onApplyManual = {
                        suggestedName?.let { name = it }
                        titleCorrectionIsExplicit = suggestedName != null
                        showProposedFolder = true
                        if (!proposedFolderName.isNullOrBlank()) {
                            val matched = folders.firstOrNull { it.name.equals(proposedFolderName, ignoreCase = true) }
                            if (matched != null) {
                                selectedFolderId = matched.id
                            }
                        }
                    },
                    onApplyLearnedTitle = {
                        learnedTitleProposal?.let { name = it }
                        titleCorrectionIsExplicit = learnedTitleProposal != null
                    },
                    onCreateSuggestedFolder = {
                        suggestedFolderName?.let(onCreateFolder)
                    }
                )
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
            sheetState = sheetState
        ) {
            OcrTextViewerSheetContent(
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
private fun PostScanToolRail(
    onShare: () -> Unit,
    onPrint: () -> Unit,
    onMore: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(BeamRadius.lg),
        border = BorderStroke(BeamUi.borderThin, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(BeamUi.space8),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PostScanToolButton(
                label = stringResource(R.string.post_scan_action_share),
                icon = Icons.Default.Share,
                onClick = onShare,
                modifier = Modifier.weight(1f)
            )
            PostScanToolButton(
                label = stringResource(R.string.post_scan_action_print),
                icon = Icons.Default.Print,
                onClick = onPrint,
                modifier = Modifier.weight(1f)
            )
            PostScanToolButton(
                label = stringResource(R.string.post_scan_action_more),
                icon = Icons.Default.MoreVert,
                onClick = onMore,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PostScanToolButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    muted: Boolean = false
) {
    val contentColor = if (muted) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.primary
    }
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = BeamUi.minTouchTarget),
        shape = RoundedCornerShape(BeamRadius.md),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = contentColor),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = BeamUi.space8,
            vertical = BeamUi.space8
        )
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(BeamUi.iconSm)
        )
        Spacer(Modifier.width(BeamUi.space4))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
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
                imageVector = Icons.Default.Event,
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
private fun PostScanMoreActionsSheet(
    name: String,
    onNameChange: (String) -> Unit,
    selectedFolderName: String?,
    proposedFolderName: String?,
    onDismiss: () -> Unit,
    onFolderClick: () -> Unit,
    onAddReminder: () -> Unit,
    onDiscard: () -> Unit,
    smartContent: @Composable () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val folderValue = selectedFolderName
        ?: proposedFolderName
        ?: stringResource(R.string.no_folder)
    val hasProposedFolder = selectedFolderName == null && proposedFolderName != null
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.space20)
                .padding(bottom = BeamUi.space24),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
        ) {
            Text(
                text = stringResource(R.string.post_scan_more_actions),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = BeamUi.space8)
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(BeamRadius.lg),
                border = BorderStroke(BeamUi.borderThin, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = BeamUi.minTouchTarget)
                            .padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(BeamUi.iconSm)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
                        ) {
                            Text(
                                text = stringResource(R.string.review_document_name_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            BasicTextField(
                                value = name,
                                onValueChange = onNameChange,
                                singleLine = false,
                                maxLines = 2,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(BeamUi.iconSm)
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Surface(
                        onClick = onFolderClick,
                        color = MaterialTheme.colorScheme.surface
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
                                imageVector = Icons.Default.Folder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(BeamUi.iconSm)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
                            ) {
                                Text(
                                    text = stringResource(R.string.review_folder_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = folderValue,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (hasProposedFolder) {
                                    Text(
                                        text = stringResource(R.string.smart_proposed_folder),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(BeamUi.iconSm)
                            )
                        }
                    }
                }
            }
            smartContent()
            PostScanMoreActionRow(
                label = stringResource(R.string.post_scan_action_add_reminder),
                icon = Icons.Default.Event,
                onClick = onAddReminder
            )
            PostScanMoreActionRow(
                label = stringResource(R.string.post_scan_action_smart_suggestions_pro),
                icon = Icons.Default.TipsAndUpdates,
                enabled = false,
                onClick = {}
            )
            PostScanMoreActionRow(
                label = stringResource(R.string.post_scan_action_document_info),
                icon = Icons.Default.Info,
                enabled = false,
                onClick = {}
            )
            HorizontalDivider(
                modifier = Modifier.padding(vertical = BeamUi.space4),
                color = MaterialTheme.colorScheme.outlineVariant
            )
            PostScanMoreActionRow(
                label = stringResource(R.string.post_scan_action_discard),
                icon = Icons.Default.DeleteOutline,
                destructive = true,
                onClick = onDiscard
            )
        }
    }
}

@Composable
private fun PostScanMoreActionRow(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    enabled: Boolean = true,
    destructive: Boolean = false
) {
    val color = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.52f)
        destructive -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(BeamRadius.md)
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
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(BeamUi.iconMd)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = color,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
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
        dragHandle = { BottomSheetDefaults.DragHandle() }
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
                        imageVector = Icons.Default.Event,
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
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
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
    Surface(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        color = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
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
    onSmartSuggestions: () -> Unit,
    onDocumentInfo: () -> Unit,
    onDiscard: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    IconButton(onClick = { expanded = true }) {
        Icon(
            imageVector = Icons.Default.MoreVert,
            contentDescription = stringResource(R.string.post_scan_more_actions)
        )
    }
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = { expanded = false }
    ) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.post_scan_action_add_reminder)) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Event,
                    contentDescription = null
                )
            },
            onClick = {
                expanded = false
                onAddReminder()
            }
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.post_scan_action_smart_suggestions_pro)) },
            enabled = false,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.TipsAndUpdates,
                    contentDescription = null
                )
            },
            onClick = {
                expanded = false
                onSmartSuggestions()
            }
        )
        HorizontalDivider()
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.post_scan_action_discard),
                    color = MaterialTheme.colorScheme.error
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            onClick = {
                expanded = false
                onDiscard()
            }
        )
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text(stringResource(R.string.post_scan_action_document_info)) },
            enabled = false,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null
                )
            },
            onClick = {
                expanded = false
                onDocumentInfo()
            }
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
                        imageVector = Icons.Default.Description,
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
                        imageVector = Icons.Default.Edit,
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
                            imageVector = Icons.Default.Folder,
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
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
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
                            imageVector = Icons.Default.Event,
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
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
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
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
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
