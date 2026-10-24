package com.rafaelpaula.beamdocs.signatures.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.drag
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.isOutOfBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChanged
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.policy.SignatureFrameMetrics
import com.rafaelpaula.beamdocs.signatures.policy.SignatureGrab
import com.rafaelpaula.beamdocs.signatures.policy.SignatureGrabPolicy
import com.rafaelpaula.beamdocs.signatures.policy.SignaturePageFrame
import com.rafaelpaula.beamdocs.signatures.policy.SignaturePlacementGestures
import kotlin.math.abs

/**
 * Who owns the gesture in progress on one page's overlay. It is decided once, at the
 * gesture's first down, and holds until the last finger lifts:
 *
 * - first finger on an element: the element owns every finger of the gesture, so a
 *   pinch scales the element even when the second finger lands beside it, and the
 *   page under it neither zooms nor pans (the element consumes that first down);
 * - first finger off the elements: the page owns it, and a finger that lands on an
 *   element later neither selects nor moves it.
 *
 * [signingPageGestures] records the first down before any element sees it; an element
 * frame claims the gesture only for that down. Plain fields, not snapshot state: only
 * the overlay's pointer handlers read and write them, on the main thread.
 */
internal class SigningGestureOwnership {
    private var firstPointer: PointerId? = null
    private var elementMove: ((pan: Offset, zoom: Float) -> Unit)? = null
    private var elementResize: ((drag: Offset) -> Unit)? = null

    fun begin(pointer: PointerId) {
        firstPointer = pointer
        elementMove = null
        elementResize = null
    }

    fun end() {
        firstPointer = null
        elementMove = null
        elementResize = null
    }

    /** True only for the down that started the gesture; any later finger belongs to its owner. */
    fun startsGesture(pointer: PointerId): Boolean = firstPointer == pointer

    /** An element took the gesture as a move: the overlay drives it with every finger on the page. */
    fun claimMove(onTransform: (pan: Offset, zoom: Float) -> Unit) {
        elementMove = onTransform
    }

    fun claimedMove(): ((pan: Offset, zoom: Float) -> Unit)? = elementMove

    /** An element took the gesture as a resize: the overlay drives it with the finger on the knob. */
    fun claimResize(onDrag: (drag: Offset) -> Unit) {
        elementResize = onDrag
    }

    fun claimedResize(): ((drag: Offset) -> Unit)? = elementResize
}

/**
 * The one pointer handler of a placed element. [SignatureGrabPolicy] decides at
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
 * handle, so its corner must not resize it either. Both a move and a resize are claimed
 * in [ownership] and driven by [signingPageGestures]: it sees the fingers that land
 * beside the element, and its coordinates are the page's. This frame's own would shift
 * under the finger as the element grows and its hit rectangle with it, so the knob
 * would fall behind the finger. [scale] is the page's zoom.
 */
internal fun Modifier.signatureGrabGestures(
    frame: SignaturePageFrame,
    ownership: SigningGestureOwnership,
    placement: () -> SignaturePlacement,
    canResize: () -> Boolean,
    metrics: SignatureFrameMetrics,
    onGrab: () -> Unit,
    onPlacementChange: (SignaturePlacement) -> Unit
): Modifier = pointerInput(frame, ownership, metrics) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        // A later finger of a gesture the page or another element already owns.
        if (!ownership.startsGesture(down.id)) return@awaitEachGesture
        down.consume()
        val resizable = canResize()
        onGrab()
        val zones = SignatureGrabPolicy.zones(
            placement = placement(),
            frame = frame,
            metrics = metrics
        )
        val hit = zones.hitBounds(selected = resizable)
        val grab = zones.grabAt(
            x = hit.left.toInt() + down.position.x,
            y = hit.top.toInt() + down.position.y
        )
        // Every step is applied to where the element was when the finger came down, with
        // all the movement so far. [placement] is only as new as the last recomposition,
        // and several pointer events can arrive before one, so adding each step to it
        // would drop all but the last of them and leave the element behind the finger.
        val start = placement()
        when (if (resizable) grab else SignatureGrab.Move) {
            SignatureGrab.Move -> {
                var pan = Offset.Zero
                var zoom = 1f
                ownership.claimMove { panChange, zoomChange ->
                    pan += panChange
                    zoom *= zoomChange
                    onPlacementChange(
                        SignaturePlacementGestures.transform(
                            placement = start,
                            frame = frame,
                            panX = pan.x,
                            panY = pan.y,
                            zoomChange = zoom
                        )
                    )
                }
            }

            SignatureGrab.Resize -> {
                var drag = Offset.Zero
                ownership.claimResize { dragChange ->
                    drag += dragChange
                    onPlacementChange(
                        SignaturePlacementGestures.handleDrag(
                            placement = start,
                            frame = frame,
                            dragX = drag.x,
                            dragY = drag.y
                        )
                    )
                }
            }
        }
    }
}

