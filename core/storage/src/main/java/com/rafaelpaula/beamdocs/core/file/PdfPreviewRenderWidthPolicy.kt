package com.rafaelpaula.beamdocs.core.file

import kotlin.math.min

/**
 * Storage-facing render-width policy shared by the page cache, warm-up and measured workspace.
 * It predicts a cache bucket only; the measured Compose width remains authoritative.
 */
object PdfPreviewRenderWidthPolicy {
    private const val PAGE_ASPECT_RATIO = 0.707f
    const val MIN_RENDER_WIDTH_PX = 600

    @Suppress("UNUSED_PARAMETER")
    fun predictedDetailPreviewWidthPx(
        screenWidthPx: Int,
        screenHeightPx: Int,
        density: Float
    ): Int = bucketWidthPx(fitHeightWidthPx(screenWidthPx, screenHeightPx))

    fun fitHeightWidthPx(availableWidthPx: Int, availableHeightPx: Int): Int =
        min(availableWidthPx.toFloat(), availableHeightPx * PAGE_ASPECT_RATIO).toInt()

    fun bucketWidthPx(widthPx: Int): Int {
        val safe = widthPx.coerceAtLeast(MIN_RENDER_WIDTH_PX)
        return ((safe + 99) / 100) * 100
    }
}
