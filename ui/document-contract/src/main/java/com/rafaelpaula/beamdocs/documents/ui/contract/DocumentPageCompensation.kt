package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize

/*
 * The geometry of keeping a rect of the page in place while the keyboard resizes the page's
 * box (Fill and Sign R6b). Page rects are fractions of the page; screen rects are pixels of
 * the box, as [ZoomableDocumentTransformBox] draws them: scaled about the box's centre, then
 * offset. The page's rotation is left out: the editor, the only host that compensates, never
 * rotates it.
 */

/** The centre of the page, kept in place when the host names nothing to keep. */
internal val PageCentre = Rect(HalfFraction, HalfFraction, HalfFraction, HalfFraction)

/** All of the page. */
internal val WholePage = Rect(0f, 0f, 1f, 1f)

/** Where the page rect [bounds] is drawn in a box of [viewportSize] at [drawnScale] and [offset]. */
internal fun pageRectOnScreen(
    bounds: Rect,
    viewportSize: IntSize,
    contentAspectRatio: Float?,
    drawnScale: Float,
    offset: Offset
): Rect {
    val page = viewportSize.fittedContentSize(contentAspectRatio)
    val centre = Offset(viewportSize.width / 2f, viewportSize.height / 2f)
    fun drawn(x: Float, y: Float): Offset =
        centre + Offset((x - HalfFraction) * page.width, (y - HalfFraction) * page.height) * drawnScale + offset
    return Rect(drawn(bounds.left, bounds.top), drawn(bounds.right, bounds.bottom))
}

/**
 * The offset that draws [bounds] centred on [centre] of the box, moved by as little as it takes
 * to show it [margin] inside the box, and never so far that the page leaves the box.
 */
internal fun offsetKeepingInPlace(
    bounds: Rect,
    centre: Offset,
    viewportSize: IntSize,
    contentAspectRatio: Float?,
    drawnScale: Float,
    margin: Float
): Offset {
    val unmoved = pageRectOnScreen(bounds, viewportSize, contentAspectRatio, drawnScale, Offset.Zero)
    val anchored = centre - unmoved.center
    val reveal = revealShift(unmoved.translate(anchored), viewportSize, margin)
    return (anchored + reveal).coerceToBounds(viewportSize, drawnScale, contentAspectRatio)
}

/**
 * The smallest move that brings [rect] [margin] inside a box of [viewportSize]. A rect larger
 * than that window is moved only until it covers the window, so as much of it shows as can.
 */
internal fun revealShift(rect: Rect, viewportSize: IntSize, margin: Float): Offset = Offset(
    x = axisShift(rect.left, rect.right, margin, viewportSize.width - margin),
    y = axisShift(rect.top, rect.bottom, margin, viewportSize.height - margin)
)

private fun axisShift(start: Float, end: Float, windowStart: Float, windowEnd: Float): Float = when {
    windowEnd <= windowStart -> 0f
    end - start <= windowEnd - windowStart -> when {
        start < windowStart -> windowStart - start
        end > windowEnd -> windowEnd - end
        else -> 0f
    }
    start > windowStart -> windowStart - start
    end < windowEnd -> windowEnd - end
    else -> 0f
}

private const val HalfFraction = 0.5f
