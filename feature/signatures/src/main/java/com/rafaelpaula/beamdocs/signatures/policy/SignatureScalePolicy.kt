package com.rafaelpaula.beamdocs.signatures.policy

import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement

/**
 * Keeps signature sizing consistent across gesture, restore and future precise
 * controls. Values are normalized against the displayed PDF page width.
 */
object SignatureScalePolicy {
    const val MIN_WIDTH_PERCENT = 0.18f
    const val MAX_WIDTH_PERCENT = 0.62f
    const val NUDGE_STEP_PERCENT = 0.005f

    /** Step for accessibility / precise move actions: 1% of the page per activation. */
    const val MOVE_STEP_PERCENT = 0.01f

    /**
     * One press of + multiplies the width by this, one press of − divides by it, so a short
     * text and a long line take the same relative step and − undoes + away from the bounds.
     * 10 % rather than 5 %: − / + are the drag-free resize (WCAG 2.2 SC 2.5.7), and doubling
     * a text should not take 14 presses (Rafael, 2026-10-24).
     */
    const val RESIZE_FACTOR = 1.10f

    /** A signature line on A4 is ~15mm of 297mm. Target for the default size, not a cap. */
    const val TARGET_HEIGHT_PERCENT = 0.055f

    /** Hard bound for tall/narrow ink (monograms, vertical scribbles). */
    const val MAX_HEIGHT_PERCENT = 0.30f

    /** Distance kept from every page edge. */
    const val SAFE_MARGIN_PERCENT = 0.04f

    // Placement used until the page aspect ratio and the signature bitmap are both
    // known. Single source for the seeded and the per-page fallback placement.
    const val DEFAULT_X_PERCENT = 0.32f
    const val DEFAULT_Y_PERCENT = 0.72f
    const val DEFAULT_WIDTH_PERCENT = 0.36f

    fun defaultPlacement(pageIndex: Int = 0): SignaturePlacement = SignaturePlacement(
        pageIndex = pageIndex,
        xPercent = DEFAULT_X_PERCENT,
        yPercent = DEFAULT_Y_PERCENT,
        widthPercent = DEFAULT_WIDTH_PERCENT
    )

    fun clampWidth(widthPercent: Float, bounds: StampSizeBounds = StampSizeBounds.Signature): Float {
        if (!widthPercent.isFinite()) return bounds.minWidthPercent
        return widthPercent.coerceIn(bounds.minWidthPercent, bounds.maxWidthPercent)
    }

    /**
     * Width clamp that also bounds the height the width implies. [MAX_HEIGHT_PERCENT]
     * is applied *after* the width range, so it wins over [MIN_WIDTH_PERCENT] for ink
     * so tall and narrow that the floor alone would still cover a third of the page.
     */
    fun clampWidthForPage(
        widthPercent: Float,
        signatureAspectRatio: Float,
        pageAspectRatio: Float,
        bounds: StampSizeBounds = StampSizeBounds.Signature
    ): Float {
        val width = if (widthPercent.isFinite()) {
            widthPercent.coerceIn(bounds.minWidthPercent, bounds.maxWidthPercent)
        } else {
            bounds.minWidthPercent
        }
        val widthPerHeight = safeAspect(signatureAspectRatio) / safeAspect(pageAspectRatio)
        val capped = minOf(width, bounds.maxHeightPercent * widthPerHeight)
        // The readability floor wins over the width range, but never past the page itself.
        return maxOf(capped, bounds.minHeightPercent * widthPerHeight).coerceAtMost(1f)
    }

    /**
     * Size a fresh placement by the height it should occupy rather than by width:
     * `widthPercent` alone does not bound how much of the page a signature covers,
     * and a tall scribble at the old 0.36 default took half the page.
     */
    fun defaultWidthPercent(
        signatureAspectRatio: Float,
        pageAspectRatio: Float,
        bounds: StampSizeBounds = StampSizeBounds.Signature
    ): Float =
        clampWidthForPage(
            widthPercent = bounds.targetHeightPercent * safeAspect(signatureAspectRatio) /
                safeAspect(pageAspectRatio),
            signatureAspectRatio = signatureAspectRatio,
            pageAspectRatio = pageAspectRatio,
            bounds = bounds
        )

