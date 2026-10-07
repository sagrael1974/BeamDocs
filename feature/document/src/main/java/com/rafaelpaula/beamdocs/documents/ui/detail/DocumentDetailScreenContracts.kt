package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.compose.runtime.Stable
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentThumbnailHandoff
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerUiState

/**
 * What the detail screen renders, plus the two entry requests it consumes once:
 * an armed reminder sheet and an armed signing session, both handed over by the
 * route that opened the document.
 */
@Stable
data class DocumentDetailScreenState(
    val documentId: Long,
    val uiState: DocumentDetailUiState,
    val pdfViewerState: PdfViewerUiState,
    val folders: List<FolderItem>,
    val thumbnailHandoff: DocumentThumbnailHandoff? = null,
    val isPreparingShare: Boolean = false,
    val detailChromeVisible: Boolean = true,
    val openReminderSheet: Boolean = false,
    val startSigning: Boolean = false,
    val navigationOwnsCollapsedBack: Boolean = false
)

/** Viewer paging callbacks; the screen owns none of this state itself. */
@Stable
data class DocumentDetailViewerCallbacks(
    val onVisiblePageChanged: (Int, Int) -> Unit,
    val onPageNeedsRender: (Int, Int) -> Unit,
    val onRetryPage: (Int, Int) -> Unit
)

/**
 * Workspace telemetry. Every entry is a report of something drawn or tapped, so a
 * missing one loses a measurement, never behaviour.
 */
@Stable
data class DocumentDetailTelemetryCallbacks(
    val onShellPlaced: () -> Unit = {},
    val onShellFirstDraw: () -> Unit = {},
    val onPreviewArtifactShown: (String) -> Unit = {},
    val onPreviewPanelFirstDraw: (String) -> Unit = {},
    val onOpeningControlPanelFirstDraw: () -> Unit = {},
    val onControlPanelFirstDraw: () -> Unit = {},
    val onPdfFirstPageRendered: () -> Unit = {},
    val onPdfFirstPageStateReady: () -> Unit = {},
    val onDetailSuccessComposed: () -> Unit = {},
    val onDetailBackTap: () -> Unit = {}
)

/**
 * What leaves the detail screen. The two `...Consumed` callbacks acknowledge the
 * one-shot entry requests in [DocumentDetailScreenState], so they cannot fire
 * again on a later visit to the same document.
 */
@Stable
data class DocumentDetailScreenActions(
    val onSharePress: () -> Unit,
    val onNavigateBack: () -> Unit,
    val onAction: (DocumentDetailAction) -> Unit,
    val onOpenReminderSheetConsumed: () -> Unit = {},
    val onStartSigningConsumed: () -> Unit = {},
    val onSignedCopySaved: (newDocumentId: Long) -> Unit = {},
    val onNavigateToSigningCapacityPaywall: () -> Unit = {}
)
