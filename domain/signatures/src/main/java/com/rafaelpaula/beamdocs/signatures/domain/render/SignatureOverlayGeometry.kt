package com.rafaelpaula.beamdocs.signatures.domain.render

import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement

/** A rectangle in PDF user space: origin bottom-left, units are points. */
data class PdfRect(val x: Float, val y: Float, val width: Float, val height: Float)

/**
 * Converts a [SignaturePlacement] (percent of the page, origin top-left, the way the
 * on-screen preview measures it) into a PDF-space rectangle (origin bottom-left, points,
 * offset by the crop box) for overlay signing.
 *
 * The vertical flip is the whole point and the classic bug in this kind of task — top-left
 * percentages must become bottom-left points, which is why this lives in a pure function
 * with its own test instead of being inlined next to the pdfbox calls.
 *
 * Rotation is NOT handled here: the overlay strategy only uses this for unrotated pages
 * (rotation 0) and falls back to rasterization for rotated pages.
 */
object SignatureOverlayGeometry {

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
