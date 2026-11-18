package com.rafaelpaula.beamdocs.documents.ui.postscan

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamSnackbarHost
import com.rafaelpaula.beamdocs.core.ui.debug.DebugTimelineLogger
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionSourceType
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailController
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSessionDiscardDialog
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.SessionButtonLabel
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanPreviewSurface
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceCallbacks

@Composable
fun PostScanReviewSessionRoute(
    sessionId: String,
    navigation: PostScanReviewNavigation,
    reviewController: DocumentDetailController,
    lifecycle: PostScanReviewLifecycle = PostScanReviewLifecycle(),
    onHandoffPreviewReady: (PostScanHandoffPreview) -> Unit = {},
    viewModel: PostScanReviewSessionViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var readyReported by remember(sessionId) { mutableStateOf(false) }
    // Held by the route, not by the effect that fills it: the finished review has to open on the
    // same page the curtain froze, and one of the two reading a different value is the whole
    // defect this handover is about.
    val handoffPreview = remember(sessionId) { mutableStateOf<PostScanHandoffPreview?>(null) }
    val reportReady = {
        if (!readyReported) {
            readyReported = true
            lifecycle.onReady()
        }
    }

    PostScanSessionEffects(
        sessionId = sessionId,
        uiState = uiState,
        viewModel = viewModel,
        readyReported = readyReported,
        reportReady = reportReady,
        handoffPreview = handoffPreview,
        onHandoffPreviewReady = onHandoffPreviewReady
    )
    PostScanSessionEvents(
        viewModel = viewModel,
        navigation = navigation,
        lifecycle = lifecycle,
        snackbarHostState = snackbarHostState
    )

    val finalizedDocumentId = uiState.session?.documentId
        ?.takeIf { uiState.mode == PostScanReviewSessionMode.Finalized }
    if (finalizedDocumentId != null) {
        PostScanReviewRoute(
            documentId = finalizedDocumentId,
            navigation = navigation.completingSession(viewModel),
            lifecycle = lifecycle.copy(
                onContentReady = {
                    DebugTimelineLogger.mark("postscan_session.final_review_content_ready")
                    lifecycle.onContentReady()
                },
                onReady = reportReady
            ),
            preSaveHeaderSeed = uiState.preSaveHeaderRecognition.toSeed(finalizedDocumentId),
            // The curtain's page, so the three parts of the handover agree: the frozen image, its
            // counter, and where the pager starts. Without a frozen page there is nothing to match,
            // and the page the user last looked at is still the right place to open.
            initialPreviewPage = handoffPreview.value?.pageIndex ?: uiState.preview.visiblePage,
            controller = reviewController
        )
        return
    }

    PostScanReviewSessionScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        previewCallbacks = remember(viewModel) {
            PdfWorkspaceCallbacks(
                onVisiblePageChanged = viewModel::onVisiblePageChanged,
                onPageNeedsRender = viewModel::onPageNeedsRender,
                onRetryPage = viewModel::retryPreviewPage
            )
        },
        onBack = navigation.onNavigateBack,
        onRetryFinalize = viewModel::retryFinalization,
        onDiscard = viewModel::discardSession
    )
}

/**
 * Leaving the finished review has to close the session first, so every
 * destination the review can reach is wrapped once, here, rather than at each
 * call site.
 */
private fun PostScanReviewNavigation.completingSession(
    viewModel: PostScanReviewSessionViewModel
) = PostScanReviewNavigation(
    onNavigateBack = onNavigateBack,
    onNavigateToDocuments = { viewModel.completeFinalizedReview(onNavigateToDocuments) },
    onNavigateToPaywall = { source ->
        viewModel.completeFinalizedReview { onNavigateToPaywall(source) }
    }
)

/**
 * Loading and the two readiness reports. The session surface is only exposed for
 * navigation once it has something to say - an error or a failed finalization -
 * so a session that finalizes normally hands its readiness to the real review.
 */
@Composable
private fun PostScanSessionEffects(
    sessionId: String,
    uiState: PostScanReviewSessionUiState,
    viewModel: PostScanReviewSessionViewModel,
    readyReported: Boolean,
    reportReady: () -> Unit,
    handoffPreview: MutableState<PostScanHandoffPreview?>,
    onHandoffPreviewReady: (PostScanHandoffPreview) -> Unit
) {
    LaunchedEffect(sessionId) {
        DebugTimelineLogger.mark("postscan_session.enter")
        viewModel.loadSession(sessionId)
        withFrameNanos { }
        DebugTimelineLogger.mark("postscan_session.first_frame")
    }

    LaunchedEffect(sessionId, uiState.mode, uiState.preview, uiState.error) {
        if (!readyReported && uiState.canExposeSessionSurfaceForNavigation()) {
            withFrameNanos { }
            DebugTimelineLogger.mark(
                "postscan_session.ready",
                "mode" to uiState.mode.name,
                "hasError" to (uiState.error != null)
            )
            reportReady()
        }
    }

    // Every settled page, not only the first one. A multi-page preview changes which page the
    // user is looking at, and a snapshot taken once would freeze a page they have since left.
    LaunchedEffect(sessionId, uiState.preview, uiState.session?.pageCount, uiState.mode) {
        if (uiState.mode == PostScanReviewSessionMode.FinalizeFailed) return@LaunchedEffect
        val snapshot = uiState.handoffPreview() ?: return@LaunchedEffect
        if (snapshot == handoffPreview.value) return@LaunchedEffect
        handoffPreview.value = snapshot
        DebugTimelineLogger.mark(
            "postscan_session.handoff_preview_ready",
            "mode" to uiState.mode.name,
            "page" to snapshot.pageIndex
        )
        onHandoffPreviewReady(snapshot)
    }

    LaunchedEffect(uiState.mode, uiState.error) {
        DebugTimelineLogger.mark(
            "postscan_session.ui_state",
            "mode" to uiState.mode.name,
            "hasError" to (uiState.error != null)
        )
    }
}

