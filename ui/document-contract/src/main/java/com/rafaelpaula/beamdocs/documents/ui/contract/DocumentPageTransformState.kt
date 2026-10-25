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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntSize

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

    val isZoomed: Boolean
        get() = scale > DocumentPageZoomDefaults.MinScale

    fun toggleZoom(tapOffset: Offset, viewportSize: IntSize, contentAspectRatio: Float? = null) {
        if (isZoomed) {
            resetZoom()
            return
        }

        scale = DocumentPageZoomDefaults.DoubleTapScale
        offset = initialZoomOffset(tapOffset, viewportSize)
            .coerceToBounds(viewportSize, scale, contentAspectRatio)
    }

    fun transform(
        centroid: Offset,
        pan: Offset,
        zoom: Float,
        viewportSize: IntSize,
        contentAspectRatio: Float? = null
    ) {
        if (viewportSize.width <= 0 || viewportSize.height <= 0) return

        val previousScale = scale
        val nextScale = (previousScale * zoom).coerceIn(
            DocumentPageZoomDefaults.MinScale,
            DocumentPageZoomDefaults.MaxScale
        )
        if (nextScale <= DocumentPageZoomDefaults.MinScale) {
            resetZoom()
            return
        }

        val scaleChange = nextScale / previousScale
        val viewportCenter = Offset(
            x = viewportSize.width / 2f,
            y = viewportSize.height / 2f
        )
        scale = nextScale
        offset = (
            offset * scaleChange +
                (centroid - viewportCenter) * (DocumentPageZoomDefaults.MinScale - scaleChange) +
                pan
            ).coerceToBounds(viewportSize, nextScale, contentAspectRatio)
    }

    fun pan(delta: Offset, viewportSize: IntSize, contentAspectRatio: Float? = null) {
        if (!isZoomed) return
        offset = (offset + delta).coerceToBounds(viewportSize, scale, contentAspectRatio)
    }

    fun rotateClockwise() {
        rotationDegrees = (rotationDegrees + QuarterTurnDegrees) % FullTurnDegrees
        if (!isZoomed) {
            offset = Offset.Zero
        }
    }

    /** Public reset used when gestures are disabled (e.g. entering in-place signing). */
    fun resetZoom() {
        scale = DocumentPageZoomDefaults.MinScale
        offset = Offset.Zero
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

private fun IntSize.fittedContentSize(contentAspectRatio: Float?): Size {
    val safeAspectRatio = contentAspectRatio
        ?.takeIf { it.isFinite() && it > 0f }
        ?: return Size(width.toFloat(), height.toFloat())
    if (width <= 0 || height <= 0) return Size.Zero

    val viewportWidth = width.toFloat()
    val viewportHeight = height.toFloat()
    val viewportAspectRatio = viewportWidth / viewportHeight
    return if (safeAspectRatio > viewportAspectRatio) {
        Size(width = viewportWidth, height = viewportWidth / safeAspectRatio)
    } else {
        Size(width = viewportHeight * safeAspectRatio, height = viewportHeight)
    }
}

private const val QuarterTurnDegrees = 90
private const val FullTurnDegrees = 360
