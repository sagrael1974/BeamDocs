package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path

/**
 * Geometry copied from the design canvas "BeamDocs - 3 kierunki", board "B · System · Typografia i
 * ksztalty", viewBox 100. Test code only (`RedesignBShapeGeometryTest` and the F4b token sheet): the
 * production shapes in `RedesignBShape.kt` are the code under test, this is what they are compared with.
 */
internal object RedesignBCanvasGeometry {
    /** The 72 points of the canvas "Sunny (12)" path, in viewBox 100. */
    val SUNNY_POINTS: List<Pair<Float, Float>> = listOf(
            50.0f to 0.0f, 54.2f to 1.4f, 58.0f to 4.5f, 61.6f to 6.5f, 65.8f to 6.5f, 70.6f to 5.8f,
            75.0f to 6.7f, 78.0f to 10.1f, 79.7f to 14.6f, 81.8f to 18.2f, 85.4f to 20.3f, 89.9f to 22.0f,
            93.3f to 25.0f, 94.2f to 29.4f, 93.5f to 34.2f, 93.5f to 38.4f, 95.5f to 42.0f, 98.6f to 45.8f,
            100.0f to 50.0f, 98.6f to 54.2f, 95.5f to 58.0f, 93.5f to 61.6f, 93.5f to 65.8f, 94.2f to 70.6f,
            93.3f to 75.0f, 89.9f to 78.0f, 85.4f to 79.7f, 81.8f to 81.8f, 79.7f to 85.4f, 78.0f to 89.9f,
            75.0f to 93.3f, 70.6f to 94.2f, 65.8f to 93.5f, 61.6f to 93.5f, 58.0f to 95.5f, 54.2f to 98.6f,
            50.0f to 100.0f, 45.8f to 98.6f, 42.0f to 95.5f, 38.4f to 93.5f, 34.2f to 93.5f, 29.4f to 94.2f,
            25.0f to 93.3f, 22.0f to 89.9f, 20.3f to 85.4f, 18.2f to 81.8f, 14.6f to 79.7f, 10.1f to 78.0f,
            6.7f to 75.0f, 5.8f to 70.6f, 6.5f to 65.8f, 6.5f to 61.6f, 4.5f to 58.0f, 1.4f to 54.2f,
            0.0f to 50.0f, 1.4f to 45.8f, 4.5f to 42.0f, 6.5f to 38.4f, 6.5f to 34.2f, 5.8f to 29.4f,
            6.7f to 25.0f, 10.1f to 22.0f, 14.6f to 20.3f, 18.2f to 18.2f, 20.3f to 14.6f, 22.0f to 10.1f,
            25.0f to 6.7f, 29.4f to 5.8f, 34.2f to 6.5f, 38.4f to 6.5f, 42.0f to 4.5f, 45.8f to 1.4f
    )

    /**
     * The canvas squircle as one SVG path (viewBox 100): four straight edges and four circular
     * corner arcs of radius 29. [squirclePath] builds the same outline as four `arcTo` calls.
     */
    const val SQUIRCLE_SVG = "M29 0H71A29 29 0 0 1 100 29V71A29 29 0 0 1 71 100H29A29 29 0 0 1 0 71V29A29 29 0 0 1 29 0Z"

    /** [SUNNY_POINTS] scaled from viewBox 100 into the square at ([left], [top]) of side [side]. */
    fun sunnyPath(left: Float, top: Float, side: Float): Path = Path().apply {
        val k = side / 100f
        SUNNY_POINTS.forEachIndexed { i, (x, y) ->
            if (i == 0) moveTo(left + x * k, top + y * k) else lineTo(left + x * k, top + y * k)
        }
        close()
    }

    /** [SQUIRCLE_SVG] scaled into the square at ([left], [top]) of side [side]. */
    fun squirclePath(left: Float, top: Float, side: Float): Path = Path().apply {
        val k = side / 100f
        fun arc(cx: Float, cy: Float, start: Float) =
            arcTo(Rect(left + (cx - 29f) * k, top + (cy - 29f) * k, left + (cx + 29f) * k, top + (cy + 29f) * k), start, 90f, false)
        moveTo(left + 29f * k, top)
        lineTo(left + 71f * k, top)
        arc(71f, 29f, -90f)
        lineTo(left + 100f * k, top + 71f * k)
        arc(71f, 71f, 0f)
        lineTo(left + 29f * k, top + 100f * k)
        arc(29f, 71f, 90f)
        lineTo(left, top + 29f * k)
        arc(29f, 29f, 180f)
        close()
    }
}
