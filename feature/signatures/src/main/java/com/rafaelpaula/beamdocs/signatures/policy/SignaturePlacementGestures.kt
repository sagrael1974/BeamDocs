package com.rafaelpaula.beamdocs.signatures.policy

import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import kotlin.math.abs

/**
 * The displayed page rectangle a placement is expressed against, plus the aspect
 * ratio of the stamp drawn into it and the size range that stamp may take. Both
 * signing surfaces (the standalone pager page and the in-place viewer overlay)
 * describe their page cell with this, so the gesture math below never has to know
 * which one it is serving.
 */
data class SignaturePageFrame(
    val widthPx: Float,
    val heightPx: Float,
    val signatureAspectRatio: Float,
    val bounds: StampSizeBounds = StampSizeBounds.Signature
)

/**
 * Turns a pointer gesture into the next [SignaturePlacement]. This is the single
 * implementation of "where does the signature end up" for both signing surfaces;
 * previously the standalone page and the in-place overlay each carried their own
 * copy of it. Scaling delegates to [SignatureScalePolicy], so the size bounds stay
 * in one place too.
 *
 * Every result is clamped to the page: the signature can touch an edge but never
 * leaves the frame, and a signature wider than the page collapses to offset zero
 * rather than to a negative coordinate.
 */
object SignaturePlacementGestures {

    /** Drag to move plus pinch to scale, as reported by `detectTransformGestures`. */
    fun transform(
        placement: SignaturePlacement,
        frame: SignaturePageFrame,
        panX: Float,
        panY: Float,
        zoomChange: Float
    ): SignaturePlacement {
        val oldWidth = frame.widthPx * placement.widthPercent
        val oldHeight = oldWidth / frame.signatureAspectRatio
        val newWidthPercent = SignatureScalePolicy.scaleWidth(
            widthPercent = placement.widthPercent,
            zoomChange = zoomChange,
            bounds = frame.bounds
        )
        val newWidth = frame.widthPx * newWidthPercent
        val newHeight = newWidth / frame.signatureAspectRatio
        // Pinching keeps the signature centred on itself, so half of the size change
        // is taken off the origin before the pan is applied.
        val newX = frame.widthPx * placement.xPercent + panX - (newWidth - oldWidth) / 2f
        val newY = frame.heightPx * placement.yPercent + panY - (newHeight - oldHeight) / 2f
        return placement.withClampedOffset(
            frame = frame,
            xPx = newX,
            yPx = newY,
            widthPercent = newWidthPercent
        )
    }

    /**
     * Dragging the resize handle at the bottom-end corner: the top-left corner stays
     * pinned, so the signature grows toward the finger.
     */
    fun handleDrag(
        placement: SignaturePlacement,
        frame: SignaturePageFrame,
        dragX: Float,
        dragY: Float
    ): SignaturePlacement {
        val oldWidth = frame.widthPx * placement.widthPercent
        // The drag is one-dimensional for the user; follow whichever axis they moved
        // further, converted to a width delta so the aspect ratio is preserved.
        val verticalDelta = dragY * frame.signatureAspectRatio
        val sizeDelta = if (abs(dragX) >= abs(verticalDelta)) dragX else verticalDelta
        val newWidthPercent = SignatureScalePolicy.clampWidth(
            (oldWidth + sizeDelta) / frame.widthPx,
            frame.bounds
        )
        return placement.withClampedOffset(
            frame = frame,
            xPx = frame.widthPx * placement.xPercent,
            yPx = frame.heightPx * placement.yPercent,
            widthPercent = newWidthPercent
        )
    }

    private fun SignaturePlacement.withClampedOffset(
        frame: SignaturePageFrame,
        xPx: Float,
        yPx: Float,
        widthPercent: Float
    ): SignaturePlacement {
        val width = frame.widthPx * widthPercent
        val height = width / frame.signatureAspectRatio
        val clampedX = xPx.coerceIn(0f, (frame.widthPx - width).coerceAtLeast(0f))
        val clampedY = yPx.coerceIn(0f, (frame.heightPx - height).coerceAtLeast(0f))
        return copy(
            xPercent = clampedX / frame.widthPx,
            yPercent = clampedY / frame.heightPx,
            widthPercent = widthPercent
        )
    }
}
