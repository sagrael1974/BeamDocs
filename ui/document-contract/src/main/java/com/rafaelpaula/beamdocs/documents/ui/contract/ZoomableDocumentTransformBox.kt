package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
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

    private fun initialZoomOffset(tapOffset: Offset, viewportSize: IntSize): Offset {
        if (viewportSize.width <= 0 || viewportSize.height <= 0) return Offset.Zero
        val viewportCenter = Offset(
            x = viewportSize.width / 2f,
            y = viewportSize.height / 2f
        )
        return (viewportCenter - tapOffset) *
            (DocumentPageZoomDefaults.DoubleTapScale - DocumentPageZoomDefaults.MinScale)
    }

    private fun Offset.coerceToBounds(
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
}

/** Which gestures zoom a page. */
enum class DocumentPageZoomGestures {
    /** The page stays fixed, and any zoom is reset. */
    Off,

    /**
     * Two fingers zoom and, once zoomed, one finger pans; no double tap, so a single tap is
     * reported at once instead of after the double-tap timeout. The Fill and Sign editor, where
     * a tap places an element. Leaving this mode resets the zoom.
     */
    PinchOnly,

    /** As [PinchOnly], and a double tap toggles the zoom. The ordinary document viewer. */
    PinchAndDoubleTap
}

@Composable
fun ZoomableDocumentTransformBox(
    transformState: DocumentPageTransformState,
    modifier: Modifier = Modifier,
    contentAspectRatio: Float? = null,
    contentAlignment: Alignment = Alignment.Center,
    // A gesture whose first down a child consumed (an element in the page overlay
    // took it) is the child's: the box neither zooms nor pans with any of its fingers.
    gestures: DocumentPageZoomGestures = DocumentPageZoomGestures.PinchAndDoubleTap,
    content: @Composable BoxScope.() -> Unit
) {
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    val previousGestures = remember { GesturesHolder(gestures) }
    LaunchedEffect(gestures) {
        val leftPinchOnly = previousGestures.value == DocumentPageZoomGestures.PinchOnly &&
            gestures != DocumentPageZoomGestures.PinchOnly
        if (gestures == DocumentPageZoomGestures.Off || leftPinchOnly) transformState.resetZoom()
        previousGestures.value = gestures
    }
    val zoomable = gestures != DocumentPageZoomGestures.Off
    Box(
        modifier = modifier
            .onSizeChanged { size ->
                viewportSize = size
                // A smaller viewport (the keyboard shrinking the page) must not leave the
                // zoomed page beyond its edges; the scale itself stays.
                transformState.pan(Offset.Zero, size, contentAspectRatio)
            }
            .then(
                if (gestures == DocumentPageZoomGestures.PinchAndDoubleTap) {
                    Modifier.pointerInput(transformState, viewportSize, contentAspectRatio) {
                        detectTapGestures(
                            onDoubleTap = { tapOffset ->
                                transformState.toggleZoom(tapOffset, viewportSize, contentAspectRatio)
                            }
                        )
                    }
                } else {
                    Modifier
                }
            )
            .then(
                if (zoomable) {
                    Modifier.pointerInput(transformState, viewportSize, contentAspectRatio) {
                        awaitEachGesture { awaitPinch(transformState, viewportSize, contentAspectRatio) }
                    }
                } else {
                    Modifier
                }
            )
            .then(
                if (zoomable && transformState.isZoomed) {
                    Modifier.pointerInput(transformState, viewportSize, contentAspectRatio) {
                        awaitEachGesture { awaitPan(transformState, viewportSize, contentAspectRatio) }
                    }
                } else {
                    Modifier
                }
            ),
        contentAlignment = contentAlignment
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = transformState.scale
                    scaleY = transformState.scale
                    translationX = transformState.offset.x
                    translationY = transformState.offset.y
                    rotationZ = transformState.rotationDegrees.toFloat()
                },
            contentAlignment = contentAlignment,
            content = content
        )
    }
}

/** The mode of the last composition, read when the mode changes; not state of its own. */
private class GesturesHolder(var value: DocumentPageZoomGestures)

/** Two fingers zoom the page about their centroid. */
private suspend fun AwaitPointerEventScope.awaitPinch(
    transformState: DocumentPageTransformState,
    viewportSize: IntSize,
    contentAspectRatio: Float?
) {
    if (awaitFirstDown(requireUnconsumed = false).isConsumed) return
    do {
        val event = awaitPointerEvent()
        if (event.pressedPointerCount >= MinimumPinchPointerCount) {
            val zoom = event.calculateZoom()
            val pan = event.calculatePan()
            if (zoom != 1f || pan != Offset.Zero) {
                transformState.transform(
                    centroid = event.calculateCentroid(),
                    pan = pan,
                    zoom = zoom,
                    viewportSize = viewportSize,
                    contentAspectRatio = contentAspectRatio
                )
                event.changes.forEach { it.consume() }
            }
        }
    } while (event.changes.any { it.pressed })
}

/**
 * One finger pans a zoomed page. Past the touch slop the page jumps to the finger, slop
 * included, and then follows it exactly.
 */
private suspend fun AwaitPointerEventScope.awaitPan(
    transformState: DocumentPageTransformState,
    viewportSize: IntSize,
    contentAspectRatio: Float?
) {
    val down = awaitFirstDown(requireUnconsumed = false)
    if (down.isConsumed) return
    val start = awaitTouchSlopOrCancellation(down.id) { change, _ ->
        change.consume()
        transformState.pan(change.position - down.position, viewportSize, contentAspectRatio)
    } ?: return
    drag(start.id) { change ->
        // Read before consuming: a consumed change reports no movement.
        val delta = change.positionChange()
        change.consume()
        transformState.pan(delta, viewportSize, contentAspectRatio)
    }
}

object DocumentPageZoomDefaults {
    const val MinScale = 1f
    const val MaxScale = 4f
    const val DoubleTapScale = 2f
}

private val PointerEvent.pressedPointerCount: Int
    get() = changes.count { it.pressed }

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

private const val MinimumPinchPointerCount = 2
private const val QuarterTurnDegrees = 90
private const val FullTurnDegrees = 360
