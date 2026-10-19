package com.rafaelpaula.beamdocs.pdf.ui.viewer

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.rafaelpaula.beamdocs.core.ui.callback.noOp1
import com.rafaelpaula.beamdocs.core.ui.callback.noOp2
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.rafaelpaula.beamdocs.core.file.PdfViewerPageRenderError
import com.rafaelpaula.beamdocs.core.file.PdfViewerSessionError
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentPageZoomGestures
import com.rafaelpaula.beamdocs.documents.ui.contract.ZoomableDocumentTransformBox
import com.rafaelpaula.beamdocs.documents.ui.contract.rememberDocumentPageTransformState
import kotlinx.coroutines.delay

@Composable
internal fun PdfViewerPageItem(
    state: PdfViewerPageItemState,
    callbacks: PdfViewerPageItemCallbacks,
    config: PdfViewerPageItemConfig = PdfViewerPageItemConfig()
) {
    val pageIndex = state.pageIndex
    val slot = state.slot
    val thumbnailUri = state.thumbnailUri
    val rotationRequest = state.rotationRequest
    val onPageNeedsRender = callbacks.onPageNeedsRender
    val modifier = config.modifier
    val onRetryPage = callbacks.onRetryPage
    val onPageContentSettled = callbacks.onPageContentSettled
    val zoom = config.zoom
    val pageOverlay = config.pageOverlay
    val transformState = rememberDocumentPageTransformState(pageIndex)
    // The workspace locks paging while any page is zoomed, so a pan is never also a swipe.
    val onZoomedChanged = callbacks.onZoomedChanged
    LaunchedEffect(transformState, pageIndex) {
        snapshotFlow { transformState.isZoomed }.collect { onZoomedChanged(pageIndex, it) }
    }
    DisposableEffect(transformState, pageIndex) {
        onDispose { onZoomedChanged(pageIndex, false) }
    }
    LaunchedEffect(rotationRequest) {
        if (rotationRequest > 0) {
            transformState.rotateClockwise()
        }
    }
    LaunchedEffect(pageIndex, slot) {
        if (slot is PdfViewerPageSlot.Empty) {
            onPageNeedsRender?.invoke()
        }
    }
    LaunchedEffect(pageIndex, slot) {
        if (slot is PdfViewerPageSlot.Ready) {
            delay(PdfPageContentCrossfadeMillis.toLong())
            onPageContentSettled(pageIndex)
        }
    }

    Surface(
        modifier = modifier,
        color = pdfPageSurfaceColor(),
        contentColor = BeamColors.current.text,
        shape = PdfWorkspaceMetrics.pageShape
    ) {
        ZoomableDocumentTransformBox(
            transformState = transformState,
            gestures = zoom,
            modifier = Modifier.fillMaxSize()
        ) {
            // The new content fades in over the old one, which stays opaque until it is covered:
            // two half-transparent pages let the sheet under them through, a dip measured on
            // device as the thumbnail gave way to the render (2026-10-09).
            AnimatedContent(
                targetState = slot.crossfadeTarget(),
                transitionSpec = {
                    fadeIn(tween(PdfPageContentCrossfadeMillis)) togetherWith
                        fadeOut(snap(PdfPageContentCrossfadeMillis)) using null
                },
                label = "pdfPageContent"
            ) { renderedSlot ->
                when (renderedSlot) {
                    PdfViewerPageSlot.Empty,
                    PdfViewerPageSlot.Loading -> PdfViewerPlaceholder(thumbnailUri = thumbnailUri)

                    is PdfViewerPageSlot.Error -> PdfViewerErrorCard(
                        messageRes = renderedSlot.error.toMessageRes(),
                        onRetry = onRetryPage
                    )

                    is PdfViewerPageSlot.Ready -> PdfPageBitmap(
                        bitmap = renderedSlot.bitmap
                    )
                }
            }
            // Layered over the page bitmap, inside the transform box, so it shares
            // the page's coordinate space (fills the same rect as the Fit bitmap); the
            // zoom is passed along for what must keep its size on screen.
            pageOverlay(pageIndex, transformState.scale)
        }
    }
}

/**
 * Empty and Loading draw the same placeholder, so a page that starts loading keeps it: as two
 * contents they crossfaded to a second placeholder that had to load the thumbnail again, and the
 * page faded towards an empty sheet meanwhile (measured 2026-10-09).
 */
private fun PdfViewerPageSlot.crossfadeTarget(): PdfViewerPageSlot =
    if (this == PdfViewerPageSlot.Empty) PdfViewerPageSlot.Loading else this

internal data class PdfViewerPageItemState(
    val pageIndex: Int,
    val slot: PdfViewerPageSlot,
    val thumbnailUri: String?,
    val rotationRequest: Int
)

internal data class PdfViewerPageItemCallbacks(
    val onPageNeedsRender: (() -> Unit)?,
    val onRetryPage: (() -> Unit)? = null,
    val onPageContentSettled: (Int) -> Unit = noOp1(),
    val onZoomedChanged: (pageIndex: Int, zoomed: Boolean) -> Unit = noOp2()
)

