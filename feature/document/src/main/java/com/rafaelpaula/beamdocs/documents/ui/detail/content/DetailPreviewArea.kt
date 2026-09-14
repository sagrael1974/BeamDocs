package com.rafaelpaula.beamdocs.documents.ui.detail.content

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamPageOverlaySurface
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailPreviewCallbacks
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailPreviewPanel
import com.rafaelpaula.beamdocs.documents.ui.detail.previewArtifactName
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspacePageLayout
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceTrayBox
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningSession
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningUi

/**
 * The page preview and everything anchored to it: the signature overlay and the
 * affordance that reopens the source sheet.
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
    // The tray box, not a plain Box: the signing affordance is anchored to the tray, so it has to
    // follow it when it is shorter than the room Detail gave it.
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
                if (signingUi != null && signingSession != null && signingSession.hasSignature &&
                    pageIndex == previewPdfState.visiblePage
                ) {
                    signingUi.PageOverlay(session = signingSession, pageIndex = pageIndex)
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (isOcrPanelOpen && !signing.signingMode) {
                        Modifier
                            .pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            }
                            .clearAndSetSemantics { }
                    } else {
                        Modifier
                    }
                )
        )

        if (signingSession != null && !signingSession.isUnavailable) {
            DetailSigningPreviewAffordances(
                onChangeSignature = { signing.showSignatureSources = true }
            )
        }
    }
}

/**
 * What signing adds on top of the preview. Paging is the only way to another page:
 * nothing floats over the page to jump there, because the signature goes on the
 * page (the last-page hint was removed 2026-09-14).
 */
@Composable
private fun BoxScope.DetailSigningPreviewAffordances(
    onChangeSignature: () -> Unit
) {
    // Re-open the source sheet to change/add a signature — never resizes the document.
    BeamPageOverlaySurface(
        onClick = onChangeSignature,
        modifier = Modifier
            .align(Alignment.TopStart)
            .padding(BeamUi.space8),
        contentPadding = PaddingValues(BeamUi.space8)
    ) {
        Icon(
            BeamIcons.Signature,
            contentDescription = stringResource(R.string.add_signature_prompt),
            modifier = Modifier.size(BeamUi.iconSm)
        )
    }
    // Move/resize controls are tethered to the signature inside SignatureOverlay
    // (WCAG 2.5.7 non-drag alternative), so no screen-docked bar here.
}
