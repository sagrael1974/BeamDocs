package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.compose.runtime.Stable
import com.rafaelpaula.beamdocs.core.ui.callback.noOp
import com.rafaelpaula.beamdocs.core.ui.callback.noOp1
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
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
    val navigationOwnsCollapsedBack: Boolean = false,
    /** Detail shows the original a Fill and sign save kept, read-only, instead of the current file. */
    val showsOriginal: Boolean = false,
    /** `false` while the route is not the current entry: the screen keeps its look but takes no input. */
    val takesInput: () -> Boolean = AlwaysTakesInput
)

/** The default of [DocumentDetailScreenState.takesInput], one shared instance so states stay equal. */
internal val AlwaysTakesInput: () -> Boolean = { true }

/** Viewer paging callbacks; the screen owns none of this state itself. */
@Stable
data class DocumentDetailViewerCallbacks(
    val onVisiblePageChanged: (Int, Int) -> Unit,
    val onPageNeedsRender: (Int, Int) -> Unit,
    val onRetryPage: (Int, Int) -> Unit,
    /** Fill and sign opened (`true`) or closed: the viewer moves to the page the editor draws on and back. */
    val onEditingChanged: (Boolean) -> Unit
)

/**
 * Workspace telemetry. Every entry is a report of something drawn or tapped, so a
 * missing one loses a measurement, never behaviour.
 */
@Stable
data class DocumentDetailTelemetryCallbacks(
    val onShellPlaced: () -> Unit = noOp(),
    val onShellFirstDraw: () -> Unit = noOp(),
    val onPreviewArtifactShown: (String) -> Unit = noOp1(),
    val onPreviewPanelFirstDraw: (String) -> Unit = noOp1(),
    val onOpeningControlPanelFirstDraw: () -> Unit = noOp(),
    val onControlPanelFirstDraw: () -> Unit = noOp(),
    val onPdfFirstPageRendered: () -> Unit = noOp(),
    val onPdfFirstPageStateReady: () -> Unit = noOp(),
    val onDetailSuccessComposed: () -> Unit = noOp(),
    val onDetailBackTap: () -> Unit = noOp()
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
    val onOpenReminderSheetConsumed: () -> Unit = noOp(),
    val onStartSigningConsumed: () -> Unit = noOp(),
    val onRevisionSaved: (Long) -> Unit = noOp1(),
    val onShowOriginal: () -> Unit = noOp(),
    val onShowCurrent: () -> Unit = noOp()
)
