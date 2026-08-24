package com.rafaelpaula.beamdocs.documents.ui.postscan

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.debug.DebugTimelineLogger
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailController
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailEvent
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.contract.PreSaveHeaderRecognitionSeed
import com.rafaelpaula.beamdocs.documents.ui.contract.handleOpen
import com.rafaelpaula.beamdocs.documents.ui.contract.handlePrint
import com.rafaelpaula.beamdocs.documents.ui.contract.handleShare
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette
import com.rafaelpaula.beamdocs.documents.ui.contract.rememberShareManager
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderNotificationHost
import com.rafaelpaula.beamdocs.documents.ui.contract.onSaveRequested
import com.rafaelpaula.beamdocs.documents.ui.contract.showReminderSavedSnackbar
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.ErrorContent
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.LoadingContent
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanReviewSnackbarHost
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanReviewTopBar
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanReviewTopBarTitle
import com.rafaelpaula.beamdocs.documents.ui.postscan.content.PostScanReviewContent
import com.rafaelpaula.beamdocs.documents.ui.postscan.content.PostScanReviewSheetStates
import com.rafaelpaula.beamdocs.documents.ui.postscan.content.rememberPostScanReviewSheetStates

private fun DocumentDetailUiState.timelineName(): String = when (this) {
    DocumentDetailUiState.Loading -> "Loading"
    is DocumentDetailUiState.Success -> "Success"
    is DocumentDetailUiState.Error -> "Error"
    is DocumentDetailUiState.FileNotFound -> "FileNotFound"
}

@Composable
fun PostScanReviewRoute(
    documentId: Long,
    navigation: PostScanReviewNavigation,
    controller: DocumentDetailController,
    reminderNotificationHost: ReminderNotificationHost,
    lifecycle: PostScanReviewLifecycle = PostScanReviewLifecycle(),
    preSaveHeaderSeed: PreSaveHeaderRecognitionSeed? = null,
    previewViewModel: PostScanPreviewViewModel = hiltViewModel()
) {
    val uiState by controller.uiState.collectAsStateWithLifecycle()
    val preSaveHeaderRecognition by controller.preSaveHeaderRecognition
        .collectAsStateWithLifecycle()
    val folders by controller.folders.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val reviewDocument = (uiState as? DocumentDetailUiState.Success)?.document
    val progress = rememberPostScanReviewProgress(documentId, reviewDocument?.id)
    val isPending = reviewDocument?.isPending == true

    PostScanReviewSessionEffects(
        documentId = documentId,
        uiState = uiState,
        reviewDocument = reviewDocument,
        preSaveHeaderSeed = preSaveHeaderSeed,
        controller = controller,
        lifecycle = lifecycle,
        progress = progress
    )
    PostScanReviewEvents(
        controller = controller,
        sourceType = reviewDocument?.sourceType,
        navigation = navigation,
        lifecycle = lifecycle,
        progress = progress,
        snackbarHostState = snackbarHostState,
        reminderNotificationHost = reminderNotificationHost
    )

    BackHandler(enabled = isPending) { progress.showExitDiscardDialog = true }

    PostScanReviewScreen(
        state = PostScanReviewScreenState(
            uiState = uiState,
            isSaving = progress.isBusy,
            folders = folders,
            preSaveHeaderRecognition = preSaveHeaderRecognition,
            createdFolderId = progress.createdFolderId,
            showDiscardDialog = progress.showExitDiscardDialog
        ),
        actions = rememberPostScanReviewActions(
            controller = controller,
            lifecycle = lifecycle,
            progress = progress,
            isPending = isPending,
            reminderNotificationHost = reminderNotificationHost
        ),
        snackbarHostState = snackbarHostState,
        previewViewModel = previewViewModel
    )
}

/**
 * Loading, pre-save recognition and the readiness marks the host waits for. The
 * marks are deliberately skipped while the review is saving or leaving: the
 * states seen then belong to the exit, not to the review.
 */