/**
 * The page overlay's own handler, on the box that holds the elements, so it sees every
 * finger on the page. It opens the gesture in [ownership] before the elements see the
 * first down, then runs whichever owner took it: an element's move with all fingers, an
 * element's resize with the finger on its knob, or the page's tap, reported as fractions
 * of the page. A page gesture leaves the first down unconsumed, so the zoomable page
 * around the overlay can take it as a pinch or a pan. An element's move or resize waits
 * for the touch slop on screen: [scale] is the page's zoom, and the overlay's coordinates
 * are the page's, so the slop is divided by it.
 */
internal fun Modifier.signingPageGestures(
    ownership: SigningGestureOwnership,
    scale: () -> Float,
    onPageTap: (PagePoint) -> Unit
): Modifier = pointerInput(ownership) {
    awaitEachGesture {
        val first = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        ownership.begin(first.id)
        try {
            // The same down again, now that the elements have seen it.
            val down = awaitPointerEvent(PointerEventPass.Main).changes.first { it.id == first.id }
            val elementMove = ownership.claimedMove()
            val elementResize = ownership.claimedResize()
            when {
                elementMove != null -> awaitMoveOrPinch(viewConfiguration.touchSlop / scale(), elementMove)
                elementResize != null -> awaitHandleDrag(first.id, viewConfiguration.touchSlop / scale(), elementResize)
                !down.isConsumed -> awaitPageTap(first.id)?.let { up ->
                    up.consume()
                    onPageTap(PagePoint(up.position.x / size.width, up.position.y / size.height))
                }
            }
        } finally {
            ownership.end()
        }
    }
}

/**
 * Drag to move and pinch to scale, with the same touch-slop rule as
 * `detectTransformGestures`: nothing moves until one finger or the pinch has
 * travelled past [touchSlop] (in page pixels), and from then on every change is
 * consumed so the pager underneath does not also turn the page.
 */
private suspend fun AwaitPointerEventScope.awaitMoveOrPinch(
    touchSlop: Float,
    onTransform: (pan: Offset, zoom: Float) -> Unit
) {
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

/**
 * The up of a one-finger tap on the page, or null when it is not one: a second finger
 * landed, the finger left the page, or something else - the pager, the page zoom -
 * consumed the touch.
 */
private suspend fun AwaitPointerEventScope.awaitPageTap(pointer: PointerId): PointerInputChange? {
    while (true) {
        val event = awaitPointerEvent()
        if (event.changes.any { it.id != pointer && it.pressed }) return null
        val change = event.changes.firstOrNull { it.id == pointer } ?: return null
        if (change.isConsumed || change.isOutOfBounds(size, extendedTouchPadding)) return null
        if (change.changedToUp()) return change
        // Consumed by an ancestor after this handler looked at it.
        if (awaitPointerEvent(PointerEventPass.Final).changes.any { it.isConsumed }) return null
    }
}

/**
 * One finger on the resize handle, reported the way `detectDragGestures` reports it, but
 * past [touchSlop] in page pixels: `awaitTouchSlopOrCancellation` would measure the
 * platform slop in the zoomed page's own pixels and ask for more finger travel the more
 * the page is zoomed.
 */
private suspend fun AwaitPointerEventScope.awaitHandleDrag(
    pointerId: PointerId,
    touchSlop: Float,
    onDrag: (Offset) -> Unit
) {
    var travel = Offset.Zero
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == pointerId } ?: return
        if (!change.pressed || change.isConsumed) return
        travel += change.positionChange()
        val distance = travel.getDistance()
        if (distance > touchSlop) {
            change.consume()
            onDrag(travel * ((distance - touchSlop) / distance))
            break
        }
    }
    drag(pointerId) { change ->
        onDrag(change.positionChange())
        change.consume()
    }
}
