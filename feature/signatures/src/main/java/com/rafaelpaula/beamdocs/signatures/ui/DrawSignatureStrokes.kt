package com.rafaelpaula.beamdocs.signatures.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.IntSize
import com.rafaelpaula.beamdocs.signatures.domain.model.DrawnSignature
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureInkColor
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureStroke
import com.rafaelpaula.beamdocs.signatures.domain.model.StrokePoint

// Stroke capture and drawing for DrawSignatureDialog, kept apart from its layout.

/** One captured sample, in canvas pixels — normalized to 0..1 only when confirmed. */
internal data class RawPoint(val x: Float, val y: Float, val pressure: Float, val t: Long)

internal fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSmoothStroke(
    points: List<RawPoint>,
    color: Color,
    stroke: Stroke
) {
    if (points.isEmpty()) return
    if (points.size == 1) {
        drawCircle(color, radius = stroke.width / 2f, center = Offset(points[0].x, points[0].y))
        return
    }
    val path = Path()
    path.moveTo(points[0].x, points[0].y)
    // Quadratic through midpoints (same smoothing scheme as the final renderer).
    for (i in 1 until points.size - 1) {
        val midX = (points[i].x + points[i + 1].x) / 2f
        val midY = (points[i].y + points[i + 1].y) / 2f
        path.quadraticTo(points[i].x, points[i].y, midX, midY)
    }
    val last = points.last()
    path.lineTo(last.x, last.y)
    drawPath(path, color = color, style = stroke)
}

internal fun buildDrawnSignature(
    committed: List<List<RawPoint>>,
    live: List<RawPoint>,
    canvasSize: IntSize,
    inkColor: SignatureInkColor
): DrawnSignature? {
    if (canvasSize.width <= 0 || canvasSize.height <= 0) return null
    val all = if (live.isEmpty()) committed else committed + listOf(live)
    val w = canvasSize.width.toFloat()
    val h = canvasSize.height.toFloat()
    val strokes = all.mapNotNull { raw ->
        if (raw.isEmpty()) return@mapNotNull null
        SignatureStroke(
            raw.map { p -> StrokePoint(x = p.x / w, y = p.y / h, pressure = p.pressure, timestampMs = p.t) }
        )
    }
    if (strokes.isEmpty()) return null
    return DrawnSignature(strokes = strokes, aspectRatio = w / h, inkColor = inkColor)
}
