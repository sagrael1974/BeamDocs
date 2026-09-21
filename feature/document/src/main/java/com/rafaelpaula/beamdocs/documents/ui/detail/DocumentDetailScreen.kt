package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderNotificationHost
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailErrorContent
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailFileNotFoundContent
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailOpeningContent
import com.rafaelpaula.beamdocs.documents.ui.detail.components.FIRST_PAGE_INDEX
import com.rafaelpaula.beamdocs.documents.ui.detail.components.documentWorkspaceTelemetry
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailContentActions
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailContentCallbacks
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailContentHolders
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailContentState
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailSuccessContent
import com.rafaelpaula.beamdocs.documents.ui.detail.sheets.DocumentDetailOverlays
import com.rafaelpaula.beamdocs.documents.ui.viewer.DocumentViewerBackResult
import com.rafaelpaula.beamdocs.documents.ui.viewer.DocumentViewerState
import com.rafaelpaula.beamdocs.documents.ui.viewer.rememberDocumentViewerState
import com.rafaelpaula.beamdocs.signing.ui.LocalInPlaceSigningUi
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerPageSlot
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentDetailScreen(
    state: DocumentDetailScreenState,
    viewerCallbacks: DocumentDetailViewerCallbacks,
    telemetry: DocumentDetailTelemetryCallbacks,
    actions: DocumentDetailScreenActions,
    reminderNotificationHost: ReminderNotificationHost,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() }
) {
    // The dialogs and sheets that sit over the content. None of them is keyed on
    // the document id, so this holder is not either.
    val overlays = remember { DocumentDetailOverlayState() }
    // In-place signing state, keyed on the document: a new document must not
    // inherit an armed session. It survives rotation.
    val signing = rememberDocumentDetailSigningState(state.documentId)
    val successState = state.uiState as? DocumentDetailUiState.Success
    val doc = successState?.document
    val ocrText = rememberRetainedOcrText(doc)
    val palette = postScanPalette()
    val previewPdfState = doc?.let { document ->
        state.pdfViewerState.withDetailMetadataFallback(document)
    } ?: state.pdfViewerState
    val previewPdfStateWithHandoff = remember(previewPdfState, state.thumbnailHandoff?.thumbnailUri) {
        state.thumbnailHandoff
            ?.thumbnailUri
            ?.let { previewPdfState.copy(thumbnailUri = it) }
            ?: previewPdfState
    }
    val detailChromeAlpha by animateFloatAsState(
        targetValue = if (state.detailChromeVisible) 1f else 0f,
        animationSpec = tween(DetailChromeFadeMillis),
        label = "detailChromeVisibility"
    )

    DocumentDetailScreenEffects(
        documentId = doc?.id,
        openReminderSheet = state.openReminderSheet,
        firstPageSlot = previewPdfStateWithHandoff.slots[FIRST_PAGE_INDEX],
        overlays = overlays,
        telemetry = telemetry,
        onOpenReminderSheetConsumed = actions.onOpenReminderSheetConsumed
    )

    val viewerState = rememberDocumentViewerState()
    DocumentDetailSigningEntry(
        startSigning = state.startSigning,
        documentId = doc?.id,
        signing = signing,
        onCollapseOcr = viewerState::collapseOcr,
        onConsumed = actions.onStartSigningConsumed
    )

    // While signing in place, hardware/predictive back exits signing mode and
    // returns to the normal detail view — not out of the document.
    BackHandler(enabled = signing.signingMode) { signing.signingMode = false }
    DocumentDetailPredictiveBackHandler(
        enabled = !overlays.isAnyVisible && !signing.signingMode &&
            !leavesCollapsedBackToNavigation(state.navigationOwnsCollapsedBack, viewerState),
        viewerState = viewerState,
        onNavigateBack = actions.onNavigateBack
    )

    Scaffold(
        modifier = Modifier.documentWorkspaceTelemetry(
            onPlaced = telemetry.onShellPlaced,
            onFirstDraw = {
                telemetry.onShellFirstDraw()
                telemetry.onPreviewArtifactShown(previewArtifactName(previewPdfStateWithHandoff))
            }
        ),
        containerColor = palette.bg,
        topBar = {
            DocumentDetailTopBar(
                title = doc?.displayName ?: stringResource(R.string.detail_title),
                isSignedCopy = doc?.isSignedCopy == true,
                detailChromeVisible = state.detailChromeVisible,
                detailChromeAlpha = detailChromeAlpha,
                showOverflow = doc != null,
                onBack = detailTopBarBackAction(signing, viewerState, actions.onAction),
                onMore = { overlays.showOverflowSheet = true }
            )
        },
        // The bottom slot (OCR dock + action rail, or the signing action bar) lives
        // in scaffold content, not in `bottomBar`, so the Scaffold cannot offset the
        // snackbar for it. Reserve exactly that slot's height here, otherwise
        // "signed copy saved" lands on top of Share / Sign / Remind / More.
        snackbarHost = { DetailSnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        DocumentDetailScaffoldContent(
            state = state,
            chrome = DocumentDetailChrome(
                previewPdfState = previewPdfStateWithHandoff,
                ocrText = ocrText,
                detailChromeAlpha = detailChromeAlpha
            ),
            holders = DocumentDetailContentHolders(
                viewerState = viewerState,
                signing = signing,
                overlays = overlays,
                snackbarHostState = snackbarHostState
            ),
            viewerCallbacks = viewerCallbacks,
            telemetry = telemetry,
            actions = actions,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        )
    }

    DocumentDetailOverlays(
        successState = successState,
        folders = state.folders,
        overlays = overlays,
        reminderNotificationHost = reminderNotificationHost,
        onAction = actions.onAction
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
