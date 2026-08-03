package com.rafaelpaula.beamdocs.signatures.policy

/**
 * Keeps signature sizing consistent across gesture, restore and future precise
 * controls. Values are normalized against the displayed PDF page width.
 */
object SignatureScalePolicy {
    const val MIN_WIDTH_PERCENT = 0.18f
    const val MAX_WIDTH_PERCENT = 0.62f

    fun clampWidth(widthPercent: Float): Float {
        if (!widthPercent.isFinite()) return MIN_WIDTH_PERCENT
        return widthPercent.coerceIn(MIN_WIDTH_PERCENT, MAX_WIDTH_PERCENT)
    }

    fun scaleWidth(widthPercent: Float, zoomChange: Float): Float {
        if (!zoomChange.isFinite() || zoomChange <= 0f) return clampWidth(widthPercent)
        return clampWidth(widthPercent * zoomChange)
    }
}
