package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.file.PdfViewerPageRenderError
import com.rafaelpaula.beamdocs.core.file.PdfViewerSessionError
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.LocalDocumentSharedTransition
import com.rafaelpaula.beamdocs.documents.ui.viewer.documentSharedThumbnail
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerPageSlot
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerUiState
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceCallbacks
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceConfig
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceContent
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspacePageLayout
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspacePageSizing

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
    val palette = BeamColors.current
    val minPreviewHeight = DetailPreviewPanelMinHeight
    val horizontalContentPadding = 0.dp
    val pageOuterPadding = BeamUi.space4
    val pageVerticalPadding = BeamUi.space8
    val pageInnerPadding = DetailPreviewPageInnerPadding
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
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .heightIn(min = minPreviewHeight),
            shape = RoundedCornerShape(BeamRadius.xl),
            color = if (palette.isDark) palette.surfaceRaised else palette.surface,
            contentColor = palette.text
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Bound locally: `viewerError` is a public property of another module, so it
                // cannot be smart-cast in place.
                val viewerError = previewPdfState.viewerError
                when {
                    viewerError != null -> DetailPreviewError(
                        message = stringResource(viewerError.toDetailPreviewMessageRes())
                    )
                    previewPdfState.slots[FIRST_PAGE_INDEX] is PdfViewerPageSlot.Error -> DetailPreviewError(
                        message = stringResource(
                            (previewPdfState.slots[FIRST_PAGE_INDEX] as PdfViewerPageSlot.Error)
                                .error
                                .toDetailPreviewMessageRes()
                        )
                    )
                    else -> {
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
                                pageSizing = PdfWorkspacePageSizing.FitHeight,
                                backgroundColor = if (palette.isDark) palette.surfaceRaised else palette.surface,
                                horizontalContentPadding = PaddingValues(horizontal = horizontalContentPadding),
                                pageContentPadding = PaddingValues(start = pageOuterPadding, top = pageVerticalPadding, end = pageOuterPadding, bottom = pageVerticalPadding),
                                pageContentAlignment = Alignment.Center,
                                pageSpacing = BeamUi.space4,
                                pageInnerPadding = pageInnerPadding,
                                zoomEnabled = zoomEnabled,
                                pageOverlay = pageOverlay,
                                showLoadingIndicator = false,
                                showEmptyPageSurface = false,
                                sharedPageModifier = sharedPageModifier
                            ),
                            modifier = Modifier
                                .fillMaxSize()
                                .documentWorkspaceTelemetry(
                                    onPlaced = {},
                                    onFirstDraw = callbacks.onFirstDraw
                                )
                        )
                        DetailPageIndicator(
                            visiblePage = previewPdfState.visiblePage,
                            pageCount = previewPdfState.pageCount,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .alpha(chromeAlpha)
                                .padding(top = BeamUi.space12, end = BeamUi.space12)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailPreviewError(
    message: String,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(BeamUi.space20),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(BeamRadius.lg),
            color = if (palette.isDark) palette.surface else palette.surfaceMuted,
            contentColor = palette.text,
            border = BorderStroke(BeamUi.borderHairline, palette.borderSoft)
        ) {
            Row(
                modifier = Modifier
                    .padding(horizontal = BeamUi.space16, vertical = BeamUi.space12)
                    .widthIn(max = DetailPreviewErrorMaxWidth),
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = BeamIcons.PdfDocument,
                    contentDescription = null,
                    tint = palette.textSub,
                    modifier = Modifier.size(BeamUi.iconMd)
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.text,
                    textAlign = TextAlign.Start
                )
            }
        }
    }
}

private fun PdfViewerSessionError.toDetailPreviewMessageRes(): Int =
    when (this) {
        PdfViewerSessionError.SOURCE_UNAVAILABLE -> R.string.pdf_preview_error_missing
        PdfViewerSessionError.EMPTY_DOCUMENT -> R.string.pdf_preview_error_corrupted
        PdfViewerSessionError.OPEN_FAILED -> R.string.pdf_preview_error_open_failed
    }

private fun PdfViewerPageRenderError.toDetailPreviewMessageRes(): Int =
    when (this) {
        PdfViewerPageRenderError.PAGE_OUT_OF_RANGE,
        PdfViewerPageRenderError.RENDER_FAILED -> R.string.pdf_preview_error_corrupted
        PdfViewerPageRenderError.SESSION_CLOSED -> R.string.pdf_preview_error_open_failed
    }

internal val DetailPreviewPanelMinHeight = 284.dp
internal val DetailPreviewPageInnerPadding = 2.dp
private val DetailPreviewErrorMaxWidth = 320.dp
internal const val FIRST_PAGE_INDEX = 0