@Composable
private fun PostScanSessionEvents(
    viewModel: PostScanReviewSessionViewModel,
    navigation: PostScanReviewNavigation,
    lifecycle: PostScanReviewLifecycle,
    snackbarHostState: SnackbarHostState
) {
    val resources by rememberUpdatedState(LocalResources.current)
    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is PostScanReviewSessionEvent.Finalized -> Unit
                PostScanReviewSessionEvent.Discarded -> {
                    lifecycle.onFinished(null)
                    navigation.onNavigateToDocuments()
                }
                PostScanReviewSessionEvent.DiscardFailed ->
                    snackbarHostState.showSnackbar(
                        resources.getString(R.string.error_delete_failed)
                    )
                PostScanReviewSessionEvent.CleanupFailed ->
                    snackbarHostState.showSnackbar(
                        resources.getString(R.string.error_save_changes_failed)
                    )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PostScanReviewSessionScreen(
    uiState: PostScanReviewSessionUiState,
    snackbarHostState: SnackbarHostState,
    previewCallbacks: PdfWorkspaceCallbacks,
    onBack: () -> Unit,
    onRetryFinalize: () -> Unit,
    onDiscard: () -> Unit
) {
    var showDiscardDialog by remember(uiState.session?.sessionId) { mutableStateOf(false) }
    BackHandler(enabled = uiState.mode.requiresDiscardConfirmation()) {
        showDiscardDialog = true
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { BeamSnackbarHost(snackbarHostState) },
        topBar = {
            PostScanSessionTopBar(
                // Only a session that already failed can be left without a
                // decision; otherwise back has to ask, because leaving discards.
                onBack = { if (uiState.error != null) onBack() else showDiscardDialog = true }
            )
        }
    ) { padding ->
        PostScanSessionBody(
            uiState = uiState,
            padding = padding,
            previewCallbacks = previewCallbacks,
            onRetryFinalize = onRetryFinalize,
            onRequestDiscard = { showDiscardDialog = true }
        )
    }

    if (showDiscardDialog) {
        PostScanSessionDiscardDialog(
            isImport = uiState.session?.sourceType == PendingScanSessionSourceType.IMPORT,
            isDiscarding = uiState.isDiscarding,
            onDismiss = { showDiscardDialog = false },
            onConfirm = {
                showDiscardDialog = false
                onDiscard()
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PostScanSessionTopBar(onBack: () -> Unit) {
    TopAppBar(
        title = { Text(stringResource(R.string.post_scan_review_short_title)) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = BeamIcons.Back,
                    contentDescription = stringResource(R.string.cd_back_button)
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            navigationIconContentColor = MaterialTheme.colorScheme.onSurface
        )
    )
}

@Composable
private fun PostScanSessionBody(
    uiState: PostScanReviewSessionUiState,
    padding: PaddingValues,
    previewCallbacks: PdfWorkspaceCallbacks,
    onRetryFinalize: () -> Unit,
    onRequestDiscard: () -> Unit
) {
    // The same screen padding the finished review uses. A second hard-coded value here made the
    // preview a different width on the two halves of one flow.
    BeamAdaptiveContent { metrics ->
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = metrics.screenPaddingHorizontal, vertical = BeamUi.space8),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
    ) {
        PostScanPreviewSurface(
            preview = uiState.preview,
            callbacks = previewCallbacks
        )

        val session = uiState.session
        Text(
            text = when {
                uiState.error != null -> stringResource(R.string.error_file_missing)
                session != null -> session.displayName
                else -> stringResource(R.string.loading)
            },
            style = MaterialTheme.typography.titleMedium,
            color = if (uiState.error != null) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            fontWeight = FontWeight.SemiBold
        )

        if (uiState.mode.showsReviewContent()) {
            Text(
                text = stringResource(R.string.post_scan_preview_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (uiState.mode == PostScanReviewSessionMode.FinalizeFailed) {
            Button(
                onClick = onRetryFinalize,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = BeamUi.minTouchTarget)
            ) {
                SessionButtonLabel(stringResource(R.string.retry))
            }
        }

        // Save stays present but disabled: the document it would save does not
        // exist until the session finalizes.
        Button(
            onClick = {},
            enabled = false,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = BeamUi.minTouchTarget)
        ) {
            SessionButtonLabel(stringResource(R.string.post_scan_save))
        }
        OutlinedButton(
            onClick = onRequestDiscard,
            enabled = !uiState.isDiscarding,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = BeamUi.minTouchTarget)
        ) {
            SessionButtonLabel(stringResource(R.string.post_scan_action_discard))
        }
    }
    }
}

private fun PostScanReviewSessionMode.requiresDiscardConfirmation(): Boolean =
    this == PostScanReviewSessionMode.ReadyForReview ||
        this == PostScanReviewSessionMode.Finalizing ||
        this == PostScanReviewSessionMode.FinalizeFailed

internal fun PostScanReviewSessionUiState.canExposeSessionSurfaceForNavigation(): Boolean =
    error != null ||
        mode == PostScanReviewSessionMode.FinalizeFailed
