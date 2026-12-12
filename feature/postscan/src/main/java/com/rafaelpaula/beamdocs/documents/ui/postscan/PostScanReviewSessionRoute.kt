package com.rafaelpaula.beamdocs.documents.ui.postscan

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalResources
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.debug.DebugTimelineLogger
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailController
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceCallbacks
import kotlinx.coroutines.flow.Flow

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
        events = viewModel.events,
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

/**
 * The session's one-off events. Internal and fed the event flow (not the ViewModel) so a hosted
 * test drives the same handler: a failed discard or cleanup only shows its message, it never
 * navigates.
 */
@Composable
internal fun PostScanSessionEvents(
    events: Flow<PostScanReviewSessionEvent>,
    navigation: PostScanReviewNavigation,
    lifecycle: PostScanReviewLifecycle,
    snackbarHostState: SnackbarHostState
) {
    val resources by rememberUpdatedState(LocalResources.current)
    LaunchedEffect(Unit) {
        events.collect { event ->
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

internal fun PostScanReviewSessionUiState.canExposeSessionSurfaceForNavigation(): Boolean =
    error != null ||
        mode == PostScanReviewSessionMode.FinalizeFailed
