package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.LocalDocumentSharedTransition
import com.rafaelpaula.beamdocs.documents.ui.viewer.documentSharedThumbnail
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerPageIndicator
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerUiState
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
    zoomEnabled: Boolean = true,
    pageOverlay: @Composable BoxScope.(pageIndex: Int) -> Unit = {}
) {
    val sharedTransition = LocalDocumentSharedTransition.current
    val sharedThumbnailKey = sharedTransition?.sourceKeyFor?.invoke(document.id)
    val sharedPageModifier: @Composable (Int) -> Modifier = { pageIndex ->
        if (pageIndex == 0 && sharedThumbnailKey != null &&
            sharedTransition.activeKey() == sharedThumbnailKey
        ) {
            with(sharedTransition.transitionScope) {
                documentSharedThumbnail(
                    modifier = Modifier,
                    key = sharedThumbnailKey,
                    animatedVisibilityScope = sharedTransition.visibilityScope,
                    enabled = true
                )
            }
        } else {
            Modifier
        }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        // No surface of its own: the shared workspace paints the tray, so a frame
        // here would only repeat that colour as a second band. Detail contributes
        // the corner radius and the page counter's chrome fade, nothing else.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .heightIn(min = DetailPreviewPanelMinHeight)
                .clip(RoundedCornerShape(BeamRadius.xl))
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
                    zoomEnabled = zoomEnabled,
                    pageOverlay = pageOverlay,
                    sharedPageModifier = sharedPageModifier
                ),
                modifier = Modifier
                    .fillMaxSize()
                    .documentWorkspaceTelemetry(
                        onPlaced = {},
                        onFirstDraw = callbacks.onFirstDraw
                    )
            )
            if (previewPdfState.viewerError == null && previewPdfState.pageCount > 0) {
                PdfViewerPageIndicator(
                    visiblePage = previewPdfState.visiblePage,
                    pageCount = previewPdfState.pageCount,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .alpha(chromeAlpha)
                )
            }
        }
    }
}

internal val DetailPreviewPanelMinHeight = 284.dp
internal const val FIRST_PAGE_INDEX = 0
