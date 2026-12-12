package com.rafaelpaula.beamdocs.pdf.ui.viewer

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import kotlin.math.abs

/**
 * The next page, peeking from behind the right edge of the one the user sees (postscan-b P3, R6).
 *
 * A decoration, not a page: it is drawn from the slot the session already holds and never asks for a
 * render, so a next page that has not been rendered yet peeks as blank paper. It has no semantics
 * and no pointer input - no accessibility node, no retry, nothing to tap.
 */
internal data class PdfViewerPagePeek(
    val slot: PdfViewerPageSlot,
    /** 1 while the page carrying the peek is settled, falling to 0 as a swipe moves it away. */
    val visibility: () -> Float
)

/**
 * Draws [peek] beside the page window this box fills: one gap to the right, rotated and translucent.
 * A layer transform, so it moves nothing in layout - the page keeps its bounds with or without it.
 */
@Composable
internal fun BoxScope.PdfViewerPagePeekLayer(peek: PdfViewerPagePeek) {
    val paper = pdfPageSurfaceColor()
    Box(
        modifier = Modifier
            .matchParentSize()
            .clearAndSetSemantics { }
            .graphicsLayer {
                translationX = size.width + PeekGap.toPx()
                rotationZ = PeekRotationDegrees
                alpha = PeekAlpha * peek.visibility().coerceIn(0f, 1f)
            }
            .background(paper, PdfWorkspaceMetrics.pageShape)
    ) {
        val slot = peek.slot
        if (slot is PdfViewerPageSlot.Ready) {
            Image(
                bitmap = slot.bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/** How much of [page]'s peek shows: all of it while the page is settled, none from half a swipe on. */
internal fun PagerState.peekVisibility(page: Int): Float =
    pagePeekVisibility(getOffsetDistanceInPages(page))

/** [offsetInPages] is the page's distance from the settled position, in pages (0 = settled). */
internal fun pagePeekVisibility(offsetInPages: Float): Float = (1f - abs(offsetInPages) * 2f).coerceIn(0f, 1f)

internal const val PeekAlpha = 0.75f
internal const val PeekRotationDegrees = 3f
private val PeekGap = BeamUi.space12