@Composable
private fun PostScanReviewSessionEffects(
    documentId: Long,
    uiState: DocumentDetailUiState,
    reviewDocument: DocumentDetailUiModel?,
    preSaveHeaderSeed: PreSaveHeaderRecognitionSeed?,
    controller: DocumentDetailController,
    lifecycle: PostScanReviewLifecycle,
    progress: PostScanReviewProgress
) {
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

    LaunchedEffect(documentId) {
        DebugTimelineLogger.mark("postscan.enter")
        withFrameNanos { }
        DebugTimelineLogger.mark("postscan.first_frame")
    }

    LaunchedEffect(documentId) {
        DebugTimelineLogger.mark("postscan.load_document")
        controller.loadDocument(documentId)
    }

    LaunchedEffect(documentId, uiState, progress.isSaving, progress.isLeaving, progress.isCreatingFolder) {
        if (progress.isBusy) return@LaunchedEffect
        DebugTimelineLogger.mark("postscan.ui_state", "state" to uiState.timelineName())
        val isTerminalError = when (uiState) {
            is DocumentDetailUiState.FileNotFound,
            is DocumentDetailUiState.Error -> true
            is DocumentDetailUiState.Loading,
            is DocumentDetailUiState.Success -> false
        }
        if (isTerminalError) {
            withFrameNanos { }
            lifecycle.onReady()
        }
        if (uiState is DocumentDetailUiState.Success) {
            withFrameNanos { }
            DebugTimelineLogger.mark("postscan.content_ready")
            lifecycle.onContentReady()
        }
    }
}

/** Every controller event the review reacts to, including the two exits. */
@Composable
private fun PostScanReviewEvents(
    controller: DocumentDetailController,
    sourceType: String?,
    navigation: PostScanReviewNavigation,
    lifecycle: PostScanReviewLifecycle,
    progress: PostScanReviewProgress,
    snackbarHostState: SnackbarHostState,
    reminderNotificationHost: ReminderNotificationHost
) {
    val context = LocalContext.current
    val shareManager = rememberShareManager(context)
    // The collector is started once, so the source type has to be read through
    // an updated state - the value captured at subscription is already stale by
    // the time the save event arrives.
    val currentSourceType by rememberUpdatedState(sourceType)
    LaunchedEffect(Unit) {
        controller.events.collect { event ->
            when (event) {
                is DocumentDetailEvent.NavigateBack -> {
                    DebugTimelineLogger.mark("postscan.event.navigate_back")
                    progress.cancelExit()
                    navigation.onNavigateBack()
                }
                is DocumentDetailEvent.PostScanReviewSaved -> {
                    DebugTimelineLogger.mark("postscan.event.saved")
                    progress.startLeaving()
                    lifecycle.onFinished(currentSourceType)
                    navigation.onNavigateToDocuments()
                }
                is DocumentDetailEvent.PostScanReviewDiscarded -> {
                    DebugTimelineLogger.mark("postscan.event.discarded")
                    progress.startLeaving()
                    lifecycle.onFinished(null)
                    navigation.onNavigateToDocuments()
                }
                is DocumentDetailEvent.ShareDocument -> handleShare(
                    context,
                    event.uiModel,
                    controller,
                    shareManager,
                    awaitPrepared = false
                )
                is DocumentDetailEvent.OpenDocument ->
                    handleOpen(context, event.uiModel, controller, shareManager)
                is DocumentDetailEvent.PrintDocument ->
                    handlePrint(context, event.uiModel, controller, shareManager)
                is DocumentDetailEvent.NavigateToSignDocument -> {
                    DebugTimelineLogger.mark("postscan.event.navigate_sign")
                    progress.isSaving = false
                    navigation.onNavigateToSignDocument(event.documentId)
                }
                is DocumentDetailEvent.NavigateToPaywall -> {
                    DebugTimelineLogger.mark("postscan.event.navigate_paywall")
                    progress.isSaving = false
                    navigation.onNavigateToPaywall(event.source)
                }
                is DocumentDetailEvent.ShowError -> {
                    progress.finishFolderCreation()
                    progress.cancelExit()
                    lifecycle.onExitCancelled()
                    val result = snackbarHostState.showSnackbar(
                        context.getString(event.messageRes)
                    )
                    if (result == SnackbarResult.Dismissed) Unit
                }
                is DocumentDetailEvent.FolderCreated ->
                    progress.createdFolderId = event.folderId
                is DocumentDetailEvent.ReminderSaved -> showReminderSavedSnackbar(
                    context = context,
                    snackbarHostState = snackbarHostState,
                    notification = event.notification,
                    host = reminderNotificationHost
                )
                else -> Unit
            }
        }
    }
}

/**
 * Binds the review to the controller. Save and discard are guarded here rather
 * than in the body: both are one-way, so a second tap must not reach the
 * controller while the first is still running.
 */
