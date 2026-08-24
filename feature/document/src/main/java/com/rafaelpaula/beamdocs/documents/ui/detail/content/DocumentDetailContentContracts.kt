package com.rafaelpaula.beamdocs.documents.ui.detail.content

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Stable
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailOverlayState
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailSigningState
import com.rafaelpaula.beamdocs.documents.ui.viewer.DocumentViewerState
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfViewerUiState

/** What the loaded detail screen draws. */
@Stable
internal data class DocumentDetailContentState(
    val document: DocumentDetailUiModel,
    val previewPdfState: PdfViewerUiState,
    val ocrText: String?,
    val isPreparingShare: Boolean,
    val isSmartSuggestionHandled: Boolean,
    val detailChromeVisible: Boolean,
    val detailChromeAlpha: Float
)

/**
 * The state the content shares with the screen that hosts it: the viewer, the
 * in-place signing session flags, the overlay flags and the snackbar host.
 */
@Stable
internal class DocumentDetailContentHolders(
    val viewerState: DocumentViewerState,
    val signing: DocumentDetailSigningState,
    val overlays: DocumentDetailOverlayState,
    val snackbarHostState: SnackbarHostState
)

/** Viewer paging and the first-draw telemetry the content reports. */
@Stable
internal data class DocumentDetailContentCallbacks(
    val onVisiblePageChanged: (Int, Int) -> Unit,
    val onRequestPageScroll: (Int) -> Unit,
    val onPageNeedsRender: (Int, Int) -> Unit,
    val onRetryPage: (Int, Int) -> Unit,
    val onPdfFirstPageRendered: () -> Unit,
    val onPreviewPanelFirstDraw: (String) -> Unit,
    val onControlPanelFirstDraw: () -> Unit
)

/**
 * What leaves the content. `onSignedCopySaved` is terminal signing success; the
 * host decides where it lands, which differs for a post-scan signing run.
 */
@Stable
internal data class DocumentDetailContentActions(
    val onSharePress: () -> Unit,
    val onSignedCopySaved: (newDocumentId: Long, cameFromPostScan: Boolean) -> Unit,
    val onNavigateToSigningCapacityPaywall: () -> Unit,
    val onAction: (DocumentDetailAction) -> Unit
)
