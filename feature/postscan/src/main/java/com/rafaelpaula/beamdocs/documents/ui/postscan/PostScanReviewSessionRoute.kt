package com.rafaelpaula.beamdocs.documents.ui.postscan

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.debug.DebugTimelineLogger
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionSourceType
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailController
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanPreviewPageNumber

@Composable
fun PostScanReviewSessionRoute(
    sessionId: String,
    onNavigateBack: () -> Unit,
    onNavigateToDocuments: () -> Unit,
    onNavigateToPaywall: (String) -> Unit,
    onNavigateToSignDocument: (Long) -> Unit,
    onHandoffPreviewReady: (bitmap: android.graphics.Bitmap, pageCount: Int) -> Unit = { _, _ -> },
    onFinalReviewContentReady: () -> Unit = {},
    onReady: () -> Unit = {},
    onReviewExitStarted: () -> Unit = {},
    onReviewExitCancelled: () -> Unit = {},
    onReviewFinished: (sourceType: String?) -> Unit = {},
    reviewController: DocumentDetailController,
    viewModel: PostScanReviewSessionViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var readyReported by remember(sessionId) { mutableStateOf(false) }
    var handoffPreviewReported by remember(sessionId) { mutableStateOf(false) }
    val reportReady = {
        if (!readyReported) {
            readyReported = true
            onReady()
        }
    }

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

    LaunchedEffect(sessionId, uiState.preview, uiState.session?.pageCount, uiState.mode) {
        if (handoffPreviewReported) return@LaunchedEffect
        val preview = uiState.preview as? PostScanReviewSessionPreview.Ready ?: return@LaunchedEffect
        val bitmap = preview.bitmap ?: return@LaunchedEffect
        if (uiState.mode == PostScanReviewSessionMode.FinalizeFailed) return@LaunchedEffect
        handoffPreviewReported = true
        DebugTimelineLogger.mark(
            "postscan_session.handoff_preview_ready",
            "mode" to uiState.mode.name
        )
        onHandoffPreviewReady(bitmap, uiState.session?.pageCount ?: 1)
    }

    LaunchedEffect(uiState.mode, uiState.error) {
        DebugTimelineLogger.mark(
            "postscan_session.ui_state",
            "mode" to uiState.mode.name,
            "hasError" to (uiState.error != null)
        )
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is PostScanReviewSessionEvent.Finalized -> Unit
                PostScanReviewSessionEvent.Discarded -> {
                    onReviewFinished(null)
                    onNavigateToDocuments()
                }
                PostScanReviewSessionEvent.DiscardFailed ->
                    snackbarHostState.showSnackbar(context.getString(R.string.error_delete_failed))
                PostScanReviewSessionEvent.CleanupFailed ->
                    snackbarHostState.showSnackbar(context.getString(R.string.error_save_changes_failed))
            }
        }
    }

    val finalizedDocumentId = uiState.session?.documentId
        ?.takeIf { uiState.mode == PostScanReviewSessionMode.Finalized }
    if (finalizedDocumentId != null) {
        PostScanReviewRoute(
            documentId = finalizedDocumentId,
            navigation = PostScanReviewNavigation(
                onNavigateBack = onNavigateBack,
                onNavigateToDocuments = {
                    viewModel.completeFinalizedReview(onNavigateToDocuments)
                },
                onNavigateToPaywall = { source ->
                    viewModel.completeFinalizedReview {
                        onNavigateToPaywall(source)
                    }
                },
                onNavigateToSignDocument = { documentId ->
                    viewModel.completeFinalizedReview {
                        onNavigateToSignDocument(documentId)
                    }
                }
            ),
            lifecycle = PostScanReviewLifecycle(
                onContentReady = {
                    DebugTimelineLogger.mark("postscan_session.final_review_content_ready")
                    onFinalReviewContentReady()
                },
                onReady = reportReady,
                onExitStarted = onReviewExitStarted,
                onExitCancelled = onReviewExitCancelled,
                onFinished = onReviewFinished
            ),
            preSaveHeaderSeed = uiState.preSaveHeaderRecognition.toSeed(finalizedDocumentId),
            controller = reviewController
        )
        return
    }

    PostScanReviewSessionScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onBack = onNavigateBack,
        onRetryFinalize = viewModel::retryFinalization,
        onDiscard = viewModel::discardSession
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PostScanReviewSessionScreen(
    uiState: PostScanReviewSessionUiState,
    snackbarHostState: SnackbarHostState,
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
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.post_scan_review_short_title)) },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (uiState.error != null) onBack() else showDiscardDialog = true
                        }
                    ) {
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
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = BeamUi.space24, vertical = BeamUi.space8),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
        ) {
            SessionPreviewCard(
                preview = uiState.preview,
                pageCount = uiState.session?.pageCount ?: 1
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

            DisabledSessionActions()

            if (uiState.mode == PostScanReviewSessionMode.FinalizeFailed) {
                Button(
                    onClick = onRetryFinalize,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = BeamUi.minTouchTarget)
                ) {
                    Text(
                        text = stringResource(R.string.retry),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Button(
                onClick = {},
                enabled = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = BeamUi.minTouchTarget)
            ) {
                Text(
                    text = stringResource(R.string.post_scan_save),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
            OutlinedButton(
                onClick = { showDiscardDialog = true },
                enabled = !uiState.isDiscarding,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = BeamUi.minTouchTarget)
            ) {
                Text(
                    text = stringResource(R.string.post_scan_action_discard),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }

    if (showDiscardDialog) {
        val isImport = uiState.session?.sourceType == PendingScanSessionSourceType.IMPORT
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = {
                Text(
                    text = stringResource(
                        if (isImport) R.string.post_scan_discard_import_title else R.string.post_scan_discard_title
                    )
                )
            },
            text = {
                Text(
                    text = stringResource(
                        if (isImport) R.string.post_scan_discard_import_body else R.string.post_scan_discard_body
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        onDiscard()
                    },
                    enabled = !uiState.isDiscarding
                ) {
                    Text(
                        text = stringResource(
                            if (isImport) {
                                R.string.post_scan_discard_import_confirm
                            } else {
                                R.string.post_scan_discard_confirm
                            }
                        )
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            }
        )
    }
}

private fun PostScanReviewSessionMode.requiresDiscardConfirmation(): Boolean =
    this == PostScanReviewSessionMode.ReadyForReview ||
        this == PostScanReviewSessionMode.Finalizing ||
        this == PostScanReviewSessionMode.FinalizeFailed

internal fun PostScanReviewSessionUiState.canExposeSessionSurfaceForNavigation(): Boolean =
    error != null ||
        mode == PostScanReviewSessionMode.FinalizeFailed

@Composable
private fun SessionPreviewCard(
    preview: PostScanReviewSessionPreview,
    pageCount: Int
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(BeamUi.Preview.postScanHeight)
            .clip(RoundedCornerShape(BeamRadius.lg))
            .background(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(BeamRadius.lg)
            ),
        contentAlignment = Alignment.Center
    ) {
        when (preview) {
            PostScanReviewSessionPreview.Empty,
            PostScanReviewSessionPreview.Loading -> CircularProgressIndicator(
                modifier = Modifier.size(BeamUi.iconLg)
            )
            is PostScanReviewSessionPreview.Error -> Icon(
                imageVector = BeamIcons.PdfDocument,
                contentDescription = null,
                modifier = Modifier.size(BeamUi.space48),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            is PostScanReviewSessionPreview.Ready -> {
                if (preview.bitmap != null) {
                    Image(
                        bitmap = preview.bitmap.asImageBitmap(),
                        contentDescription = stringResource(R.string.cd_document_thumbnail),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = BeamIcons.PdfDocument,
                        contentDescription = null,
                        modifier = Modifier.size(BeamUi.space48),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        val safePageCount = pageCount.coerceAtLeast(1)
        val pageLabel = stringResource(
            R.string.pdf_viewer_page_indicator,
            PostScanPreviewPageNumber,
            safePageCount
        )
        val pageAccessibilityLabel = stringResource(
            R.string.pdf_viewer_page_indicator_a11y,
            PostScanPreviewPageNumber,
            safePageCount
        )
        Surface(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(BeamUi.space8)
                .clearAndSetSemantics { contentDescription = pageAccessibilityLabel },
            shape = RoundedCornerShape(BeamRadius.pill),
            color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.82f)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = BeamUi.space12, vertical = BeamUi.space4),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = BeamIcons.Search,
                    contentDescription = null,
                    modifier = Modifier.size(BeamUi.iconSm),
                    tint = MaterialTheme.colorScheme.inverseOnSurface
                )
                Spacer(Modifier.width(BeamUi.space4))
                Text(
                    text = pageLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DisabledSessionActions() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            DisabledActionButton(
                label = stringResource(R.string.post_scan_action_share),
                icon = { Icon(BeamIcons.Share, contentDescription = null) },
                modifier = Modifier.weight(1f)
            )
            DisabledActionButton(
                label = stringResource(R.string.post_scan_action_print),
                icon = { Icon(BeamIcons.Print, contentDescription = null) },
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            DisabledActionButton(
                label = stringResource(R.string.save_sign_later),
                icon = { Icon(BeamIcons.Signature, contentDescription = null) },
                modifier = Modifier.weight(1f)
            )
            DisabledActionButton(
                label = stringResource(R.string.post_scan_action_document_info),
                icon = { Icon(BeamIcons.PdfDocument, contentDescription = null) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun DisabledActionButton(
    label: String,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = {},
        enabled = false,
        modifier = modifier.heightIn(min = BeamUi.minTouchTarget)
    ) {
        icon()
        Spacer(Modifier.width(BeamUi.space8))
        Text(
            text = label,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}
