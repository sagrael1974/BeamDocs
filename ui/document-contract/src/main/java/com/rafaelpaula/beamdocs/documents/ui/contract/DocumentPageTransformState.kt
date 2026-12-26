package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize

@Composable
fun rememberDocumentPageTransformState(key: Any? = null): DocumentPageTransformState =
    remember(key) { DocumentPageTransformState() }

@Stable
class DocumentPageTransformState {
    var scale by mutableFloatStateOf(DocumentPageZoomDefaults.MinScale)
        private set
    var offset by mutableStateOf(Offset.Zero)
        private set
    var rotationDegrees by mutableIntStateOf(0)
        private set

    /**
     * How much larger the page is drawn to make up for a viewport the keyboard made smaller, so
     * what is on it keeps its size on screen; 1 wherever the host does not ask for it. [scale]
     * stays the user's own zoom, and its limits apply to it alone.
     */
    var layoutCompensation by mutableFloatStateOf(DocumentPageZoomDefaults.MinScale)
        private set
    private var restingWidth = 0f
    private var lastViewport = IntSize.Zero
    private var lastPosition = Offset.Zero
    private var lastContentAspectRatio: Float? = null

    /** What the page is drawn at: the user's zoom times the compensation. */
    val effectiveScale: Float
        get() = scale * layoutCompensation

    val isZoomed: Boolean
        get() = scale > DocumentPageZoomDefaults.MinScale

    /** A page drawn larger than its viewport pans, zoomed by the user or compensated. */
    val canPan: Boolean
        get() = effectiveScale > DocumentPageZoomDefaults.MinScale

    /**
     * The part of a window of [windowSize] the paper of [contentAspectRatio] covers. That is all of it,
     * except while a compensated page is narrower than a window that keeps all its room (R6c): then the
     * window shows beside the paper. Read in layout or drawing, like the scale and offset it comes from.
     */
    fun paperInWindow(windowSize: IntSize, contentAspectRatio: Float): Rect =
        pageRectOnScreen(WholePage, windowSize, contentAspectRatio, effectiveScale, offset)
            .intersect(Rect(0f, 0f, windowSize.width.toFloat(), windowSize.height.toFloat()))

    fun toggleZoom(tapOffset: Offset, viewportSize: IntSize, contentAspectRatio: Float? = null) {
        if (isZoomed) {
            resetZoom()
            return
        }

        scale = DocumentPageZoomDefaults.DoubleTapScale
        offset = initialZoomOffset(tapOffset, viewportSize)
            .coerceToBounds(viewportSize, effectiveScale, contentAspectRatio)
    }

    /**
     * The page's box was placed at [size] and [positionInWindow]. Without [compensate], and with
     * no compensation left over, a new size only keeps the zoomed page within its edges; the
     * scale stays, as before R6. With it, the page is drawn larger by as much as the paper in the
     * box is narrower than before compensation started, and [focus] - a rect of the page as
     * fractions of its size, the centre without one - keeps its place in the window, moved only
     * as far as it takes to show it [margin] inside the box.
     *
     * A move alone (a pager swipe) leaves the page as it is, and so does a new [focus] at the
     * same size: typing does not move the page.
     */
    fun onViewportPlaced(
        size: IntSize,
        positionInWindow: Offset,
        compensate: Boolean,
        focus: Rect?,
        contentAspectRatio: Float? = null,
        margin: Float = 0f
    ) {
        if (size.width <= 0 || size.height <= 0) return
        val previous = lastViewport
        val previousPosition = lastPosition
        lastViewport = size
        lastPosition = positionInWindow
        lastContentAspectRatio = contentAspectRatio
        if (size == previous) return
        // The paper's width, not the box's: a compensated box keeps the tray's width (R6c) while
        // the paper in it narrows.
        val pageWidth = size.fittedContentSize(contentAspectRatio).width
        if (!compensate) restingWidth = pageWidth
        val nextCompensation = if (compensate && restingWidth > 0f && pageWidth > 0f) {
            (restingWidth / pageWidth).coerceAtLeast(DocumentPageZoomDefaults.MinScale)
        } else {
            DocumentPageZoomDefaults.MinScale
        }
        val keepsPlace = previous.width > 0 && previous.height > 0 &&
            (nextCompensation > DocumentPageZoomDefaults.MinScale || layoutCompensation > DocumentPageZoomDefaults.MinScale)
        if (!keepsPlace) {
            layoutCompensation = nextCompensation
            offset = offset.coerceToBounds(size, effectiveScale, contentAspectRatio)
            return
        }
        val bounds = focus ?: PageCentre
        val centreInWindow = pageRectOnScreen(bounds, previous, contentAspectRatio, effectiveScale, offset).center +
            previousPosition
        layoutCompensation = nextCompensation
        offset = offsetKeepingInPlace(
            bounds = bounds,
            centre = centreInWindow - positionInWindow,
            viewportSize = size,
            contentAspectRatio = contentAspectRatio,
            drawnScale = effectiveScale,
            margin = margin
        )
    }

