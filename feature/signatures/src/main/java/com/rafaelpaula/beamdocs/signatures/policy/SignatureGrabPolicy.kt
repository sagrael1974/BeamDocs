package com.rafaelpaula.beamdocs.signatures.policy

import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement

/** What a drag does to the signature. Decided once, where the finger comes down. */
enum class SignatureGrab {
    Move,
    Resize
}

/** An axis-aligned rectangle in page pixels. */
data class SignatureTouchRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top

    fun contains(x: Float, y: Float): Boolean = x in left..right && y in top..bottom
}

/** The resize knob's disc, in page pixels. */
data class SignatureKnob(
    val centerX: Float,
    val centerY: Float,
    val radius: Float
) {
    fun contains(x: Float, y: Float): Boolean {
        val dx = x - centerX
        val dy = y - centerY
        return dx * dx + dy * dy <= radius * radius
    }
}

/**
 * The sizes of a selected element's frame, in page pixels. Each one is a fixed
 * distance on the screen divided by the page's zoom, so it looks and answers the
 * same at any zoom: the minimum touch target, the gap between the element and its
 * drawn frame, and the knob's outer radius.
 */
data class SignatureFrameMetrics(
    val minTouchPx: Float,
    val framePaddingPx: Float,
    val knobRadiusPx: Float
)

/**
 * Where a placed element is drawn and where it answers a touch, in page pixels:
 * [signature] is the drawn image, [selection] the frame drawn around it, [knob] the
 * drawn resize knob, [handle] the knob's touch area, [moveBounds] the image grown to the
 * touch target, and [touchBounds] everything a selected element answers with.
 */
data class SignatureGrabZones(
    val signature: SignatureTouchRect,
    val selection: SignatureTouchRect,
    val knob: SignatureKnob,
    val handle: SignatureTouchRect,
    val moveBounds: SignatureTouchRect,
    val touchBounds: SignatureTouchRect
) {
    /**
     * The frame's hit rectangle. An element that is not selected shows neither frame nor
     * knob, so it answers only across [moveBounds] and leaves the page around it free
     * for a tap that places the next element.
     */
    fun hitBounds(selected: Boolean): SignatureTouchRect = if (selected) touchBounds else moveBounds

    /**
     * The drawn knob always resizes, the image itself always moves, and the rest of
     * the knob's touch area resizes; every other point of [touchBounds] moves.
     */
    fun grabAt(x: Float, y: Float): SignatureGrab = when {
        knob.contains(x, y) -> SignatureGrab.Resize
        signature.contains(x, y) -> SignatureGrab.Move
        handle.contains(x, y) -> SignatureGrab.Resize
        else -> SignatureGrab.Move
    }
}

/**
 * The one geometry of a placed element's frame: what is drawn and what answers a
 * touch both come from [zones], so the knob resizes exactly where it is seen.
 *
 * The frame is drawn [SignatureFrameMetrics.framePaddingPx] outside the image, and
 * the knob sits beyond its bottom-end corner, clear of the image: a short text such
 * as "Te" is smaller than the knob, which used to hide it. The image therefore moves
 * from every point, and the knob owns a [SignatureFrameMetrics.minTouchPx] square
 * around itself, outside the image. A small image's move area is grown to at least
 * the touch target on each axis.
 *
 * Everything is kept on the page, because the page cell clips touches as well as
 * pixels. An element at the bottom-end page edge has no room for the knob beyond its
 * corner, so the knob moves inward until it is whole again and covers that corner of
 * the image. That is deliberate: a knob that is drawn must also resize, and the rest
 * of the image still moves it.
 */
object SignatureGrabPolicy {

    /**
     * How many knob radii the knob's centre sits beyond the image's corner, on each
     * axis. Anything above 1/√2 keeps the disc off the image; the frame's own corner
     * still falls inside the disc, so the knob reads as part of the frame.
     */
    private const val KNOB_OFFSET_RADII = 0.8f

    fun zones(
        placement: SignaturePlacement,
        frame: SignaturePageFrame,
        metrics: SignatureFrameMetrics
    ): SignatureGrabZones {
        val left = frame.widthPx * placement.xPercent
        val top = frame.heightPx * placement.yPercent
        val width = frame.widthPx * placement.widthPercent
        val height = width / frame.signatureAspectRatio
        val signature = SignatureTouchRect(left, top, left + width, top + height)

        val minTouchPx = metrics.minTouchPx
        val growX = ((minTouchPx - width) / 2f).coerceAtLeast(0f)
        val growY = ((minTouchPx - height) / 2f).coerceAtLeast(0f)
        val move = signature.inflated(growX, growY)
        val selection = signature.inflated(metrics.framePaddingPx, metrics.framePaddingPx)

        val radius = metrics.knobRadiusPx
        val offset = radius * KNOB_OFFSET_RADII
        val knob = SignatureKnob(
            centerX = minOf(signature.right + offset, frame.widthPx - radius).coerceAtLeast(0f),
            centerY = minOf(signature.bottom + offset, frame.heightPx - radius).coerceAtLeast(0f),
            radius = radius
        )
        val handle = SignatureTouchRect(
            left = knob.centerX - minTouchPx / 2f,
            top = knob.centerY - minTouchPx / 2f,
            right = knob.centerX + minTouchPx / 2f,
            bottom = knob.centerY + minTouchPx / 2f
        )
        val touchBounds = SignatureTouchRect(
            left = minOf(move.left, selection.left, handle.left),
            top = minOf(move.top, selection.top, handle.top),
            right = maxOf(move.right, selection.right, handle.right),
            bottom = maxOf(move.bottom, selection.bottom, handle.bottom)
        )
        return SignatureGrabZones(
            signature = signature,
            selection = selection.clampedTo(frame),
            knob = knob,
            handle = handle.clampedTo(frame),
            moveBounds = move.clampedTo(frame),
            touchBounds = touchBounds.clampedTo(frame)
        )
    }

    private fun SignatureTouchRect.inflated(dx: Float, dy: Float) = SignatureTouchRect(
        left = left - dx,
        top = top - dy,
        right = right + dx,
        bottom = bottom + dy
    )

    private fun SignatureTouchRect.clampedTo(frame: SignaturePageFrame) = SignatureTouchRect(
        left = left.coerceIn(0f, frame.widthPx),
        top = top.coerceIn(0f, frame.heightPx),
        right = right.coerceIn(0f, frame.widthPx),
        bottom = bottom.coerceIn(0f, frame.heightPx)
    )
}
