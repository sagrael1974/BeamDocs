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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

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
    // The paper's proportions: the content is laid out on the paper fitted into the box, and the
    // zoom keeps the paper, not the box, within its edges. Without one the content is the box.
    contentAspectRatio: Float? = null,
    contentAlignment: Alignment = Alignment.Center,
    // A gesture whose first down a child consumed (an element in the page overlay
    // took it) is the child's: the box neither zooms nor pans with any of its fingers.
    gestures: DocumentPageZoomGestures = DocumentPageZoomGestures.PinchAndDoubleTap,
    // While [keepScreenSize] says so, a narrower box draws the page larger instead of shrinking
    // what is on it, and [focus] - a rect of the page as fractions of its size - keeps its place
    // in the window. Both are read when the box is placed, in layout, so they describe the same
    // frame as the size: in the R6P spike a flag from composition reached a pager's page frames
    // late. R6b's composition-flag mutations did not reproduce that; layout stays the safe read.
    keepScreenSize: () -> Boolean = NeverKeepScreenSize,
    focus: () -> Rect? = NoPageFocus,
    content: @Composable BoxScope.() -> Unit
) {
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    val currentKeepScreenSize by rememberUpdatedState(keepScreenSize)
    val currentFocus by rememberUpdatedState(focus)
    val revealMargin = with(LocalDensity.current) { BeamUi.space16.toPx() }
    val onViewportPlaced: (LayoutCoordinates) -> Unit = { coordinates ->
        transformState.onViewportPlaced(
            size = coordinates.size,
            positionInWindow = coordinates.positionInWindow(),
            compensate = currentKeepScreenSize(),
            focus = currentFocus(),
            contentAspectRatio = contentAspectRatio,
            margin = revealMargin
        )
    }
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
            .onSizeChanged { size -> viewportSize = size }
            .onPlaced(onViewportPlaced)
            // An ancestor can move the box without placing it again; the next size change
            // keeps the focus where it is in the window, so the window position must be fresh.
            .onGloballyPositioned(onViewportPlaced)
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
                if (zoomable && transformState.canPan) {
                    Modifier.pointerInput(transformState, viewportSize, contentAspectRatio) {
                        awaitEachGesture { awaitPan(transformState, viewportSize, contentAspectRatio) }
                    }
                } else {
                    Modifier
                }
            ),
        contentAlignment = contentAlignment
    ) {
        val paperAspectRatio = contentAspectRatio?.takeIf { it.isFinite() && it > 0f }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = transformState.effectiveScale
                    scaleY = transformState.effectiveScale
                    translationX = transformState.offset.x
                    translationY = transformState.offset.y
                    rotationZ = transformState.rotationDegrees.toFloat()
                }
                // With a ratio the content lies on the paper, the rect the bounds are kept to;
                // the layer stays the box's size, so it still scales about the box's centre.
                .then(if (paperAspectRatio != null) Modifier.documentPaper(paperAspectRatio) else Modifier),
            contentAlignment = contentAlignment,
            content = content
        )
    }
}

/** The shared "never": a default lambda literal would make two equal configs unequal. */
val NeverKeepScreenSize: () -> Boolean = { false }

/** The shared "nothing to keep in place": see [NeverKeepScreenSize]. */
val NoPageFocus: () -> Rect? = { null }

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

private val PointerEvent.pressedPointerCount: Int
    get() = changes.count { it.pressed }

private const val MinimumPinchPointerCount = 2
