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
        pageAspectRatio: Float
    ): SignaturePlacement {
        val clamped = clampPlacement(
            placement = placement,
            signatureAspectRatio = signatureAspectRatio,
            pageAspectRatio = pageAspectRatio
        )
        val step = NUDGE_STEP_PERCENT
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
