package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderNotificationHost
import com.rafaelpaula.beamdocs.documents.ui.detail.components.FIRST_PAGE_INDEX
import com.rafaelpaula.beamdocs.documents.ui.detail.components.ProvideDetailLayoutMetrics
import com.rafaelpaula.beamdocs.documents.ui.detail.content.DocumentDetailContentHolders
import com.rafaelpaula.beamdocs.documents.ui.detail.content.rememberInPlaceSigningSession
import com.rafaelpaula.beamdocs.documents.ui.detail.sheets.DocumentDetailOverlays
import com.rafaelpaula.beamdocs.documents.ui.viewer.rememberDocumentViewerState
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerPageSlot
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerUiState
import com.rafaelpaula.beamdocs.signing.ui.LocalInPlaceSigningUi

@Composable
fun DocumentDetailScreen(
    state: DocumentDetailScreenState,
    viewerCallbacks: DocumentDetailViewerCallbacks,
    telemetry: DocumentDetailTelemetryCallbacks,
    actions: DocumentDetailScreenActions,
    reminderNotificationHost: ReminderNotificationHost,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() }
) = ProvideDetailLayoutMetrics {
    // The dialogs and sheets that sit over the content. None of them is keyed on
    // the document id, so this holder is not either.
    val overlays = remember { DocumentDetailOverlayState() }
    // In-place signing state, keyed on the document: a new document must not
    // inherit an armed session. It survives rotation.
    val signing = rememberDocumentDetailSigningState(state.documentId)
    val successState = state.uiState as? DocumentDetailUiState.Success
    val doc = successState?.document
    val ocrText = rememberRetainedOcrText(doc)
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
        onConsumed = actions.onStartSigningConsumed,
        onEditingChanged = viewerCallbacks.onEditingChanged
    )

    val signingSession = rememberInPlaceSigningSession(
        documentId = doc?.id,
        visiblePage = previewPdfStateWithHandoff.visiblePage,
        signing = signing,
        signingUi = LocalInPlaceSigningUi.current,
        snackbarHostState = snackbarHostState,
        onRevisionSaved = actions.onRevisionSaved
    )

    // While Loading, system Back stays with the navigation host: there is nothing
    // of Detail's own to close yet, and a signing mode restored after process
    // death must not take the gesture before the document is there.
    val isLoaded = state.uiState !is DocumentDetailUiState.Loading
    // While editing in place, hardware/predictive back closes the editor the way its
    // close control does and returns to the normal detail view — not out of the document.
    BackHandler(enabled = isLoaded && signing.signingMode) {
        signingSession?.close() ?: run { signing.signingMode = false }
    }
    // Showing the original, Back returns to the current version before it leaves the document.
    BackHandler(enabled = isLoaded && state.showsOriginal && !overlays.isAnyVisible) {
        actions.onShowCurrent()
    }
    DocumentDetailPredictiveBackHandler(
        enabled = isLoaded && !overlays.isAnyVisible && !signing.signingMode && !state.showsOriginal &&
            !leavesCollapsedBackToNavigation(state.navigationOwnsCollapsedBack, viewerState),
        viewerState = viewerState,
        onNavigateBack = actions.onNavigateBack
    )

    DocumentDetailScaffold(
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
            snackbarHostState = snackbarHostState,
            signingSession = signingSession
        ),
        viewerCallbacks = viewerCallbacks,
        telemetry = telemetry,
        actions = actions
    )

    // No overlay can open before the document has loaded; keeping them out of
    // Loading keeps the first frames of the slide as light as they were.
    if (isLoaded) {
        DocumentDetailOverlays(
            successState = successState,
            folders = state.folders,
            overlays = overlays,
            reminderNotificationHost = reminderNotificationHost,
            onAction = actions.onAction,
            onShowOriginal = actions.onShowOriginal
        )
    }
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