    /** Height on the page, as a fraction of page height, of a box [widthPercent] wide. */
    fun heightPercent(widthPercent: Float, signatureAspectRatio: Float, pageAspectRatio: Float): Float =
        widthPercent * safeAspect(pageAspectRatio) / safeAspect(signatureAspectRatio)

    fun scaleWidth(
        widthPercent: Float,
        zoomChange: Float,
        bounds: StampSizeBounds = StampSizeBounds.Signature
    ): Float {
        if (!zoomChange.isFinite() || zoomChange <= 0f) return clampWidth(widthPercent, bounds)
        return clampWidth(widthPercent * zoomChange, bounds)
    }

    fun nudgePlacement(
        placement: SignaturePlacement,
        direction: SignatureNudgeDirection,
        signatureAspectRatio: Float,
        pageAspectRatio: Float,
        stepPercent: Float = NUDGE_STEP_PERCENT,
        bounds: StampSizeBounds = StampSizeBounds.Signature
    ): SignaturePlacement {
        val clamped = clampPlacement(
            placement = placement,
            signatureAspectRatio = signatureAspectRatio,
            pageAspectRatio = pageAspectRatio,
            bounds = bounds
        )
        val step = if (stepPercent.isFinite() && stepPercent > 0f) stepPercent else NUDGE_STEP_PERCENT
        return clampPlacement(
            placement = when (direction) {
                SignatureNudgeDirection.Up -> clamped.copy(yPercent = clamped.yPercent - step)
                SignatureNudgeDirection.Down -> clamped.copy(yPercent = clamped.yPercent + step)
                SignatureNudgeDirection.Left -> clamped.copy(xPercent = clamped.xPercent - step)
                SignatureNudgeDirection.Right -> clamped.copy(xPercent = clamped.xPercent + step)
            },
            signatureAspectRatio = signatureAspectRatio,
            pageAspectRatio = pageAspectRatio,
            bounds = bounds
        )
    }

    /**
     * One − or + step: the width times [factor], the top-left corner kept where it is, as the
     * knob drag keeps it. Width is clamped to the bounds and the position re-clamped, since a
     * larger element may need to shift back inside the page.
     */
    fun resizePlacement(
        placement: SignaturePlacement,
        factor: ResizeFactor,
        signatureAspectRatio: Float,
        pageAspectRatio: Float,
        bounds: StampSizeBounds = StampSizeBounds.Signature
    ): SignaturePlacement {
        val clamped = clampPlacement(
            placement = placement,
            signatureAspectRatio = signatureAspectRatio,
            pageAspectRatio = pageAspectRatio,
            bounds = bounds
        )
        val newWidth = clampWidthForPage(
            widthPercent = clamped.widthPercent * factor.value,
            signatureAspectRatio = signatureAspectRatio,
            pageAspectRatio = pageAspectRatio,
            bounds = bounds
        )
        return clampPlacement(
            placement = clamped.copy(widthPercent = newWidth),
            signatureAspectRatio = signatureAspectRatio,
            pageAspectRatio = pageAspectRatio,
            bounds = bounds
        )
    }

    /**
     * Whether − and + would still change the element's size. At a bound the control is off
     * rather than a button that does nothing; the bar and the accessibility actions both ask here.
     */
    fun resizeReach(
        placement: SignaturePlacement,
        signatureAspectRatio: Float,
        pageAspectRatio: Float,
        bounds: StampSizeBounds = StampSizeBounds.Signature
    ): ResizeReach {
        val width = clampWidthForPage(placement.widthPercent, signatureAspectRatio, pageAspectRatio, bounds)
        fun changes(factor: ResizeFactor) =
            resizePlacement(placement, factor, signatureAspectRatio, pageAspectRatio, bounds).widthPercent != width
        return ResizeReach(canGrow = changes(ResizeFactor.Grow), canShrink = changes(ResizeFactor.Shrink))
    }

