package com.rafaelpaula.beamdocs.signatures.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.drag
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChanged
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.policy.SignatureGrab
import com.rafaelpaula.beamdocs.signatures.policy.SignatureGrabPolicy
import com.rafaelpaula.beamdocs.signatures.policy.SignaturePageFrame
import com.rafaelpaula.beamdocs.signatures.policy.SignaturePlacementGestures
import kotlin.math.abs

/**
 * The one pointer handler of a placed signature. [SignatureGrabPolicy] decides at
 * touch-down whether the drag moves or resizes, and that decision holds until the
 * last finger lifts, so a move can never turn into a resize halfway through.
 *
 * The modifier must sit on the frame's hit rectangle, which is laid out at the
 * truncated origin of [SignatureGrabZones.touchBounds]; the touch-down position maps
 * back to the page the same way.
 *
 * [placement] and [canResize] are read on every event, because this pointer-input
 * scope outlives a single value. [onGrab] runs at touch-down - it selects the element -
 * and the gesture goes on as a move: an element that was not selected shows no resize
 * handle, so its corner must not resize it either.
 */
internal fun Modifier.signatureGrabGestures(
    frame: SignaturePageFrame,
    placement: () -> SignaturePlacement,
    canResize: () -> Boolean,
    minTouchPx: Float,
    handleInsetPx: Float,
    onGrab: () -> Unit,
    onPlacementChange: (SignaturePlacement) -> Unit
): Modifier = pointerInput(frame, minTouchPx, handleInsetPx) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val resizable = canResize()
        onGrab()
        val zones = SignatureGrabPolicy.zones(
            placement = placement(),
            frame = frame,
            minTouchPx = minTouchPx,
            handleInsetPx = handleInsetPx
        )
        val grab = zones.grabAt(
            x = zones.touchBounds.left.toInt() + down.position.x,
            y = zones.touchBounds.top.toInt() + down.position.y
        )
        when (if (resizable) grab else SignatureGrab.Move) {
            SignatureGrab.Move -> awaitMoveOrPinch { pan, zoom ->
                onPlacementChange(
                    SignaturePlacementGestures.transform(
                        placement = placement(),
                        frame = frame,
                        panX = pan.x,
                        panY = pan.y,
                        zoomChange = zoom
                    )
                )
            }

            SignatureGrab.Resize -> awaitHandleDrag(down.id) { drag ->
                onPlacementChange(
                    SignaturePlacementGestures.handleDrag(
                        placement = placement(),
                        frame = frame,
                        dragX = drag.x,
                        dragY = drag.y
                    )
                )
            }
        }
    }
}

/**
 * Drag to move and pinch to scale, with the same touch-slop rule as
 * `detectTransformGestures`: nothing moves until one finger or the pinch has
 * travelled past the slop, and from then on every change is consumed so the pager
 * underneath does not also turn the page.
 */
private suspend fun AwaitPointerEventScope.awaitMoveOrPinch(
    onTransform: (pan: Offset, zoom: Float) -> Unit
) {
    val touchSlop = viewConfiguration.touchSlop
    var zoom = 1f
    var pan = Offset.Zero
    var pastTouchSlop = false
    do {
        val event = awaitPointerEvent()
        if (event.changes.any { it.isConsumed }) break
        val zoomChange = event.calculateZoom()
        val panChange = event.calculatePan()
        if (!pastTouchSlop) {
            zoom *= zoomChange
            pan += panChange
            val zoomMotion = abs(1f - zoom) * event.calculateCentroidSize(useCurrent = false)
            pastTouchSlop = zoomMotion > touchSlop || pan.getDistance() > touchSlop
        }
        if (pastTouchSlop) {
            if (zoomChange != 1f || panChange != Offset.Zero) {
                onTransform(panChange, zoomChange)
            }
            event.changes.forEach { if (it.positionChanged()) it.consume() }
        }
    } while (event.changes.any { it.pressed })
}

/** One finger on the resize handle, reported the way `detectDragGestures` reports it. */
private suspend fun AwaitPointerEventScope.awaitHandleDrag(
    pointerId: PointerId,
    onDrag: (Offset) -> Unit
) {
    val start = awaitTouchSlopOrCancellation(pointerId) { change, overSlop ->
        change.consume()
        onDrag(overSlop)
    } ?: return
    drag(start.id) { change ->
        onDrag(change.positionChange())
        change.consume()
    }
}
