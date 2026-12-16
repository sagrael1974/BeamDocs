package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerUiState
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceAppearance
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceCallbacks
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceConfig
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceContent
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspacePageLayout

@Composable
internal fun DetailPreviewPanel(
    document: DocumentDetailUiModel,
    previewPdfState: PdfViewerUiState,
    callbacks: DetailPreviewCallbacks,
    chromeAlpha: Float,
    modifier: Modifier = Modifier,
    page: DetailPreviewPage = DetailPreviewPage(),
    appearance: PdfWorkspaceAppearance = detailPreviewAppearance(editing = false)
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        // No surface of its own: the shared workspace paints the tray, so a frame
        // here would only repeat that colour as a second band. Detail picks the look
        // ([detailPreviewAppearance]) and the page counter's chrome fade, nothing else.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            PdfWorkspaceContent(
                uiState = previewPdfState,
                callbacks = PdfWorkspaceCallbacks(
                    onVisiblePageChanged = callbacks.onVisiblePageChanged,
                    onPageNeedsRender = callbacks.onPageNeedsRender,
                    onRetryPage = callbacks.onRetryPage,
                    onPageContentSettled = { pageIndex ->
                        if (pageIndex == FIRST_PAGE_INDEX) callbacks.onFirstPageContentSettled()
                    }
                ),
                config = PdfWorkspaceConfig(
                    pageLayout = PdfWorkspacePageLayout.Horizontal,
                    chromeAlpha = chromeAlpha,
                    zoom = page.zoom,
                    pageOverlay = page.overlay,
                    keepPageScreenSize = page.keepScreenSize,
                    pageFocus = page.focus,
                    offersFitPage = page.offersFitPage,
                    appearance = appearance
                ),
                modifier = Modifier
                    .fillMaxSize()
                    .documentWorkspaceTelemetry(
                        onPlaced = {},
                        onFirstDraw = callbacks.onFirstDraw
                    )
            )
        }
    }
}

internal const val FIRST_PAGE_INDEX = 0

/**
 * The look of Detail's page (podglad-b P5; Rafael 2026-12-14 "a, as default", D9): reading Detail,
 * its Original and the opening placeholder lie on the B board's paper; the Fill and Sign editor
 * keeps the Standard tray until its own slice.
 */
internal fun detailPreviewAppearance(editing: Boolean): PdfWorkspaceAppearance =
    if (editing) PdfWorkspaceAppearance.Standard else PdfWorkspaceAppearance.DetailBoard
