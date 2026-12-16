package com.rafaelpaula.beamdocs.pdf.ui.viewer

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentPageTransformState

/**
 * The surface's own chrome over the tray: the page counter and, for a host that offers it, "Fit
 * page". Placed here rather than by each host: which corner the counter sits in, and how far in, is
 * the surface's business. A host still decides whether its chrome is faded.
 */
@Composable
internal fun BoxScope.PdfWorkspaceChrome(
    uiState: PdfViewerUiState,
    config: PdfWorkspaceConfig,
    /** The zoom of each composed page; the Fit pill reads the one the user sees. */
    pageTransforms: Map<Int, DocumentPageTransformState>,
    trayWidth: Dp,
    trayHeight: Dp
) {
    val viewerError = uiState.viewerError
    if (viewerError == null && uiState.pageCount > 0) {
        when (config.appearance) {
            // Detail's board keeps the top-right counter, one page included ("1 z 1"), in its dark pill.
            PdfWorkspaceAppearance.Standard, PdfWorkspaceAppearance.DetailBoard -> PdfViewerPageIndicator(
                visiblePage = uiState.visiblePage,
                pageCount = uiState.pageCount,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .alpha(config.chromeAlpha),
                format = config.pageIndicatorFormat,
                appearance = config.appearance,
                padding = config.appearance.pageIndicatorPadding(trayWidth, trayHeight)
            )

            // B3: bottom centre; one page shows no pill and its page carries the spoken counter.
            PdfWorkspaceAppearance.PostScanBoard -> if (boardCounterShowsPill(uiState.pageCount)) {
                PdfViewerBoardPageCounter(
                    visiblePage = uiState.visiblePage,
                    pageCount = uiState.pageCount,
                    format = config.pageIndicatorFormat,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .alpha(config.chromeAlpha)
                )
            }
        }
    }
    if (config.offersFitPage && viewerError == null) {
        PdfViewerFitPagePill(
            page = pageTransforms[uiState.visiblePage],
            // Half the tray each: the counter keeps the other corner.
            maxWidth = trayWidth / 2 - PdfWorkspaceMetrics.pageIndicatorPadding * 2,
            modifier = Modifier
                .align(Alignment.TopStart)
                .alpha(config.chromeAlpha)
        )
    }
}
