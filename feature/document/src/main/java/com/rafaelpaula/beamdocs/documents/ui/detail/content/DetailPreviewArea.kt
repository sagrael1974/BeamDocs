package com.rafaelpaula.beamdocs.documents.ui.detail.content

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentPageZoomGestures
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailPreviewCallbacks
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailPreviewPage
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailPreviewPanel
import com.rafaelpaula.beamdocs.documents.ui.detail.components.detailPreviewAppearance
import com.rafaelpaula.beamdocs.documents.ui.detail.previewArtifactName
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspacePageLayout
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceTrayBox
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningSession
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningUi
import com.rafaelpaula.beamdocs.signing.ui.SelectionToolbarMode
import com.rafaelpaula.beamdocs.documents.ui.detail.components.rememberDetailWorkspaceLayout

/**
 * The page preview and the editor's elements on it. While editing, the selected element's
 * actions, Change included, float in signing's toolbar next to the element (plan 2.4, S5):
 * it lies over the whole preview, outside the page's zoom, so the page never cuts it off.
 * Beside a landscape page, narrower than the toolbar, the dock's column carries it instead.
 */
@Composable
internal fun DetailPreviewArea(
    state: DocumentDetailContentState,
    holders: DocumentDetailContentHolders,
    signingUi: InPlaceSigningUi?,
    signingSession: InPlaceSigningSession?,
    callbacks: DocumentDetailContentCallbacks,
    isOcrPanelOpen: Boolean,
    modifier: Modifier = Modifier
) {
    val signing = holders.signing
    val previewPdfState = state.previewPdfState
    var firstPageContentSettledReported by remember(state.document.id) { mutableStateOf(false) }
    // While the editor's keyboard narrows the page, the page is drawn larger by as much, so
    // what is typed keeps its size on screen and its place in the window (plan 2.4, R6). The
    // viewer reads both when the page is placed, in the frame whose size it reacts to.
    val currentSession by rememberUpdatedState(signingSession)
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    val keepPageScreenSize: () -> Boolean = remember(ime, density) {
        { currentSession != null && ime.getBottom(density) > 0 }
    }
    val pageFocus: () -> Rect? = remember { { currentSession?.editingBounds } }
    // While the OCR panel is open the page beside or above it keeps its look but is not
    // used: a shield takes every touch on it, and it leaves the accessibility tree.
    val pageBlocked = isOcrPanelOpen && !signing.signingMode
    val appearance = detailPreviewAppearance(editing = signing.signingMode)
    PdfWorkspaceTrayBox(
        pageLayout = PdfWorkspacePageLayout.Horizontal,
        appearance = appearance,
        modifier = modifier
    ) {
        DetailPreviewPanel(
            document = state.document,
            previewPdfState = previewPdfState,
            callbacks = DetailPreviewCallbacks(
                onVisiblePageChanged = callbacks.onVisiblePageChanged,
                onPageNeedsRender = callbacks.onPageNeedsRender,
                onRetryPage = callbacks.onRetryPage,
                onFirstPageContentSettled = {
                    if (!firstPageContentSettledReported) {
                        firstPageContentSettledReported = true
                        callbacks.onPdfFirstPageRendered()
                    }
                },
                onFirstDraw = {
                    callbacks.onPreviewPanelFirstDraw(previewArtifactName(previewPdfState))
                }
            ),
            chromeAlpha = state.detailChromeAlpha,
            appearance = appearance,
            page = DetailPreviewPage(
                // The editor zooms by pinch only: a double-tap detector would hold every tap that
                // places an element. Leaving the editor resets the zoom.
                zoom = if (signing.signingMode) {
                    DocumentPageZoomGestures.PinchOnly
                } else {
                    DocumentPageZoomGestures.PinchAndDoubleTap
                },
                overlay = { pageIndex, scale ->
                    // Show the elements on the page the viewer is actually showing
                    // (authoritative), following manual swipes; each element stays on
                    // the page it was put on.
                    if (signingUi != null && signingSession != null &&
                        detailSigningPhase(signingSession) == DetailSigningPhase.Editing &&
                        pageIndex == previewPdfState.visiblePage
                    ) {
                        signingUi.PageOverlay(session = signingSession, pageIndex = pageIndex, scale = scale)
                    }
                },
                keepScreenSize = keepPageScreenSize,
                focus = pageFocus,
                // Without a double tap the editor needs another way back to the whole page.
                offersFitPage = signing.signingMode
            ),
            modifier = Modifier
                .fillMaxSize()
                .then(if (pageBlocked) Modifier.clearAndSetSemantics { } else Modifier)
        )
        // A sibling above the page, not a modifier on it: a parent's pointerInput sees the
        // events only after the pager and the zoom detectors have used them.
        if (pageBlocked) DetailTouchShield()
        // Beside the page the column carries the actions instead (DetailEditorDock).
        if (signingUi != null && signingSession != null && !rememberDetailWorkspaceLayout().isSideBySide &&
            detailSigningPhase(signingSession) == DetailSigningPhase.Editing
        ) {
            signingUi.SelectionToolbar(
                session = signingSession,
                mode = SelectionToolbarMode.Floating,
                onChangeSignature = { signing.showSignatureSources = true },
                modifier = Modifier.matchParentSize()
            )
        }
    }
}
