package com.rafaelpaula.beamdocs.documents.ui.detail

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.print.PrintAttributes
import android.print.PrintManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rafaelpaula.beamdocs.core.file.DisplayNameFormatter
import com.rafaelpaula.beamdocs.core.file.ShareManager
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamMenuRow
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateLayer
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.model.toShareableDocument
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderSuggestionConfidence
import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderSuggestionPolicy
import com.rafaelpaula.beamdocs.documents.ui.rememberShareManager
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DocumentTypePickerDialog
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailErrorContent
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailFileNotFoundContent
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailMoveToFolderDialog
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailLoadingContent
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailSmartHintCard
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailSmartSuggestionCard
import com.rafaelpaula.beamdocs.documents.ui.detail.components.OcrTextViewerSheetContent
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailRenameDialog
import com.rafaelpaula.beamdocs.documents.ui.detail.components.SmartSuggestionEditDialog
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailReminderStatus
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailReminderUiModel
import com.rafaelpaula.beamdocs.documents.ui.intelligence.AnalysisSummaryUi
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanPalette
import com.rafaelpaula.beamdocs.documents.ui.smart.folderSuggestionName
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamPalette
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfWorkspacePageLayout
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfViewerUiState
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfWorkspaceContent
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfViewerViewModel
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfWorkspacePageSizing
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

@Composable
fun DocumentDetailRoute(
    documentId: Long,
    isReviewMode: Boolean,
    openReminderSheet: Boolean,
    onNavigateBack: () -> Unit,
    onNavigateToPaywall: (String) -> Unit,
    onNavigateToSignDocument: (Long) -> Unit,
    onNavigateToDocuments: () -> Unit,
    viewModel: DocumentDetailViewModel = hiltViewModel(),
    pdfViewerViewModel: PdfViewerViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isPro by viewModel.isPro.collectAsStateWithLifecycle()
    val pdfViewerState by pdfViewerViewModel.uiState.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val routeScope = androidx.compose.runtime.rememberCoroutineScope()
    val shareManager = rememberShareManager(context)
    var isPreparingShare by remember { mutableStateOf(false) }

    LaunchedEffect(documentId) {
        viewModel.loadDocument(documentId)
    }

    val previewDocument = (uiState as? DocumentDetailUiState.Success)?.document
    LaunchedEffect(previewDocument?.id) {
        if (previewDocument != null) {
            pdfViewerViewModel.loadDocument(documentId = previewDocument.id)
        } else {
            pdfViewerViewModel.onBackgroundedOrLocked()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> pdfViewerViewModel.restoreAfterBackgroundIfNeeded()
                Lifecycle.Event.ON_STOP -> {
                    pdfViewerViewModel.onBackgroundedOrLocked()
                    shareManager.clearPreparedShare()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            pdfViewerViewModel.onBackgroundedOrLocked()
            shareManager.clearPreparedShare()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is DocumentDetailEvent.NavigateBack ->
                    onNavigateBack()

                is DocumentDetailEvent.ShareDocument ->
                    try {
                        isPreparingShare = true
                        handleShare(context, event.uiModel, viewModel, shareManager)
                    } finally {
                        isPreparingShare = false
                    }

                is DocumentDetailEvent.OpenDocument ->
                    handleOpen(context, event.uiModel, viewModel, shareManager)

                is DocumentDetailEvent.PrintDocument ->
                    handlePrint(context, event.uiModel, viewModel, shareManager)

                is DocumentDetailEvent.NavigateToSignDocument ->
                    onNavigateToSignDocument(event.documentId)

                is DocumentDetailEvent.NavigateToPaywall ->
                    onNavigateToPaywall(event.source)

                is DocumentDetailEvent.ShowMessage ->
                    snackbarHostState.showSnackbar(context.getString(event.messageRes))

                is DocumentDetailEvent.ShowError ->
                    snackbarHostState.showSnackbar(context.getString(event.messageRes))

                is DocumentDetailEvent.SmartSuggestionApplied ->
                    if (isReviewMode) onNavigateToDocuments()

                is DocumentDetailEvent.PostScanReviewSaved ->
                    onNavigateToDocuments()

                is DocumentDetailEvent.PostScanReviewDiscarded ->
                    onNavigateToDocuments()

                is DocumentDetailEvent.FolderCreated -> Unit
                is DocumentDetailEvent.ReminderSaved -> snackbarHostState.showSnackbar(
                    context.getString(
                        if (event.notificationsEnabled) {
                            R.string.reminder_saved
                        } else {
                            R.string.reminder_saved_notifications_off
                        }
                    )
                )
            }
        }
    }

    DocumentDetailScreen(
        uiState = uiState,
        pdfViewerState = pdfViewerState,
        folders = folders,
        isPro = isPro,
        isPreparingShare = isPreparingShare,
        snackbarHostState = snackbarHostState,
        openReminderSheet = openReminderSheet,
        onVisiblePageChanged = pdfViewerViewModel::onVisiblePageChanged,
        onRetryPage = pdfViewerViewModel::retryPage,
        onSharePress = {
            val document = (uiState as? DocumentDetailUiState.Success)?.document ?: return@DocumentDetailScreen
            routeScope.launch {
                shareManager.prepareShare(document.toDomainForShare().toShareableDocument())
            }
        },
        onAction = viewModel::onAction
    )
}

private suspend fun handleShare(
    context: Context,
    doc: DocumentDetailUiModel,
    viewModel: DocumentDetailViewModel,
    shareManager: ShareManager
) {
    val domainDoc = doc.toDomainForShare()
    val intent = shareManager.buildShareIntent(domainDoc.toShareableDocument(), awaitPrepared = true)
    if (intent != null) {
        try {
            context.startActivity(Intent.createChooser(intent, null))
            viewModel.onShareCompleted()
        } catch (e: ActivityNotFoundException) {
            viewModel.onShareFailed("no_share_app")
        } catch (e: Exception) {
            viewModel.onShareFailed("start_activity_failed")
        }
    } else {
        viewModel.onShareFailed("no_app_or_file_missing")
    }
}