    fun transform(
        centroid: Offset,
        pan: Offset,
        zoom: Float,
        viewportSize: IntSize,
        contentAspectRatio: Float? = null
    ) {
        if (viewportSize.width <= 0 || viewportSize.height <= 0) return

        val previousEffectiveScale = effectiveScale
        val nextScale = (scale * zoom).coerceIn(
            DocumentPageZoomDefaults.MinScale,
            DocumentPageZoomDefaults.MaxScale
        )
        if (nextScale <= DocumentPageZoomDefaults.MinScale &&
            layoutCompensation <= DocumentPageZoomDefaults.MinScale
        ) {
            resetZoom()
            return
        }

        val nextEffectiveScale = nextScale * layoutCompensation
        val scaleChange = nextEffectiveScale / previousEffectiveScale
        val viewportCenter = Offset(
            x = viewportSize.width / 2f,
            y = viewportSize.height / 2f
        )
        scale = nextScale
        offset = (
            offset * scaleChange +
                (centroid - viewportCenter) * (DocumentPageZoomDefaults.MinScale - scaleChange) +
                pan
            ).coerceToBounds(viewportSize, nextEffectiveScale, contentAspectRatio)
    }

    fun pan(delta: Offset, viewportSize: IntSize, contentAspectRatio: Float? = null) {
        if (!canPan) return
        offset = (offset + delta).coerceToBounds(viewportSize, effectiveScale, contentAspectRatio)
    }

    fun rotateClockwise() {
        rotationDegrees = (rotationDegrees + QuarterTurnDegrees) % FullTurnDegrees
        if (!canPan) {
            offset = Offset.Zero
        }
    }

    /**
     * Public reset used when gestures are disabled (e.g. entering in-place signing). The user's
     * zoom goes; a compensated page stays as large and is only kept within its edges.
     */
    fun resetZoom() {
        scale = DocumentPageZoomDefaults.MinScale
        offset = offset.coerceToBounds(lastViewport, effectiveScale, lastContentAspectRatio)
    }
}

object DocumentPageZoomDefaults {
    const val MinScale = 1f
    const val MaxScale = 4f
    const val DoubleTapScale = 2f
}

/** Where a double tap at [tapOffset] puts the page once it is zoomed to the double-tap scale. */
internal fun initialZoomOffset(tapOffset: Offset, viewportSize: IntSize): Offset {
    if (viewportSize.width <= 0 || viewportSize.height <= 0) return Offset.Zero
    val viewportCenter = Offset(
        x = viewportSize.width / 2f,
        y = viewportSize.height / 2f
    )
    return (viewportCenter - tapOffset) *
        (DocumentPageZoomDefaults.DoubleTapScale - DocumentPageZoomDefaults.MinScale)
}

/** [this] offset, kept so that a page drawn at [currentScale] never leaves its viewport. */
internal fun Offset.coerceToBounds(
    viewportSize: IntSize,
    currentScale: Float,
    contentAspectRatio: Float?
): Offset {
    if (
        currentScale <= DocumentPageZoomDefaults.MinScale ||
        viewportSize.width <= 0 ||
        viewportSize.height <= 0
    ) {
        return Offset.Zero
    }
    val fittedContentSize = viewportSize.fittedContentSize(contentAspectRatio)
    val maxX = ((fittedContentSize.width * currentScale - viewportSize.width) / 2f).coerceAtLeast(0f)
    val maxY = ((fittedContentSize.height * currentScale - viewportSize.height) / 2f).coerceAtLeast(0f)
    return Offset(
        x = x.coerceIn(-maxX, maxX),
        y = y.coerceIn(-maxY, maxY)
    )
}

/**
 * The page within a viewport of this size: all of it, or the paper of [contentAspectRatio]
 * fitted into it, in the whole pixels [documentPaper] lays it out at.
 */
internal fun IntSize.fittedContentSize(contentAspectRatio: Float?): Size {
    val safeAspectRatio = contentAspectRatio
        ?.takeIf { it.isFinite() && it > 0f }
        ?: return Size(width.toFloat(), height.toFloat())
    return fittedPageSize(width, height, safeAspectRatio).toSize()
}

private const val QuarterTurnDegrees = 90
private const val FullTurnDegrees = 360