@Composable
private fun rememberPostScanReviewActions(
    controller: DocumentDetailController,
    lifecycle: PostScanReviewLifecycle,
    progress: PostScanReviewProgress,
    isPending: Boolean,
    reminderNotificationHost: ReminderNotificationHost
): PostScanReviewActions {
    return remember(controller, lifecycle, progress, isPending, reminderNotificationHost) {
        PostScanReviewActions(
            onBack = {
                if (isPending) {
                    progress.showExitDiscardDialog = true
                } else {
                    controller.onAction(DocumentDetailAction.BackClick)
                }
            },
            onRetryOcr = { controller.onAction(DocumentDetailAction.RetryOcr) },
            onShare = { controller.onAction(DocumentDetailAction.ShareClick) },
            onPrint = { controller.onAction(DocumentDetailAction.PrintClick) },
            onDiscard = {
                if (!progress.isBusy) {
                    progress.startLeaving()
                    lifecycle.onExitStarted()
                    controller.onAction(DocumentDetailAction.DiscardPostScanReview)
                }
            },
            onSave = { request ->
                if (!progress.isBusy) {
                    progress.isSaving = true
                    if (!request.signNow) {
                        lifecycle.onExitStarted()
                    }
                    controller.onAction(request.toAction())
                }
            },
            onCreateFolder = { name ->
                if (!progress.isBusy) {
                    progress.isCreatingFolder = true
                    controller.onAction(DocumentDetailAction.CreateFolder(name))
                }
            },
            onFolderCreatedConsumed = {
                progress.createdFolderId = null
                progress.finishFolderCreation()
            },
            onIgnoreSmartSuggestion = { proposedFolderName, suggestedName ->
                controller.onAction(
                    DocumentDetailAction.IgnoreSmartSuggestion(
                        proposedFolderName = proposedFolderName,
                        suggestedName = suggestedName
                    )
                )
            },
            onSaveReminder = { draft ->
                reminderNotificationHost.onSaveRequested(draft.reminderOption) { notification ->
                    controller.onAction(
                        DocumentDetailAction.AddDocumentReminder(
                            existingReminderId = draft.existingReminderId,
                            title = draft.title,
                            dueDate = draft.dueDate,
                            reminderTime = draft.reminderTime,
                            reminderOption = draft.reminderOption,
                            source = draft.source,
                            notification = notification
                        )
                    )
                }
            },
            onDeleteReminder = { reminderId ->
                controller.onAction(DocumentDetailAction.DeleteDocumentReminder(reminderId))
            },
            onRequestDiscardConfirmation = { progress.showExitDiscardDialog = true },
            onDismissDiscardConfirmation = { progress.showExitDiscardDialog = false },
            onReady = lifecycle.onReady
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PostScanReviewScreen(
    state: PostScanReviewScreenState,
    actions: PostScanReviewActions,
    snackbarHostState: SnackbarHostState,
    previewViewModel: PostScanPreviewViewModel
) {
    val palette = postScanPalette()
    val sheets: PostScanReviewSheetStates = rememberPostScanReviewSheetStates()
    val document = (state.uiState as? DocumentDetailUiState.Success)?.document
    Scaffold(
        containerColor = palette.bg,
        topBar = {
            PostScanReviewTopBar(
                recognizedName = postScanReviewTopBarTitle(
                    fullOcrSuggestedName = document?.suggestedName,
                    preSaveHeaderSuggestedName = state.preSaveHeaderRecognition
                        .result
                        ?.safeSuggestedName
                ),
                showActions = document != null,
                onBack = actions.onBack,
                onAddReminder = {
                    sheets.openReminderSheet(null, DocumentReminderSource.MANUAL)
                },
                onPrint = actions.onPrint,
                onDocumentInfo = { sheets.showDetailsSheet = true },
                onDiscard = actions.onRequestDiscardConfirmation
            )
        },
        snackbarHost = {
            PostScanReviewSnackbarHost(
                hostState = snackbarHostState,
                reserveBottomBar = state.uiState is DocumentDetailUiState.Success
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (val current = state.uiState) {
                is DocumentDetailUiState.Loading -> LoadingContent()
                is DocumentDetailUiState.FileNotFound -> if (state.isSaving) {
                    LoadingContent()
                } else {
                    ErrorContent(stringResource(R.string.error_file_missing))
                }
                is DocumentDetailUiState.Error -> if (state.isSaving) {
                    LoadingContent()
                } else {
                    ErrorContent(current.message)
                }
                is DocumentDetailUiState.Success -> PostScanReviewContent(
                    document = current.document,
                    state = state,
                    actions = actions,
                    sheets = sheets,
                    previewViewModel = previewViewModel
                )
            }
        }
    }
}