private suspend fun handleOpen(
    context: Context,
    doc: DocumentDetailUiModel,
    viewModel: DocumentDetailViewModel,
    shareManager: ShareManager
) {
    val domainDoc = doc.toDomainForShare()
    val intent = shareManager.buildViewIntentAsync(domainDoc.toShareableDocument())
    if (intent == null) {
        viewModel.onOpenFailed("file_missing_or_uri_failed")
        return
    }
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        viewModel.onOpenFailed("no_pdf_viewer")
    } catch (e: Exception) {
        viewModel.onOpenFailed("start_activity_failed")
    }
}

private suspend fun handlePrint(
    context: Context,
    doc: DocumentDetailUiModel,
    viewModel: DocumentDetailViewModel,
    shareManager: ShareManager
) {
    val domainDoc = doc.toDomainForShare()
    val adapter = shareManager.buildPrintAdapterAsync(domainDoc.toShareableDocument(), doc.displayName)
    if (adapter == null) {
        viewModel.onPrintFailed("file_missing_or_uri_failed")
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
        viewModel.onPrintFailed("print_start_failed")
    }
}

private fun DocumentDetailUiModel.toDomainForShare() = DocumentItem(
    id = id,
    fileName = fileName,
    nameSource = nameSource,
    fileUri = fileUri,
    thumbnailUri = thumbnailUri,
    createdAt = 0L,
    pageCount = pageCount
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentDetailScreen(
    uiState: DocumentDetailUiState,
    pdfViewerState: PdfViewerUiState,
    folders: List<FolderItem>,
    isPro: Boolean,
    isPreparingShare: Boolean,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    openReminderSheet: Boolean = false,
    onVisiblePageChanged: (Int, Int) -> Unit,
    onRetryPage: (Int, Int) -> Unit,
    onSharePress: () -> Unit,
    onAction: (DocumentDetailAction) -> Unit
) {
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showReminderSheet by remember { mutableStateOf(false) }
    var reminderToDelete by remember { mutableStateOf<DocumentDetailReminderUiModel?>(null) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showOverflowSheet by remember { mutableStateOf(false) }
    var showMoveFolderDialog by remember { mutableStateOf(false) }
    var showDocumentTypeDialog by remember { mutableStateOf(false) }
    var showForgetCorrectionMemoryDialog by remember { mutableStateOf(false) }
    var showDocumentInfoSheet by remember { mutableStateOf(false) }
    var showOcrPanel by remember { mutableStateOf(false) }
    var ocrPanelMode by remember { mutableStateOf(DetailOcrPanelMode.Half) }
    var showSmartEditDialog by remember { mutableStateOf(false) }
    val successState = uiState as? DocumentDetailUiState.Success
    val doc = successState?.document
    val ocrText = doc?.extractedText?.takeIf { it.isNotBlank() }
    val overflowSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val textCopiedMessage = stringResource(R.string.ocr_text_copied)
    val palette = postScanPalette()
    val analysisSummary = doc?.let { AnalysisSummaryUi.rememberSummary(it) }
    val analysisSummaryText = analysisSummary?.let { summary ->
        "${stringResource(summary.prefixRes)}: ${summary.parts.joinToString(", ")}"
    }
    val privacyNote = doc
        ?.takeIf { it.namingSuppressedFieldCount > 0 }
        ?.let { stringResource(R.string.smart_name_privacy_note) }
    val previewPdfState = doc?.let { document ->
        pdfViewerState.withDetailMetadataFallback(document)
    } ?: pdfViewerState

    LaunchedEffect(openReminderSheet, doc?.id) {
        if (openReminderSheet && doc != null) {
            showReminderSheet = true
        }
    }

    BackHandler(enabled = showOcrPanel) {
        showOcrPanel = false
        ocrPanelMode = DetailOcrPanelMode.Half
    }

    Scaffold(
        containerColor = palette.bg,
        topBar = {
            CenterAlignedTopAppBar(
                modifier = Modifier.semantics {
                    isTraversalGroup = true
                    traversalIndex = DetailTopBarTraversalIndex
                },
                title = {
                    Text(
                        text = doc?.displayName ?: stringResource(R.string.detail_title),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { onAction(DocumentDetailAction.BackClick) }) {
                        Icon(
                            BeamIcons.Back,
                            contentDescription = stringResource(R.string.cd_back_button)
                        )
                    }
                },
                actions = {
                    if (doc != null) {
                        IconButton(onClick = { showOverflowSheet = true }) {
                            Icon(
                                BeamIcons.MoreHorizontal,
                                contentDescription = stringResource(R.string.post_scan_more_actions)
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = palette.bg,
                    navigationIconContentColor = palette.text,
                    actionIconContentColor = palette.text
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (val state = uiState) {
                is DocumentDetailUiState.Loading -> DetailLoadingContent()
                is DocumentDetailUiState.FileNotFound -> DetailFileNotFoundContent(
                    onDeleteOrphan = { onAction(DocumentDetailAction.DeleteOrphanClick) },
                    onBack = { onAction(DocumentDetailAction.BackClick) }
                )
                is DocumentDetailUiState.Error -> DetailErrorContent(message = state.message)
                is DocumentDetailUiState.Success -> {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding()
                            .padding(horizontal = BeamUi.space20)
                            .padding(bottom = BeamUi.space20)
                    ) {
                        val targetPanelHeight = if (showOcrPanel) {
                            maxHeight * ocrPanelMode.heightFraction
                        } else {
                            0.dp
                        }
                        val animatedPanelHeight by animateDpAsState(
                            targetValue = targetPanelHeight,
                            label = "detailOcrPanelHeight"
                        )
                        val panelHeight = if (showOcrPanel) {
                            animatedPanelHeight.coerceAtLeast(DetailOcrPanelMinHeight)
                        } else {
                            0.dp
                        }
                        val bottomContentPadding = if (showOcrPanel) {
                            panelHeight + BeamUi.space12
                        } else {
                            0.dp
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = bottomContentPadding),
                            verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
                        ) {
                            DetailPreviewPanel(
                                document = state.document,
                                previewPdfState = previewPdfState,
                                isOcrPanelOpen = showOcrPanel,
                                onVisiblePageChanged = onVisiblePageChanged,
                                onRetryPage = onRetryPage,
                                onOpenText = {
                                    showOcrPanel = true
                                    ocrPanelMode = DetailOcrPanelMode.Half
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            )
                            if (!showOcrPanel) {
                                DetailDocumentControlPanel(
                                    document = state.document,
                                    isPreparingShare = isPreparingShare,
                                    isPro = isPro,
                                    onSharePress = onSharePress,
                                    onShare = { onAction(DocumentDetailAction.ShareClick) },
                                    onSign = { onAction(DocumentDetailAction.SignClick) },
                                    onReminder = { showReminderSheet = true },
                                    onApplySmartSuggestion = { name, category, folderName ->
                                        onAction(DocumentDetailAction.ApplySmartSuggestion(name, category, folderName))
                                    },
                                    onEditSmartSuggestion = { showSmartEditDialog = true },
                                    onIgnoreSmartSuggestion = { onAction(DocumentDetailAction.IgnoreSmartSuggestion) }
                                )
                            }
                        }

                        if (showOcrPanel) {
                            DetailOcrBottomPanel(
                                document = state.document,
                                text = ocrText,
                                panelMode = ocrPanelMode,
                                height = panelHeight,
                                smartSummary = analysisSummaryText,
                                privacyNote = privacyNote,
                                onDismiss = {
                                    showOcrPanel = false
                                    ocrPanelMode = DetailOcrPanelMode.Half
                                },
                                onPanelModeChange = { ocrPanelMode = it },
                                onCopyAll = { text ->
                                    clipboardManager.setText(AnnotatedString(text))
                                    Toast.makeText(context, textCopiedMessage, Toast.LENGTH_SHORT).show()
                                },
                                onShareText = { text -> sharePlainText(context, text) },
                                onRetryOcr = {
                                    showOcrPanel = false
                                    ocrPanelMode = DetailOcrPanelMode.Half
                                    onAction(DocumentDetailAction.RetryOcr)
                                },
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showOverflowSheet && successState != null) {
        val sheetDocument = successState.document
        ModalBottomSheet(
            onDismissRequest = { showOverflowSheet = false },
            sheetState = overflowSheetState
        ) {
            DetailOverflowSheetContent(
                document = sheetDocument,
                onMoveToFolder = {
                    showOverflowSheet = false
                    showMoveFolderDialog = true
                },
                onDocumentInfo = {
                    showOverflowSheet = false
                    showDocumentInfoSheet = true
                },
                onChangeDocumentType = {
                    showOverflowSheet = false
                    showDocumentTypeDialog = true
                },
                onForgetCorrectionMemory = {
                    showOverflowSheet = false
                    showForgetCorrectionMemoryDialog = true
                },
                onRename = {
                    showOverflowSheet = false
                    showRenameDialog = true
                },
                onOpenExternally = {
                    showOverflowSheet = false
                    onAction(DocumentDetailAction.OpenPdfClick)
                },
                onPrint = {
                    showOverflowSheet = false
                    onAction(DocumentDetailAction.PrintClick)
                },
                onToggleFavorite = {
                    showOverflowSheet = false
                    onAction(DocumentDetailAction.ToggleFavorite(!sheetDocument.isFavorite))
                },
                onDelete = {
                    showOverflowSheet = false
                    showDeleteDialog = true
                }
            )
        }
    }

    if (showMoveFolderDialog && doc != null) {
        DetailMoveToFolderDialog(
            folders = folders,
            selectedFolderId = doc.folderId,
            onMove = { folderId ->
                onAction(DocumentDetailAction.MoveToFolder(folderId))
                showMoveFolderDialog = false
            },
            onDismiss = { showMoveFolderDialog = false }
        )
    }

    if (showDocumentTypeDialog && doc != null) {
        DocumentTypePickerDialog(
            selectedType = doc.currentDocumentType(),
            onTypeSelected = { type ->
                onAction(DocumentDetailAction.ChangeDocumentType(type))
                showDocumentTypeDialog = false
            },
            onDismiss = { showDocumentTypeDialog = false }
        )
    }

    if (showForgetCorrectionMemoryDialog && doc != null) {
        AlertDialog(
            onDismissRequest = { showForgetCorrectionMemoryDialog = false },
            title = { Text(stringResource(R.string.correction_memory_forget_issuer_title)) },
            text = { Text(stringResource(R.string.correction_memory_forget_issuer_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onAction(DocumentDetailAction.ForgetCorrectionMemoryForIssuer)
                        showForgetCorrectionMemoryDialog = false
                    }
                ) {
                    Text(
                        text = stringResource(R.string.correction_memory_forget_issuer_confirm),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showForgetCorrectionMemoryDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showDocumentInfoSheet && doc != null) {
        DetailDocumentInfoSheet(
            document = doc,
            onDismiss = { showDocumentInfoSheet = false }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.delete_confirm_title)) },
            text = { Text(stringResource(R.string.delete_confirm_message)) },
            confirmButton = {
                TextButton(onClick = {
                    onAction(DocumentDetailAction.DeleteClick)
                    showDeleteDialog = false
                }) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showReminderSheet && doc != null) {
        AddOrEditReminderSheet(
            document = doc,
            onDismiss = { showReminderSheet = false },
            onDelete = { reminder ->
                reminderToDelete = reminder
                showReminderSheet = false
            },
            onSave = { reminderId, dueDate, reminderOption, source ->
                onAction(
                    DocumentDetailAction.AddDocumentReminder(
                        existingReminderId = reminderId,
                        title = doc.displayName,
                        dueDate = dueDate,
                        reminderOption = reminderOption,
                        source = source,
                        notificationsEnabled = reminderOption == DocumentReminderOption.NONE ||
                            android.os.Build.VERSION.SDK_INT < 33 ||
                            androidx.core.content.ContextCompat.checkSelfPermission(
                                context,
                                android.Manifest.permission.POST_NOTIFICATIONS
                            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    )
                )
                showReminderSheet = false
            }
        )
    }

    reminderToDelete?.let { reminder ->
        AlertDialog(
            onDismissRequest = { reminderToDelete = null },
            title = { Text(stringResource(R.string.reminder_delete_title)) },
            text = { Text(stringResource(R.string.reminder_delete_body, doc?.displayName ?: reminder.formattedDueDate)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onAction(DocumentDetailAction.DeleteDocumentReminder(reminder.reminderId))
                        reminderToDelete = null
                    }
                ) {
                    Text(
                        text = stringResource(R.string.reminder_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { reminderToDelete = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showRenameDialog) {
        val currentName = (uiState as? DocumentDetailUiState.Success)?.document
            ?.let { document ->
                document.displayName.ifBlank {
                    DisplayNameFormatter.fromPdfFileName(document.fileName)
                }
            }
            .orEmpty()
        DetailRenameDialog(
            currentName = currentName,
            onConfirm = { newName ->
                onAction(DocumentDetailAction.RenameConfirm(newName))
                showRenameDialog = false
            },
            onDismiss = { showRenameDialog = false }
        )
    }

    if (showSmartEditDialog && doc != null) {
        val proposedFolderName = doc.preferredFolderName
            ?: folderSuggestionName(
                FolderSuggestionPolicy.computeFolderSuggestion(
                    categoryKey = doc.category,
                    confidence = FolderSuggestionConfidence.fromAnalysisConfidence(doc.analysisConfidence)
                )
            )
        SmartSuggestionEditDialog(
            document = doc,
            folders = folders,
            proposedFolderName = proposedFolderName,
            onApply = { name, category, folderName ->
                onAction(DocumentDetailAction.ApplySmartSuggestion(name, category, folderName))
                showSmartEditDialog = false
            },
            onDismiss = { showSmartEditDialog = false }
        )
    }

}

@Composable
private fun DetailPreviewPanel(
    document: DocumentDetailUiModel,
    previewPdfState: PdfViewerUiState,
    isOcrPanelOpen: Boolean,
    onVisiblePageChanged: (Int, Int) -> Unit,
    onRetryPage: (Int, Int) -> Unit,
    onOpenText: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val horizontalContentPadding = if (isOcrPanelOpen) BeamUi.space4 else BeamUi.space16
    val pageOuterPadding = if (isOcrPanelOpen) BeamUi.space4 else BeamUi.space8
    val pageInnerPadding = if (isOcrPanelOpen) BeamUi.space8 else BeamUi.space16

    Surface(
        modifier = modifier.heightIn(min = DetailPreviewPanelMinHeight),
        shape = RoundedCornerShape(BeamRadius.xl),
        color = if (palette.isDark) palette.surfaceRaised else palette.surface,
        contentColor = palette.text
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            PdfWorkspaceContent(
                uiState = previewPdfState,
                onVisiblePageChanged = onVisiblePageChanged,
                pageLayout = PdfWorkspacePageLayout.Horizontal,
                pageSizing = PdfWorkspacePageSizing.FillFrame,
                backgroundColor = if (palette.isDark) palette.surfaceRaised else palette.surface,
                horizontalContentPadding = PaddingValues(horizontal = horizontalContentPadding),
                pageContentPadding = PaddingValues(
                    horizontal = pageOuterPadding,
                    vertical = pageOuterPadding
                ),
                pageContentAlignment = Alignment.Center,
                pageSpacing = BeamUi.space4,
                pageInnerPadding = pageInnerPadding,
                onRetryPage = onRetryPage,
                showLoadingIndicator = false,
                modifier = Modifier.fillMaxSize()
            )
            DetailPageIndicator(
                visiblePage = previewPdfState.visiblePage,
                pageCount = previewPdfState.pageCount,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = BeamUi.space16, end = BeamUi.space16)
            )
            if (!isOcrPanelOpen) {
                DetailOcrStatusChip(
                    document = document,
                    onClick = onOpenText,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = BeamUi.space16, bottom = BeamUi.space16)
                )
            }
        }
    }
}

private fun PdfViewerUiState.withDetailMetadataFallback(
    document: DocumentDetailUiModel
): PdfViewerUiState =
    copy(
        documentTitle = documentTitle ?: document.displayName,
        thumbnailUri = thumbnailUri ?: document.thumbnailUri,
        pageCount = pageCount.takeIf { it > 0 } ?: document.pageCount.coerceAtLeast(1),
        visiblePage = visiblePage.coerceAtLeast(0)
    )

@Composable
private fun DetailOcrBottomPanel(
    document: DocumentDetailUiModel,
    text: String?,
    panelMode: DetailOcrPanelMode,
    height: Dp,
    smartSummary: String?,
    privacyNote: String?,
    onDismiss: () -> Unit,
    onPanelModeChange: (DetailOcrPanelMode) -> Unit,
    onCopyAll: (String) -> Unit,
    onShareText: (String) -> Unit,
    onRetryOcr: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        shape = RoundedCornerShape(
            topStart = BeamRadius.sheet,
            topEnd = BeamRadius.sheet
        ),
        color = if (palette.isDark) palette.surfaceRaised else palette.surface,
        contentColor = palette.text,
        tonalElevation = BeamElevation.modal,
        border = BorderStroke(BeamUi.borderHairline, palette.borderSoft)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
        ) {
            DetailOcrPanelHandle(
                panelMode = panelMode,
                onDismiss = onDismiss,
                onPanelModeChange = onPanelModeChange
            )
            OcrTextViewerSheetContent(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                title = stringResource(R.string.ocr_text_title),
                text = text,
                ocrStatus = document.ocrStatus,
                layoutJson = document.ocrLayoutJson,
                smartSummary = smartSummary,
                suggestedName = document.suggestedName,
                folderName = document.preferredFolderName ?: document.folderName,
                privacyNote = privacyNote,
                canRetryOcr = document.ocrStatus != OcrStatus.PENDING &&
                    document.ocrStatus != OcrStatus.PROCESSING,
                onCopyAll = onCopyAll,
                onShareText = onShareText,
                onRetryOcr = onRetryOcr
            )
        }
    }
}

@Composable
private fun DetailOcrPanelHandle(
    panelMode: DetailOcrPanelMode,
    onDismiss: () -> Unit,
    onPanelModeChange: (DetailOcrPanelMode) -> Unit
) {
    val palette = BeamColors.current
    var dragDistance by remember(panelMode) { mutableStateOf(0f) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.minTouchTarget)
            .pointerInput(panelMode) {
                detectVerticalDragGestures(
                    onVerticalDrag = { _, dragAmount ->
                        dragDistance += dragAmount
                    },
                    onDragEnd = {
                        when {
                            dragDistance < -DetailOcrPanelDragThresholdPx ->
                                onPanelModeChange(DetailOcrPanelMode.Expanded)

                            dragDistance > DetailOcrPanelDragThresholdPx &&
                                panelMode == DetailOcrPanelMode.Expanded ->
                                onPanelModeChange(DetailOcrPanelMode.Half)

                            dragDistance > DetailOcrPanelDragThresholdPx ->
                                onDismiss()
                        }
                        dragDistance = 0f
                    },
                    onDragCancel = { dragDistance = 0f }
                )
            }
            .padding(horizontal = BeamUi.space12, vertical = BeamUi.space4),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = {
                onPanelModeChange(
                    if (panelMode == DetailOcrPanelMode.Half) {
                        DetailOcrPanelMode.Expanded
                    } else {
                        DetailOcrPanelMode.Half
                    }
                )
            }
        ) {
            Icon(
                imageVector = if (panelMode == DetailOcrPanelMode.Half) {
                    BeamIcons.ChevronUp
                } else {
                    BeamIcons.ChevronDown
                },
                contentDescription = null,
                tint = palette.textSub
            )
        }
        Surface(
            modifier = Modifier
                .weight(1f)
                .height(DetailOcrPanelHandleHeight)
                .widthIn(max = DetailOcrPanelHandleWidth),
            shape = RoundedCornerShape(BeamRadius.pill),
            color = palette.borderSoft
        ) {}
        IconButton(onClick = onDismiss) {
            Icon(
                imageVector = BeamIcons.Close,
                contentDescription = stringResource(R.string.close),
                tint = palette.textSub
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailDocumentInfoSheet(
    document: DocumentDetailUiModel,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
                text = stringResource(R.string.post_scan_action_document_info),
                style = MaterialTheme.typography.titleMedium,
                color = BeamColors.current.text,
                fontWeight = FontWeight.SemiBold
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(BeamRadius.md),
                color = BeamColors.current.surfaceMuted,
                contentColor = BeamColors.current.text
            ) {
                Column(
                    modifier = Modifier.padding(BeamUi.space12),
                    verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
                ) {
                    DetailInfoRow(
                        label = stringResource(R.string.detail_created_at),
                        value = document.formattedDate
                    )
                    DetailInfoRow(
                        label = stringResource(R.string.detail_file_type),
                        value = stringResource(R.string.detail_file_type_pdf)
                    )
                    DetailInfoRow(
                        label = stringResource(R.string.sort_page_count),
                        value = pluralStringResource(
                            R.plurals.page_count,
                            document.pageCount,
                            document.pageCount
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailInfoRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(0.42f),
            style = MaterialTheme.typography.labelMedium,
            color = BeamColors.current.textMuted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            modifier = Modifier.weight(0.58f),
            style = MaterialTheme.typography.bodyMedium,
            color = BeamColors.current.text,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddOrEditReminderSheet(
    document: DocumentDetailUiModel,
    onDismiss: () -> Unit,
    onDelete: (DocumentDetailReminderUiModel) -> Unit,
    onSave: (String?, String, DocumentReminderOption, DocumentReminderSource) -> Unit
) {
    val existingReminder = document.reminder
    val today = remember { LocalDate.now() }
    var dueDate by remember(existingReminder?.dueDateIso) {
        mutableStateOf(reminderInitialDueDate(existingReminder?.dueDateIso, today))
    }
    var reminderOption by remember(existingReminder?.reminderOption) {
        mutableStateOf(existingReminder?.reminderOption ?: DocumentReminderOption.ONE_DAY)
    }
    var showDatePicker by remember { mutableStateOf(false) }
    val formattedDueDate = remember(dueDate) { dueDate.formatLocalizedDate() }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
            Surface(
                modifier = Modifier.fillMaxWidth(),
                onClick = { showDatePicker = true },
                color = BeamColors.current.surfaceMuted,
                shape = RoundedCornerShape(BeamRadius.md)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = BeamUi.minTouchTarget)
                        .padding(BeamUi.space12),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
                ) {
                    Icon(
                        imageVector = BeamIcons.Reminder,
                        contentDescription = null,
                        tint = BeamColors.current.primary
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
                    ) {
                        Text(
                            text = stringResource(R.string.reminder_due_date_label),
                            style = MaterialTheme.typography.bodyMedium,
                            color = BeamColors.current.text,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = formattedDueDate,
                            style = MaterialTheme.typography.bodySmall,
                            color = BeamColors.current.textSub
                        )
                    }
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
            if (existingReminder != null) {
                TextButton(
                    onClick = { onDelete(existingReminder) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.reminder_delete),
                        color = MaterialTheme.colorScheme.error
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
                        onSave(
                            existingReminder?.reminderId,
                            dueDate.toReminderIsoDate(),
                            reminderOption,
                            existingReminder?.source ?: DocumentReminderSource.MANUAL
                        )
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
        color = if (selected) BeamColors.current.selectedSurface else BeamColors.current.surface,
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
                color = BeamColors.current.text,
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

private fun reminderInitialDueDate(initialDueDate: String?, today: LocalDate): LocalDate =
    initialDueDate
        ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        ?.coerceAtLeast(today)
        ?: today

private fun LocalDate.formatLocalizedDate(): String =
    format(DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM))

private fun LocalDate.toReminderIsoDate(): String =
    format(DateTimeFormatter.ISO_LOCAL_DATE)

private fun LocalDate.toUtcDatePickerMillis(): Long =
    atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()

private fun Long.toLocalDateFromUtcDatePickerMillis(): LocalDate =
    Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

private fun DocumentReminderOption.labelRes(): Int = when (this) {
    DocumentReminderOption.NONE -> R.string.reminder_option_none
    DocumentReminderOption.SAME_DAY -> R.string.reminder_option_same_day
    DocumentReminderOption.ONE_DAY -> R.string.reminder_option_one_day
    DocumentReminderOption.THREE_DAYS -> R.string.reminder_option_three_days
    DocumentReminderOption.SEVEN_DAYS -> R.string.reminder_option_seven_days
}

private fun DocumentDetailUiModel.currentDocumentType(): DocumentType? =
    analysisType
        ?.let { typeName -> DocumentType.entries.firstOrNull { it.name == typeName } }
        ?: category?.let { categoryKey ->
            DocumentType.entries.firstOrNull { it.categoryKey == categoryKey }
        }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailOcrStatusChip(
    document: DocumentDetailUiModel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val wordCount = document.extractedText.wordCountOrNull()
    val compactLabel = stringResource(detailOcrPreviewCompactLabel(document.ocrStatus))
    val fullLabel = if (document.ocrStatus == OcrStatus.DONE && wordCount != null) {
        compactLabel + " \u00B7 " + pluralStringResource(R.plurals.ocr_word_count, wordCount, wordCount)
    } else {
        compactLabel
    }
    val iconColor = detailOcrPreviewColor(document.ocrStatus, palette)
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier = modifier) {
        val useCompactLabel = fontScale >= DetailOcrChipCompactFontScale || maxWidth < DetailOcrChipCompactWidth
        Surface(
            onClick = onClick,
            modifier = Modifier
                .widthIn(max = DetailOcrChipMaxWidth)
                .heightIn(min = BeamUi.minTouchTarget)
                .semantics(mergeDescendants = true) {
                    contentDescription = fullLabel
                    role = Role.Button
                },
            shape = RoundedCornerShape(BeamRadius.pill),
            color = if (palette.isDark) palette.surfaceRaised else palette.surface.copy(alpha = 0.94f),
            contentColor = palette.text,
            tonalElevation = BeamElevation.floating,
            border = BorderStroke(BeamUi.borderHairline, palette.borderSoft)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
            ) {
                Icon(
                    imageVector = detailOcrMetaIcon(document.ocrStatus),
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(BeamUi.iconSm)
                )
                Text(
                    text = if (useCompactLabel) compactLabel else fullLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.text,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun String?.wordCountOrNull(): Int? =
    this
        ?.trim()
        ?.takeIf { it.isNotBlank() }
        ?.split(Regex("\\s+"))
        ?.size

private fun detailOcrPreviewCompactLabel(status: OcrStatus): Int = when (status) {
    OcrStatus.DONE -> R.string.detail_meta_text_detected
    OcrStatus.PENDING,
    OcrStatus.PROCESSING -> R.string.detail_meta_ocr_running
    OcrStatus.FAILED -> R.string.detail_meta_ocr_failed
    OcrStatus.NO_TEXT,
    OcrStatus.NONE -> R.string.detail_meta_no_text
}

private fun detailOcrPreviewColor(status: OcrStatus, palette: BeamPalette): Color = when (status) {
    OcrStatus.DONE -> palette.primary
    OcrStatus.PENDING,
    OcrStatus.PROCESSING -> palette.primary
    OcrStatus.FAILED -> palette.danger
    OcrStatus.NO_TEXT,
    OcrStatus.NONE -> palette.textSub
}

@Composable
private fun DetailDocumentControlPanel(
    document: DocumentDetailUiModel,
    isPreparingShare: Boolean,
    isPro: Boolean,
    onSharePress: () -> Unit,
    onShare: () -> Unit,
    onSign: () -> Unit,
    onReminder: () -> Unit,
    onApplySmartSuggestion: (String, String?, String?) -> Unit,
    onEditSmartSuggestion: () -> Unit,
    onIgnoreSmartSuggestion: () -> Unit
) {
    val palette = BeamColors.current
    val categoryLabel = document.categoryLabel
    val proposedFolderName = document.preferredFolderName
        ?: folderSuggestionName(
            FolderSuggestionPolicy.computeFolderSuggestion(
                categoryKey = document.category,
                confidence = FolderSuggestionConfidence.fromAnalysisConfidence(document.analysisConfidence)
            )
        )
    val analysisSummary = AnalysisSummaryUi.rememberSummary(document)
    val suggestionGate = AnalysisSummaryUi.buildSuggestionGate(
        ocrStatus = document.ocrStatus,
        confidence = document.analysisConfidence,
        hasAnalysisSummary = analysisSummary != null,
        suggestedName = document.suggestedName,
        currentName = document.displayName,
        hasCategoryLabel = categoryLabel != null
    )
    val smartSuggestionDecision = DetailSmartSuggestionPolicy.evaluate(
        suggestedName = document.suggestedName,
        displayName = document.displayName,
        folderId = document.folderId,
        proposedFolderName = proposedFolderName
    )
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
    ) {
        DetailMainActionRow(
            document = document,
            isPreparingShare = isPreparingShare,
            onSharePress = onSharePress,
            onShare = onShare,
            onSign = onSign,
            onReminder = onReminder
        )

        if (isPro && suggestionGate.showSmartSuggestion && smartSuggestionDecision.shouldShow) {
            DetailSmartSuggestionCard(
                document = document,
                proposedFolderName = proposedFolderName,
                decision = smartSuggestionDecision,
                onApply = {
                    val name = document.suggestedName
                        ?.takeIf { smartSuggestionDecision.hasActionableName }
                        ?: document.displayName
                    val actionableFolderName = proposedFolderName
                        ?.takeIf { smartSuggestionDecision.hasActionableFolder }
                    onApplySmartSuggestion(name, document.category, actionableFolderName)
                },
                onEdit = if (smartSuggestionDecision.hasActionableName) {
                    onEditSmartSuggestion
                } else {
                    null
                },
                onIgnore = onIgnoreSmartSuggestion
            )
        } else if (!isPro && categoryLabel != null && suggestionGate.showFreeHint) {
            DetailSmartHintCard(categoryLabel = stringResource(categoryLabel))
        }

        DetailMetadataStrip(document = document, palette = palette)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailMetadataStrip(
    document: DocumentDetailUiModel,
    palette: BeamPalette
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(BeamRadius.md),
        color = if (palette.isDark) palette.surfaceRaised else palette.surfaceMuted,
        contentColor = palette.text,
        border = BorderStroke(BeamUi.borderHairline, palette.borderSoft)
    ) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            DetailMetadataPill(
                icon = BeamIcons.Folder,
                label = stringResource(R.string.smart_folder),
                value = document.folderName ?: stringResource(R.string.no_folder),
                mutedValue = document.folderName == null,
                palette = palette
            )
            DetailMetadataPill(
                icon = BeamIcons.Document,
                label = stringResource(R.string.detail_meta_type),
                value = document.categoryLabel?.let { stringResource(it) }
                    ?: stringResource(R.string.category_other),
                palette = palette
            )
            DetailMetadataPill(
                icon = detailOcrMetaIcon(document.ocrStatus),
                label = stringResource(R.string.detail_meta_text),
                value = stringResource(detailOcrMetaValue(document.ocrStatus)),
                mutedValue = document.ocrStatus == OcrStatus.NONE || document.ocrStatus == OcrStatus.NO_TEXT,
                errorValue = document.ocrStatus == OcrStatus.FAILED,
                palette = palette
            )
        }
    }
}

@Composable
private fun DetailMetadataPill(
    icon: ImageVector,
    label: String,
    value: String,
    palette: BeamPalette,
    mutedValue: Boolean = false,
    errorValue: Boolean = false
) {
    val valueColor = when {
        errorValue -> palette.danger
        mutedValue -> palette.textMuted
        else -> palette.text
    }
    Surface(
        shape = RoundedCornerShape(BeamRadius.pill),
        color = if (palette.isDark) palette.surface else palette.surface,
        border = BorderStroke(BeamUi.borderHairline, palette.borderSoft)
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = BeamUi.minTouchTarget)
                .padding(horizontal = BeamUi.space12, vertical = BeamUi.space6),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space6)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (errorValue) palette.danger else palette.textSub,
                modifier = Modifier.size(BeamUi.iconSm)
            )
            Text(
                text = "$label:",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSub,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                color = valueColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun detailOcrMetaValue(status: OcrStatus): Int = when (status) {
    OcrStatus.DONE -> R.string.detail_meta_text_detected
    OcrStatus.PENDING,
    OcrStatus.PROCESSING -> R.string.detail_meta_ocr_running
    OcrStatus.FAILED -> R.string.detail_meta_ocr_failed
    OcrStatus.NO_TEXT -> R.string.detail_meta_no_text
    OcrStatus.NONE -> R.string.detail_meta_no_text
}

private fun detailOcrMetaIcon(status: OcrStatus): ImageVector = when (status) {
    OcrStatus.DONE -> BeamIcons.Success
    OcrStatus.PENDING,
    OcrStatus.PROCESSING -> BeamIcons.Processing
    OcrStatus.FAILED -> BeamIcons.Error
    OcrStatus.NO_TEXT,
    OcrStatus.NONE -> BeamIcons.Ocr
}

@Composable
private fun DetailMainActionRow(
    document: DocumentDetailUiModel,
    isPreparingShare: Boolean,
    onSharePress: () -> Unit,
    onShare: () -> Unit,
    onSign: () -> Unit,
    onReminder: () -> Unit
) {
    val palette = BeamColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                isTraversalGroup = true
                traversalIndex = DetailBottomRailTraversalIndex
            },
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = DetailBottomRailMaxWidth)
                .height(DetailBottomRailHeight),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DetailRailAction(
                icon = BeamIcons.Share,
                label = stringResource(R.string.share),
                onClick = onShare,
                onPress = onSharePress,
                isLoading = isPreparingShare,
                modifier = Modifier.weight(1f)
            )
            DetailRailAction(
                icon = BeamIcons.Signature,
                label = stringResource(R.string.sign_document_action_short),
                onClick = onSign,
                enabled = !document.isSignedCopy,
                modifier = Modifier.weight(1f)
            )
            DetailRailAction(
                icon = if (document.reminder == null) BeamIcons.Reminder else BeamIcons.Reminder,
                label = document.reminder?.formattedDueDate ?: stringResource(R.string.detail_action_remind),
                onClick = onReminder,
                active = document.reminder != null,
                emphasized = document.reminder != null,
                overdue = document.reminder?.status == DocumentDetailReminderStatus.Overdue,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun DetailRailAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = true,
    emphasized: Boolean = false,
    overdue: Boolean = false,
    isLoading: Boolean = false,
    onPress: (() -> Unit)? = null,
    enabled: Boolean = true
) {
    val palette = BeamColors.current
    val stateLayer = BeamStateLayer.current
    val actionEnabled = enabled && !isLoading
    val containerColor = when {
        overdue -> palette.overdueContainer
        emphasized -> stateLayer.selectedContainer
        else -> if (palette.isDark) palette.surfaceRaised else palette.surface
    }
    val iconColor = when {
        !actionEnabled -> stateLayer.disabledContent
        overdue -> palette.overdueContent
        active -> palette.primary
        else -> palette.text
    }
    val textColor = when {
        !actionEnabled -> stateLayer.disabledContent
        overdue -> palette.overdueContent
        active -> palette.text
        else -> palette.textMuted
    }
    val border = when {
        overdue -> BorderStroke(BeamUi.borderHairline, palette.overdueBorder)
        else -> null
    }

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxHeight()
            .then(
                if (onPress != null && actionEnabled) {
                    Modifier.pointerInput(onPress) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            onPress()
                        }
                    }
                } else {
                    Modifier
                }
            )
            .semantics(mergeDescendants = true) {
                contentDescription = label
                role = Role.Button
                if (!actionEnabled) {
                    disabled()
                }
        },
        enabled = actionEnabled,
        shape = RoundedCornerShape(BeamRadius.lg),
        color = containerColor,
        contentColor = textColor,
        border = border
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = BeamUi.space4, vertical = BeamUi.space8),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(DetailRailIconSize),
                    strokeWidth = BeamUi.borderThin * 2,
                    color = iconColor
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(DetailRailIconSize),
                    tint = iconColor
                )
            }
            Spacer(Modifier.size(BeamUi.space4))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = textColor,
                fontWeight = if (active || emphasized) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun DetailOverflowSheetContent(
    document: DocumentDetailUiModel,
    onMoveToFolder: () -> Unit,
    onDocumentInfo: () -> Unit,
    onChangeDocumentType: () -> Unit,
    onForgetCorrectionMemory: () -> Unit,
    onRename: () -> Unit,
    onOpenExternally: () -> Unit,
    onPrint: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = BeamUi.space16)
            .padding(bottom = BeamUi.space20)
    ) {
        DetailOverflowAction(
            icon = BeamIcons.Folder,
            label = stringResource(R.string.move_to_folder),
            onClick = onMoveToFolder
        )
        DetailOverflowAction(
            icon = BeamIcons.Info,
            label = stringResource(R.string.post_scan_action_document_info),
            onClick = onDocumentInfo
        )
        DetailOverflowAction(
            icon = BeamIcons.Document,
            label = stringResource(R.string.document_type_picker_action),
            onClick = onChangeDocumentType
        )
        if (document.hasCorrectionMemoryForIssuer) {
            DetailOverflowAction(
                icon = BeamIcons.Restore,
                label = stringResource(R.string.correction_memory_forget_issuer_action),
                onClick = onForgetCorrectionMemory
            )
        }
        DetailOverflowAction(
            icon = BeamIcons.Edit,
            label = stringResource(R.string.rename),
            onClick = onRename
        )
        DetailOverflowAction(
            icon = BeamIcons.External,
            label = stringResource(R.string.detail_action_open_externally),
            onClick = onOpenExternally
        )
        DetailOverflowAction(
            icon = BeamIcons.Print,
            label = stringResource(R.string.post_scan_action_print),
            onClick = onPrint
        )
        DetailOverflowAction(
            icon = if (document.isFavorite) BeamIcons.Favorite else BeamIcons.Favorite,
            label = stringResource(
                if (document.isFavorite) {
                    R.string.action_remove_from_favorites
                } else {
                    R.string.action_add_to_favorites
                }
            ),
            onClick = onToggleFavorite
        )
        HorizontalDivider(
            modifier = Modifier.padding(vertical = BeamUi.space8),
            color = BeamColors.current.borderSoft
        )
        DetailOverflowAction(
            icon = BeamIcons.Delete,
            label = stringResource(R.string.delete),
            onClick = onDelete,
            destructive = true
        )
    }
}

@Composable
private fun DetailOverflowAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    destructive: Boolean = false
) {
    BeamMenuRow(
        icon = icon,
        label = label,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth(),
        enabled = enabled,
        isDestructive = destructive
    )
}

@Composable
private fun DetailPageIndicator(
    visiblePage: Int,
    pageCount: Int,
    modifier: Modifier = Modifier
) {
    val safePageCount = pageCount.coerceAtLeast(1)
    val palette = BeamColors.current
    val displayPage = visiblePage.coerceIn(0, safePageCount - 1) + 1
    val accessibilityLabel = stringResource(
        R.string.pdf_viewer_page_indicator,
        displayPage,
        safePageCount
    )

    Surface(
        modifier = modifier
            .widthIn(max = DetailPageIndicatorMaxWidth)
            .clearAndSetSemantics {
                contentDescription = accessibilityLabel
                traversalIndex = DetailPageIndicatorTraversalIndex
            },
        shape = androidx.compose.foundation.shape.RoundedCornerShape(BeamRadius.pill),
        color = if (palette.isDark) palette.surfaceRaised else palette.surface,
        contentColor = palette.text,
        tonalElevation = BeamElevation.floating,
        border = BorderStroke(BeamUi.borderHairline, palette.borderSoft)
    ) {
        Text(
            text = "$displayPage / $safePageCount",
            modifier = Modifier.padding(
                horizontal = BeamUi.space12,
                vertical = BeamUi.space8
            ),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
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

private enum class DetailOcrPanelMode(
    val heightFraction: Float
) {
    Half(0.45f),
    Expanded(0.72f)
}

private val DetailPreviewPanelMinHeight = 324.dp
private val DetailOcrPanelMinHeight = 248.dp
private val DetailOcrPanelHandleHeight = 4.dp
private val DetailOcrPanelHandleWidth = 52.dp
private val DetailBottomRailHeight = 74.dp
private val DetailBottomRailMaxWidth = 520.dp
private val DetailOcrChipMaxWidth = 236.dp
private val DetailOcrChipCompactWidth = 300.dp
private val DetailPageIndicatorMaxWidth = 132.dp
private val DetailRailIconSize = BeamUi.iconMd
private const val DetailOcrChipCompactFontScale = 1.3f
private const val DetailOcrPanelDragThresholdPx = 72f

private const val DetailTopBarTraversalIndex = 0f
private const val DetailPageIndicatorTraversalIndex = 1.5f
private const val DetailBottomRailTraversalIndex = 2f
