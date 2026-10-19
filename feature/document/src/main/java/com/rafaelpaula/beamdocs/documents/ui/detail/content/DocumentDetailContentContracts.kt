package com.rafaelpaula.beamdocs.documents.ui.detail.content

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Stable
import com.rafaelpaula.beamdocs.core.ui.callback.noOp
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailOverlayState
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailSigningState
import com.rafaelpaula.beamdocs.documents.ui.viewer.DocumentViewerState
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerUiState
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningSession

/** What the loaded detail screen draws. */
@Stable
internal data class DocumentDetailContentState(
    val document: DocumentDetailUiModel,
    val previewPdfState: PdfViewerUiState,
    val ocrText: String?,
    val isPreparingShare: Boolean,
    val isSmartSuggestionHandled: Boolean,
    val detailChromeVisible: Boolean,
    val detailChromeAlpha: Float,
    val showsOriginal: Boolean = false
)

/**
 * The state the content shares with the screen that hosts it: the viewer, the
 * in-place signing flags and the running editing session, the overlay flags and
 * the snackbar host. [signingSession] is non-null exactly while the editor is on.
 */
@Stable
internal class DocumentDetailContentHolders(
    val viewerState: DocumentViewerState,
    val signing: DocumentDetailSigningState,
    val overlays: DocumentDetailOverlayState,
    val snackbarHostState: SnackbarHostState,
    val signingSession: InPlaceSigningSession? = null
)

/** Viewer paging and the first-draw telemetry the content reports. */
@Stable
internal data class DocumentDetailContentCallbacks(
    val onVisiblePageChanged: (Int, Int) -> Unit,
    val onPageNeedsRender: (Int, Int) -> Unit,
    val onRetryPage: (Int, Int) -> Unit,
    val onPdfFirstPageRendered: () -> Unit,
    val onPreviewPanelFirstDraw: (String) -> Unit,
    val onControlPanelFirstDraw: () -> Unit
)

/**
 * What leaves the content. `onRevisionSaved` is terminal editing success: the
 * document, same id, has a new current revision.
 */
@Stable
internal data class DocumentDetailContentActions(
    val onSharePress: () -> Unit,
    val onRevisionSaved: (Long) -> Unit,
    val onAction: (DocumentDetailAction) -> Unit,
    val onShowCurrent: () -> Unit = noOp()
)
