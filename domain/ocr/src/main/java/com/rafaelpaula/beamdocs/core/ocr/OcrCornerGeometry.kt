package com.rafaelpaula.beamdocs.core.ocr

import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min

/**
 * Geometry derived from the corner points an engine reports, without any Android type. Corners come
 * clockwise from the top-left corner of the recognized quadrilateral, so the first edge is the top
 * one and its slope is the rotation of that piece of text on the page.
 *
 * Every function answers `null` when the points cannot support the answer. Nothing is guessed: a
 * degenerate or half-reported quadrilateral leaves the caller without geometry rather than with a
 * plausible-looking one.
 */
object OcrCornerGeometry {

    /** The axis-aligned box that contains every point, or null when there is no point. */
    fun boundsOf(corners: List<CanonicalOcrPoint>): CanonicalOcrBox? {
        if (corners.isEmpty()) return null
        var left = corners.first().x
        var top = corners.first().y
        var right = left
        var bottom = top
        corners.forEach { point ->
            left = min(left, point.x)
            top = min(top, point.y)
            right = max(right, point.x)
            bottom = max(bottom, point.y)
        }
        return CanonicalOcrBox(left = left, top = top, right = right, bottom = bottom)
    }

    /**
     * Rotation of the top edge in degrees, positive clockwise, or null when the first two corners
     * are missing or coincide. Upright text answers 0.
     */
    fun angleDegOf(corners: List<CanonicalOcrPoint>): Float? {
        if (corners.size < 2) return null
        val start = corners[0]
        val end = corners[1]
        val dx = end.x - start.x
        val dy = end.y - start.y
        if (dx == 0f && dy == 0f) return null
        return Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
    }

    /**
     * Whether the corners say no more than the box already does: four points, each on a corner of
     * that box. Upright text is exactly this case, and storing such corners next to the box would
     * double the geometry of the artifact without adding anything.
     */
    fun addNothingBeyond(corners: List<CanonicalOcrPoint>, box: CanonicalOcrBox?): Boolean {
        if (corners.isEmpty()) return true
        if (box == null || corners.size != 4) return false
        val boxCorners = setOf(
            CanonicalOcrPoint(box.left, box.top),
            CanonicalOcrPoint(box.right, box.top),
            CanonicalOcrPoint(box.right, box.bottom),
            CanonicalOcrPoint(box.left, box.bottom)
        )
        return corners.toSet() == boxCorners
    }

    /** Whether a box has a positive width and height, i.e. can be compared with another one. */
    fun isUsable(box: CanonicalOcrBox?): Boolean =
        box != null && box.right > box.left && box.bottom > box.top
}
