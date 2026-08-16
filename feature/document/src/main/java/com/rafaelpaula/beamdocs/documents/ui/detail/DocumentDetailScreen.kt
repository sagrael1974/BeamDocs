package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentThumbnailHandoff
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailErrorContent
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailFileNotFoundContent
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailOpeningContent
import com.rafaelpaula.beamdocs.documents.ui.detail.components.FIRST_PAGE_INDEX
import com.rafaelpaula.beamdocs.documents.ui.detail.components.detailSigningBottomChromeHeight
import com.rafaelpaula.beamdocs.documents.ui.detail.components.documentWorkspaceTelemetry
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailSuccessContent
import com.rafaelpaula.beamdocs.documents.ui.detail.sheets.DocumentDetailOverlays
import com.rafaelpaula.beamdocs.documents.ui.viewer.DocumentViewerBackResult
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfViewerPageSlot
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfViewerUiState
import com.rafaelpaula.beamdocs.documents.ui.viewer.rememberDocumentViewerState
import com.rafaelpaula.beamdocs.signing.ui.LocalInPlaceSigningUi

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentDetailScreen(
    documentId: Long,
    uiState: DocumentDetailUiState,
    pdfViewerState: PdfViewerUiState,
    thumbnailHandoff: DocumentThumbnailHandoff? = null,
    folders: List<FolderItem>,
    isPreparingShare: Boolean,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    openReminderSheet: Boolean = false,
    onOpenReminderSheetConsumed: () -> Unit = {},
    startSigning: Boolean = false,
    onStartSigningConsumed: () -> Unit = {},
    detailChromeVisible: Boolean = true,
    onVisiblePageChanged: (Int, Int) -> Unit,
    onRequestPageScroll: (Int) -> Unit = {},
    onPageNeedsRender: (Int, Int) -> Unit,
    onRetryPage: (Int, Int) -> Unit,
    onPdfFirstPageRendered: () -> Unit = {},
    onPdfFirstPageStateReady: () -> Unit = {},
    onDetailSuccessComposed: () -> Unit = {},
    onPreviewPanelFirstDraw: (String) -> Unit = {},
    onOpeningControlPanelFirstDraw: () -> Unit = {},
    onControlPanelFirstDraw: () -> Unit = {},
    onShellPlaced: () -> Unit = {},
    onShellFirstDraw: () -> Unit = {},
    onPreviewArtifactShown: (String) -> Unit = {},
    onSharePress: () -> Unit,
    onNavigateBack: () -> Unit,
    // Terminal signing success. The host passes the new copy's id and whether signing was
    // armed from post-scan; the app layer routes (home vs. swap-to-copy) and confirms it.
    onSignedCopySaved: (newDocumentId: Long, cameFromPostScan: Boolean) -> Unit = { _, _ -> },
    onNavigateToSigningCapacityPaywall: () -> Unit = {},
    onAction: (DocumentDetailAction) -> Unit
) {
    // The dialogs and sheets that sit over the content. None of them is keyed on
    // the document id, so this holder is not either.
    val overlays = remember { DocumentDetailOverlayState() }
    // In-place signing state, keyed on the document: a new document must not
    // inherit an armed session.
    val signing = remember(documentId) { DocumentDetailSigningState() }
    // Signing lives in its own feature and is reached only through this contract, so
    // the document feature never depends on the signatures feature. Null means the
    // composition root did not install signing — the Sign affordance then stays off.
    val signingUi = LocalInPlaceSigningUi.current
    val successState = uiState as? DocumentDetailUiState.Success
    val doc = successState?.document
    val currentOcrText = doc?.extractedText?.takeIf { it.isNotBlank() }
    var retainedOcrText by remember(doc?.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(doc?.id, currentOcrText) {
        if (currentOcrText != null) {
            retainedOcrText = currentOcrText
        }
    }
    val ocrText = currentOcrText ?: retainedOcrText
    val palette = postScanPalette()
    val previewPdfState = doc?.let { document ->
        pdfViewerState.withDetailMetadataFallback(document)
    } ?: pdfViewerState
    val previewPdfStateWithHandoff = remember(previewPdfState, thumbnailHandoff?.thumbnailUri) {
        thumbnailHandoff
            ?.thumbnailUri
            ?.let { previewPdfState.copy(thumbnailUri = it) }
            ?: previewPdfState
    }
    val detailChromeAlpha by animateFloatAsState(
        targetValue = if (detailChromeVisible) 1f else 0f,
        animationSpec = tween(DetailChromeFadeMillis),
        label = "detailChromeVisibility"
    )

    LaunchedEffect(openReminderSheet, doc?.id) {
        if (openReminderSheet && doc != null) {
            overlays.showReminderSheet = true
            onOpenReminderSheetConsumed()
        }
    }
    SideEffect {
        if (doc != null) {
            onDetailSuccessComposed()
        }
    }
    LaunchedEffect(previewPdfStateWithHandoff.slots[FIRST_PAGE_INDEX]) {
        if (previewPdfStateWithHandoff.slots[FIRST_PAGE_INDEX] is PdfViewerPageSlot.Ready) {
            onPdfFirstPageStateReady()
        }
    }

    val viewerState = rememberDocumentViewerState()
    // Post-scan "Sign now" saves the document and lands here with signing armed, so
    // the app has one signing surface instead of a second screen after the save form.
    // Consume the request even when signing is not installed, otherwise it would
    // survive and fire on some later visit to this document.
    LaunchedEffect(startSigning, doc?.id) {
        if (!startSigning || doc == null) return@LaunchedEffect
        if (signingUi != null) {
            viewerState.collapseOcr()
            signing.signingCameFromPostScan = true
            signing.signingMode = true
        }
        onStartSigningConsumed()
    }
    val detailBackHandlerEnabled = !overlays.isAnyVisible && !signing.signingMode

    // While signing in place, hardware/predictive back exits signing mode and
    // returns to the normal detail view — not out of the document.
    BackHandler(enabled = signing.signingMode) { signing.signingMode = false }

    // Leaving signing mode always closes the source picker. Whether it *opens* is
    // decided where the session is hosted, once the session has loaded — opening it
    // here would flash it over a session that already carries a saved signature.
    LaunchedEffect(signing.signingMode) {
        if (!signing.signingMode) signing.showSignatureSources = false
    }

    DocumentDetailPredictiveBackHandler(
        enabled = detailBackHandlerEnabled,
        viewerState = viewerState,
        onNavigateBack = onNavigateBack
    )

    Scaffold(
        modifier = Modifier.documentWorkspaceTelemetry(
            onPlaced = onShellPlaced,
            onFirstDraw = {
                onShellFirstDraw()
                onPreviewArtifactShown(
                    previewArtifactName(previewPdfStateWithHandoff)
                )
            }
        ),
        containerColor = palette.bg,
        topBar = {
            CenterAlignedTopAppBar(
                modifier = Modifier
                    .alpha(detailChromeAlpha)
                    .then(
                        if (detailChromeVisible) {
                            Modifier.semantics {
                                isTraversalGroup = true
                                traversalIndex = DetailTopBarTraversalIndex
                            }
                        } else {
                            Modifier.clearAndSetSemantics { }
                        }
                    ),
                title = {
                    Text(
                        text = doc?.displayName ?: stringResource(R.string.detail_title),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleSmall
                    )
                },
                navigationIcon = {
                    IconButton(
                        enabled = detailChromeVisible,
                        onClick = {
                            if (signing.signingMode) {
                                signing.signingMode = false
                            } else {
                                when (viewerState.handleBack()) {
                                    DocumentViewerBackResult.OcrCollapsed -> Unit
                                    DocumentViewerBackResult.NavigateUp -> onAction(DocumentDetailAction.BackClick)
                                }
                            }
                        }
                    ) {
                        Icon(
                            BeamIcons.Back,
                            contentDescription = stringResource(R.string.cd_back_button)
                        )
                    }
                },
                actions = {
                    if (doc != null) {
                        IconButton(
                            enabled = detailChromeVisible,
                            onClick = { overlays.showOverflowSheet = true }
                        ) {
                            Icon(
                                BeamIcons.MoreVertical,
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
        // The bottom slot (OCR dock + action rail, or the signing action bar) lives
        // in scaffold content, not in `bottomBar`, so the Scaffold cannot offset the
        // snackbar for it. Reserve exactly that slot's height here, otherwise
        // "signed copy saved" lands on top of Share / Sign / Remind / More.
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(
                        bottom = detailSigningBottomChromeHeight(LocalDensity.current.fontScale)
                    )
            )
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (val state = uiState) {
                is DocumentDetailUiState.Loading -> DetailOpeningContent(
                    thumbnailUri = thumbnailHandoff?.thumbnailUri,
                    detailChromeAlpha = detailChromeAlpha,
                    onOpeningControlPanelFirstDraw = onOpeningControlPanelFirstDraw,
                    modifier = Modifier.fillMaxSize()
                )
                is DocumentDetailUiState.FileNotFound -> DetailFileNotFoundContent(
                    onDeleteOrphan = { onAction(DocumentDetailAction.DeleteOrphanClick) },
                    onBack = { onAction(DocumentDetailAction.BackClick) }
                )
                is DocumentDetailUiState.Error -> DetailErrorContent(message = state.message)
                is DocumentDetailUiState.Success -> DocumentDetailSuccessContent(
                    document = state.document,
                    previewPdfStateWithHandoff = previewPdfStateWithHandoff,
                    viewerState = viewerState,
                    signing = signing,
                    overlays = overlays,
                    ocrText = ocrText,
                    snackbarHostState = snackbarHostState,
                    isPreparingShare = isPreparingShare,
                    detailChromeVisible = detailChromeVisible,
                    detailChromeAlpha = detailChromeAlpha,
                    onVisiblePageChanged = onVisiblePageChanged,
                    onRequestPageScroll = onRequestPageScroll,
                    onPageNeedsRender = onPageNeedsRender,
                    onRetryPage = onRetryPage,
                    onPdfFirstPageRendered = onPdfFirstPageRendered,
                    onPreviewPanelFirstDraw = onPreviewPanelFirstDraw,
                    onControlPanelFirstDraw = onControlPanelFirstDraw,
                    onSharePress = onSharePress,
                    onSignedCopySaved = onSignedCopySaved,
                    onNavigateToSigningCapacityPaywall = onNavigateToSigningCapacityPaywall,
                    onAction = onAction
                )
            }
        }
    }

    DocumentDetailOverlays(
        successState = successState,
        folders = folders,
        overlays = overlays,
        onAction = onAction
    )
}

internal fun previewArtifactName(state: PdfViewerUiState): String =
    when {
        state.slots[FIRST_PAGE_INDEX] is PdfViewerPageSlot.Ready -> "pdf_page"
        state.thumbnailUri != null -> "thumbnail"
        state.viewerError != null -> "error"
        else -> "placeholder"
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

internal const val DetailChromeFadeMillis = 120
private val DetailSmartChipMaxWidth = 176.dp

private const val DetailTopBarTraversalIndex = 0f
