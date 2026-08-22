package com.rafaelpaula.beamdocs.signatures.domain.render

import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement

/** A rectangle in PDF user space: origin bottom-left, units are points. */
data class PdfRect(val x: Float, val y: Float, val width: Float, val height: Float)

/**
 * A 2D affine transform in PDFBox's convention: a point (x, y) maps to
 * (a·x + c·y + e, b·x + d·y + f). Fed straight into `PDPageContentStream.transform`.
 */
data class PdfMatrix(
    val a: Float, val b: Float, val c: Float, val d: Float, val e: Float, val f: Float
) {
    /** Applies this transform to a point — used by tests to check corner placement. */
    fun apply(x: Float, y: Float): Pair<Float, Float> = (a * x + c * y + e) to (b * x + d * y + f)
}

/**
 * Converts a [SignaturePlacement] (percent of the page, origin top-left, the way the
 * on-screen preview measures it) into a PDF-space rectangle (origin bottom-left, points,
 * offset by the crop box) for overlay signing.
 *
 * The vertical flip is the whole point and the classic bug in this kind of task — top-left
 * percentages must become bottom-left points, which is why this lives in a pure function
 * with its own test instead of being inlined next to the pdfbox calls.
 *
 * Page rotation is handled by pairing [toPdfRect] (computed against the *visible* page
 * via [visibleSize], with no crop offset) with [pagePlacementMatrix], which folds the
 * crop offset and the page's /Rotate into a single transform for the content stream.
 */
object SignatureOverlayGeometry {

    /**
     * Visible page size (width, height) as seen after the page's [rotation] is applied —
     * 90/270 swap the crop box's dimensions. Placement percentages are relative to this.
     */
    fun visibleSize(rotation: Int, cropWidth: Float, cropHeight: Float): Pair<Float, Float> =
        if (normalizeRotation(rotation) % 180 == 90) cropHeight to cropWidth else cropWidth to cropHeight

    /**
     * Transform mapping visible-space coordinates (origin at the visible page's
     * bottom-left, y up — the space [toPdfRect] returns when given the visible size and no
     * crop offset) into the page's unrotated PDF user space, including the crop offset.
     * For 90/180/270 this also rotates the content so it reads upright to the viewer.
     */
    fun pagePlacementMatrix(
        rotation: Int,
        cropX: Float,
        cropY: Float,
        cropWidth: Float,
        cropHeight: Float
    ): PdfMatrix = when (normalizeRotation(rotation)) {
        90 -> PdfMatrix(0f, 1f, -1f, 0f, cropX + cropWidth, cropY)
        180 -> PdfMatrix(-1f, 0f, 0f, -1f, cropX + cropWidth, cropY + cropHeight)
        270 -> PdfMatrix(0f, -1f, 1f, 0f, cropX, cropY + cropHeight)
        else -> PdfMatrix(1f, 0f, 0f, 1f, cropX, cropY)
    }

    /** Normalizes any /Rotate value to 0/90/180/270; non-multiples of 90 collapse to 0. */
    fun normalizeRotation(rotation: Int): Int {
        val r = ((rotation % 360) + 360) % 360
        return if (r % 90 == 0) r else 0
    }

    /**
     * @param cropX,cropY lower-left of the page crop box in PDF points
     * @param cropWidth,cropHeight crop box size in points (the visible page)
     * @param signatureWidthPx,signatureHeightPx pixel size of the signature image, used
     *   only for its aspect ratio
     */
    fun toPdfRect(
        placement: SignaturePlacement,
        signatureWidthPx: Int,
        signatureHeightPx: Int,
        cropX: Float,
        cropY: Float,
        cropWidth: Float,
        cropHeight: Float
    ): PdfRect {
        val safeSigWidth = signatureWidthPx.coerceAtLeast(1)
        val safeSigHeight = signatureHeightPx.coerceAtLeast(1)

        val widthPts = placement.widthPercent * cropWidth
        val heightPts = widthPts * (safeSigHeight.toFloat() / safeSigWidth.toFloat())

        val leftPts = cropX + placement.xPercent * cropWidth
        // yPercent measures the signature's TOP from the page top; PDF y grows upward.
        val topFromTop = placement.yPercent * cropHeight
        val bottomPts = cropY + (cropHeight - topFromTop - heightPts)

        return PdfRect(x = leftPts, y = bottomPts, width = widthPts, height = heightPts)
    }
}
