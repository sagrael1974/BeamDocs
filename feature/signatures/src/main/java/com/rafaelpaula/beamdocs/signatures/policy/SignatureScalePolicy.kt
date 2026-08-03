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

    /** Step for accessibility / precise resize actions: 2% of page width per activation. */
    const val RESIZE_STEP_PERCENT = 0.02f

    fun clampWidth(widthPercent: Float): Float {
        if (!widthPercent.isFinite()) return MIN_WIDTH_PERCENT
        return widthPercent.coerceIn(MIN_WIDTH_PERCENT, MAX_WIDTH_PERCENT)
    }

    fun scaleWidth(widthPercent: Float, zoomChange: Float): Float {
        if (!zoomChange.isFinite() || zoomChange <= 0f) return clampWidth(widthPercent)
        return clampWidth(widthPercent * zoomChange)
    }

    fun nudgePlacement(
        placement: SignaturePlacement,
        direction: SignatureNudgeDirection,
        signatureAspectRatio: Float,
        pageAspectRatio: Float,
        stepPercent: Float = NUDGE_STEP_PERCENT
    ): SignaturePlacement {
        val clamped = clampPlacement(
            placement = placement,
            signatureAspectRatio = signatureAspectRatio,
            pageAspectRatio = pageAspectRatio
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
            pageAspectRatio = pageAspectRatio
        )
    }

    /**
     * Grows (positive delta) or shrinks (negative) the signature by a page-width
     * fraction, keeping it inside the page. Width is clamped to the policy range and
     * the position re-clamped, since a larger signature may need to shift back inside.
     */
    fun resizePlacement(
        placement: SignaturePlacement,
        deltaWidthPercent: Float,
        signatureAspectRatio: Float,
        pageAspectRatio: Float
    ): SignaturePlacement {
        val clamped = clampPlacement(
            placement = placement,
            signatureAspectRatio = signatureAspectRatio,
            pageAspectRatio = pageAspectRatio
        )
        val delta = deltaWidthPercent.takeIf { it.isFinite() } ?: 0f
        val newWidth = clampWidth(clamped.widthPercent + delta)
        return clampPlacement(
            placement = clamped.copy(widthPercent = newWidth),
            signatureAspectRatio = signatureAspectRatio,
            pageAspectRatio = pageAspectRatio
        )
    }

    fun clampPlacement(
        placement: SignaturePlacement,
        signatureAspectRatio: Float,
        pageAspectRatio: Float
    ): SignaturePlacement {
        val widthPercent = clampWidth(placement.widthPercent)
        val safeSignatureAspectRatio = signatureAspectRatio.takeIf { it.isFinite() && it > 0f } ?: 1f
        val safePageAspectRatio = pageAspectRatio.takeIf { it.isFinite() && it > 0f } ?: 1f
        val heightPercent = widthPercent * safePageAspectRatio / safeSignatureAspectRatio
        val maxX = (1f - widthPercent).coerceAtLeast(0f)
        val maxY = (1f - heightPercent).coerceAtLeast(0f)
        return placement.copy(
            xPercent = placement.xPercent.takeIf { it.isFinite() }?.coerceIn(0f, maxX) ?: 0f,
            yPercent = placement.yPercent.takeIf { it.isFinite() }?.coerceIn(0f, maxY) ?: 0f,
            widthPercent = widthPercent
        )
    }
}

enum class SignatureNudgeDirection {
    Up,
    Down,
    Left,
    Right
}