internal data class PdfViewerPageItemConfig(
    val modifier: Modifier = Modifier.fillMaxWidth().aspectRatio(DefaultPdfPageAspectRatio),
    val zoom: DocumentPageZoomGestures = DocumentPageZoomGestures.PinchAndDoubleTap,
    val pageOverlay: @Composable BoxScope.(pageIndex: Int, scale: Float) -> Unit = NoPageOverlay
)

@Composable
private fun PdfPageBitmap(
    bitmap: Bitmap
) {
    androidx.compose.foundation.Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = stringResource(R.string.cd_document_thumbnail),
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxSize()
    )
}

/**
 * One loading treatment: the thumbnail stands in for the page when there is one,
 * and it is its own progress signal - stacking a spinner on top of a picture of
 * the page says nothing the picture does not. Only a page with nothing to show
 * yet gets the icon and the spinner.
 */
@Composable
private fun PdfViewerPlaceholder(
    thumbnailUri: String?
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        if (thumbnailUri != null) {
            AsyncImage(
                model = thumbnailUri,
                contentDescription = stringResource(R.string.cd_document_thumbnail),
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
            ) {
                Icon(
                    imageVector = BeamIcons.PdfDocument,
                    contentDescription = null,
                    tint = BeamColors.current.textSub,
                    modifier = Modifier.size(BeamUi.thumbnailDetail)
                )
                CircularProgressIndicator(modifier = Modifier.size(BeamUi.iconLg))
            }
        }
    }
}

/**
 * One error treatment for both the session that would not open and the page that
 * would not render, with the retry offered wherever the host can act on it.
 */
@Composable
internal fun PdfViewerErrorCard(
    messageRes: Int,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null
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
            Column(
                modifier = Modifier
                    .padding(horizontal = BeamUi.space16, vertical = BeamUi.space12)
                    .widthIn(max = PdfViewerErrorCardMaxWidth),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
            ) {
                Row(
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
                        text = stringResource(messageRes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.text,
                        textAlign = TextAlign.Start
                    )
                }
                if (onRetry != null) {
                    TextButton(onClick = onRetry) {
                        Text(stringResource(R.string.retry))
                    }
                }
            }
        }
    }
}

internal fun PdfViewerSessionError.toMessageRes(): Int =
    when (this) {
        PdfViewerSessionError.SOURCE_UNAVAILABLE -> R.string.pdf_preview_error_missing
        PdfViewerSessionError.EMPTY_DOCUMENT -> R.string.pdf_preview_error_corrupted
        PdfViewerSessionError.OPEN_FAILED -> R.string.pdf_preview_error_open_failed
    }

internal fun PdfViewerPageRenderError.toMessageRes(): Int =
    when (this) {
        PdfViewerPageRenderError.PAGE_OUT_OF_RANGE,
        PdfViewerPageRenderError.RENDER_FAILED -> R.string.pdf_preview_error_corrupted
        PdfViewerPageRenderError.SESSION_CLOSED -> R.string.pdf_preview_error_open_failed
    }

/** How the page counter spells its short, visible form. */
enum class PdfViewerPageIndicatorFormat {
    /** "1 of 3" - the default for every host that does not ask otherwise. */
    Words,

    /** "1 / 3" - for a host whose preview competes with its own form for attention. */
    Compact
}

internal fun PdfViewerPageIndicatorFormat.labelRes(): Int =
    when (this) {
        PdfViewerPageIndicatorFormat.Words -> R.string.pdf_viewer_page_indicator
        PdfViewerPageIndicatorFormat.Compact -> R.string.pdf_viewer_page_indicator_compact
    }

/**
 * The page counter. One component for both consumers, so its shape, colours and
 * placement cannot differ between them; the host decides only whether it is
 * visible, how it fades with its own chrome and which short form it shows. The
 * spoken form is the same sentence in every format.
 */
@Composable
fun PdfViewerPageIndicator(
    visiblePage: Int,
    pageCount: Int,
    modifier: Modifier = Modifier,
    format: PdfViewerPageIndicatorFormat = PdfViewerPageIndicatorFormat.Words
) {
    val safePageCount = pageCount.coerceAtLeast(1)
    val palette = BeamColors.current
    val displayPage = visiblePage.coerceIn(0, safePageCount - 1) + 1
    val label = stringResource(format.labelRes(), displayPage, safePageCount)
    // The pill shows the short form because it is width-capped; a screen reader
    // has no such constraint and gets the sentence with the word "page" in it.
    val accessibilityLabel = stringResource(
        R.string.pdf_viewer_page_indicator_a11y,
        displayPage,
        safePageCount
    )

    Surface(
        modifier = modifier
            .padding(PdfWorkspaceMetrics.pageIndicatorPadding)
            .widthIn(max = PdfViewerPageIndicatorMaxWidth)
            .clearAndSetSemantics {
                contentDescription = accessibilityLabel
                traversalIndex = PdfViewerPageIndicatorTraversalIndex
            },
        shape = RoundedCornerShape(BeamRadius.pill),
        color = if (palette.isDark) palette.surfaceRaised else palette.surface,
        contentColor = palette.text,
        tonalElevation = BeamElevation.floating,
        border = BorderStroke(BeamUi.borderHairline, palette.borderSoft)
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(
                horizontal = BeamUi.space10,
                vertical = BeamUi.space4
            ),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private val PdfViewerErrorCardMaxWidth = 320.dp
