package com.rafaelpaula.beamdocs.documents.ui.viewer

import kotlin.math.min

/**
 * Predicts the width, in pixels, at which the Document Detail preview will
 * render page 0.
 *
 * The prediction lets the first render (and, later, the Slice 1 warm-up) target
 * the same value the on-screen measurement in `PdfWorkspaceContent` will
 * produce, so the measurement-driven render deduplicates instead of re-rendering
 * page 0 at a different width (finding F4).
 *
 * This value is a **prediction used to avoid a duplicate render; the measured
 * width in `PdfWorkspaceContent` remains authoritative.** Never size a view from
 * it. When the prediction misses (rotation, multi-window, density change) the
 * measured width simply triggers a second render — exactly the pre-change
 * behaviour, by design (see `DOCUMENT_OPEN_PERFORMANCE_PLAN.md` §6.4).
 *
 * Widths are bucketed to 100 px so that (a) the prediction and the measurement
 * land on the same value whenever they are within the same bucket, giving
 * tolerance against small differences such as panel padding, and (b) both hit
 * the same `PdfFirstPagePreviewCache` disk bucket (`w<bucket>`).
 */
internal object PdfPreviewRenderWidthPolicy {

    /** A4 portrait aspect ratio (width / height); mirrors `DefaultPdfPageAspectRatio`. */
    private const val PAGE_ASPECT_RATIO = 0.707f

    /** Lower bound on render width, in px. Authoritative home of the former `MinRenderWidthPx`. */
    const val MIN_RENDER_WIDTH_PX = 600

    /**
     * @param screenWidthPx  usable width of the preview area in px (≈ screen width in portrait)
     * @param screenHeightPx usable height of the preview area in px
     * @param density        display density; carried so non-Compose callers
     *                       (Slice 1 warm-up) can pass `displayMetrics` verbatim.
     *                       Inputs are already px, so it does not affect the result.
     */
    @Suppress("UNUSED_PARAMETER")
    fun predictedDetailPreviewWidthPx(
        screenWidthPx: Int,
        screenHeightPx: Int,
        density: Float
    ): Int = bucketWidthPx(fitHeightWidthPx(screenWidthPx, screenHeightPx))

    /**
     * FitHeight page width = `min(width, height * aspect)`: as tall as the area
     * allows, but never wider than the area. See §6.2.
     */
    fun fitHeightWidthPx(availableWidthPx: Int, availableHeightPx: Int): Int =
        min(availableWidthPx.toFloat(), availableHeightPx * PAGE_ASPECT_RATIO).toInt()

    /** Rounds up to the next 100 px and enforces [MIN_RENDER_WIDTH_PX]; matches `toTargetSizeBucket`. */
    fun bucketWidthPx(widthPx: Int): Int {
        val safe = widthPx.coerceAtLeast(MIN_RENDER_WIDTH_PX)
        return ((safe + 99) / 100) * 100
    }
}
