package com.rafaelpaula.beamdocs.documents.ui.detail.content

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailPreviewCallbacks
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailPreviewPanel
import com.rafaelpaula.beamdocs.documents.ui.detail.previewArtifactName
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspacePageLayout
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceTrayBox
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningSession
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningUi

/**
 * The page preview and the signature overlay on it. Nothing else floats over the
 * page while signing: the signature's own handle carries Change, so no separate
 * control covers the document (an icon in the corner read as a "signed" badge).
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
    PdfWorkspaceTrayBox(
        pageLayout = PdfWorkspacePageLayout.Horizontal,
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
            zoomEnabled = !signing.signingMode,
            pageOverlay = { pageIndex ->
                // Show the signature on the page the viewer is actually showing
                // (authoritative), following manual swipes. Its placement is that
                // page's own (or the per-page default).
                if (signingUi != null && signingSession != null &&
                    detailSigningPhase(signingSession) == DetailSigningPhase.Placing &&
                    pageIndex == previewPdfState.visiblePage
                ) {
                    signingUi.PageOverlay(
                        session = signingSession,
                        pageIndex = pageIndex,
                        onChangeSignature = { signing.showSignatureSources = true }
                    )
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .detailInputBlocked(blocked = isOcrPanelOpen && !signing.signingMode)
        )
    }
}
