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

/**
 * Where a placed signature answers a touch, in page pixels: [signature] is the drawn
 * image, [handle] the part that resizes, and [touchBounds] everything that answers at
 * all, which the frame lays out as its hit rectangle.
 */
data class SignatureGrabZones(
    val signature: SignatureTouchRect,
    val handle: SignatureTouchRect,
    val touchBounds: SignatureTouchRect
) {
    /** Only the handle resizes; every other point of [touchBounds] moves. */
    fun grabAt(x: Float, y: Float): SignatureGrab =
        if (handle.contains(x, y)) SignatureGrab.Resize else SignatureGrab.Move
}

/**
 * Decides move or resize for a drag on a placed signature. A default signature is only
 * about 29 dp tall, so any resize area laid over the image leaves nothing to move it
 * by. Move therefore owns the whole image, grown to at least [minTouchPx] on each
 * axis, and resize owns one [minTouchPx] square that overlaps the image only by the
 * corner under the handle knob and extends outward from it.
 *
 * Both areas are cut to the page, because the page cell clips touches as well as
 * pixels. At the bottom-end page edge the outward part of the handle disappears and
 * only the corner under the knob still resizes. That is deliberate: a signature at
 * the edge must stay movable, and it can still be resized with the − / + controls or
 * a pinch.
 */
object SignatureGrabPolicy {

    fun zones(
        placement: SignaturePlacement,
        frame: SignaturePageFrame,
        minTouchPx: Float,
        handleInsetPx: Float
    ): SignatureGrabZones {
        val left = frame.widthPx * placement.xPercent
        val top = frame.heightPx * placement.yPercent
        val width = frame.widthPx * placement.widthPercent
        val height = width / frame.signatureAspectRatio
        val signature = SignatureTouchRect(left, top, left + width, top + height)

        val growX = ((minTouchPx - width) / 2f).coerceAtLeast(0f)
        val growY = ((minTouchPx - height) / 2f).coerceAtLeast(0f)
        val move = SignatureTouchRect(
            left = signature.left - growX,
            top = signature.top - growY,
            right = signature.right + growX,
            bottom = signature.bottom + growY
        )
        // A very flat signature is shorter than the inset itself; capping the inset at
        // half of each side keeps most of the image movable.
        val inset = minOf(handleInsetPx, width / 2f, height / 2f)
        val handleLeft = signature.right - inset
        val handleTop = signature.bottom - inset
        val handle = SignatureTouchRect(
            left = handleLeft,
            top = handleTop,
            right = handleLeft + minTouchPx,
            bottom = handleTop + minTouchPx
        )
        val touchBounds = SignatureTouchRect(
            left = minOf(move.left, handle.left),
            top = minOf(move.top, handle.top),
            right = maxOf(move.right, handle.right),
            bottom = maxOf(move.bottom, handle.bottom)
        )
        return SignatureGrabZones(
            signature = signature,
            handle = handle.clampedTo(frame),
            touchBounds = touchBounds.clampedTo(frame)
        )
    }

    private fun SignatureTouchRect.clampedTo(frame: SignaturePageFrame) = SignatureTouchRect(
        left = left.coerceIn(0f, frame.widthPx),
        top = top.coerceIn(0f, frame.heightPx),
        right = right.coerceIn(0f, frame.widthPx),
        bottom = bottom.coerceIn(0f, frame.heightPx)
    )
}