    fun clampPlacement(
        placement: SignaturePlacement,
        signatureAspectRatio: Float,
        pageAspectRatio: Float,
        bounds: StampSizeBounds = StampSizeBounds.Signature
    ): SignaturePlacement {
        val widthPercent = clampWidthForPage(
            widthPercent = placement.widthPercent,
            signatureAspectRatio = signatureAspectRatio,
            pageAspectRatio = pageAspectRatio,
            bounds = bounds
        )
        val heightPercent =
            widthPercent * safeAspect(pageAspectRatio) / safeAspect(signatureAspectRatio)
        val horizontal = safeRange(widthPercent)
        val vertical = safeRange(heightPercent)
        return placement.copy(
            xPercent = placement.xPercent.takeIf { it.isFinite() }?.coerceIn(horizontal)
                ?: horizontal.start,
            yPercent = placement.yPercent.takeIf { it.isFinite() }?.coerceIn(vertical)
                ?: vertical.start,
            widthPercent = widthPercent
        )
    }

    /**
     * Allowed range for one axis: [SAFE_MARGIN_PERCENT] in from both page edges. A
     * signature too large for both margins keeps a proportionally smaller one instead
     * of producing an empty range, so the clamp always has somewhere to land.
     */
    private fun safeRange(extentPercent: Float): ClosedFloatingPointRange<Float> {
        val max = (1f - extentPercent).coerceAtLeast(0f)
        val margin = minOf(SAFE_MARGIN_PERCENT, max / 2f)
        return margin..(max - margin)
    }

    private fun safeAspect(aspectRatio: Float): Float =
        aspectRatio.takeIf { it.isFinite() && it > 0f } ?: 1f
}

/**
 * How small and large a stamp may get on the page, as fractions of page width and height. The
 * signature keeps the range it always had; a text line has no width range of its own, only the
 * readability floor and a height cap, so long text reaches the page width before it gets unreadable.
 */
data class StampSizeBounds(
    val minWidthPercent: Float,
    val maxWidthPercent: Float,
    val minHeightPercent: Float,
    val maxHeightPercent: Float,
    val targetHeightPercent: Float
) {
    companion object {
        val Signature = StampSizeBounds(
            minWidthPercent = SignatureScalePolicy.MIN_WIDTH_PERCENT,
            maxWidthPercent = SignatureScalePolicy.MAX_WIDTH_PERCENT,
            minHeightPercent = 0f,
            maxHeightPercent = SignatureScalePolicy.MAX_HEIGHT_PERCENT,
            targetHeightPercent = SignatureScalePolicy.TARGET_HEIGHT_PERCENT
        )

        /**
         * A text line's box includes the renderer's padding, so the glyphs are about three quarters
         * of it: the 1.2 % floor keeps text near 8 pt on A4 and the 1.8 % default near 11 pt.
         */
        val Text = StampSizeBounds(
            minWidthPercent = 0f,
            maxWidthPercent = 1f - 2 * SignatureScalePolicy.SAFE_MARGIN_PERCENT,
            minHeightPercent = 0.012f,
            maxHeightPercent = 0.12f,
            targetHeightPercent = 0.018f
        )
    }
}

/**
 * What one − or + press multiplies the width by. A type of its own, not a `Float`: the old
 * contract took a page-width delta in the same position, and a factor passed there must not compile.
 */
@JvmInline
value class ResizeFactor private constructor(val value: Float) {
    companion object {
        val Grow = ResizeFactor(SignatureScalePolicy.RESIZE_FACTOR)
        val Shrink = ResizeFactor(1f / SignatureScalePolicy.RESIZE_FACTOR)
    }
}

/** Which of − and + still change the element; false at the bound in that direction. */
data class ResizeReach(val canGrow: Boolean, val canShrink: Boolean)

enum class SignatureNudgeDirection {
    Up,
    Down,
    Left,
    Right
}
