package com.rafaelpaula.beamdocs.signatures.domain.render

import com.rafaelpaula.beamdocs.signatures.domain.model.DrawnSignature
import com.rafaelpaula.beamdocs.signatures.domain.model.StrokePoint
import kotlin.math.sqrt

/**
 * Turns a normalized [DrawnSignature] into concrete target-pixel geometry: quadratic
 * Bézier smoothing between stroke midpoints, velocity/pressure driven stroke width, and
 * a tight canvas trimmed to the ink's bounding box plus a fixed margin. Pure math — no
 * Android, fully unit-testable; the platform renderer just draws the resulting dots.
 */
object DrawnSignatureGeometry {

    /** Base stroke width as a fraction of the target width, before per-point modulation. */
    private const val BASE_WIDTH_RATIO = 0.014f
    /** Blank margin around the ink, as a fraction of the target width. */
    private const val MARGIN_RATIO = 0.04f
    /** Bézier samples per segment — enough to hide facets at print resolution. */
    private const val SAMPLES_PER_SEGMENT = 8
    /** Moving-average half-window for width smoothing (segments jump otherwise). */
    private const val WIDTH_SMOOTH_RADIUS = 2
    /** Cap output height at this multiple of the target width so a near-vertical
     *  scribble can't blow the bitmap up to millions of pixels. */
    private const val MAX_HEIGHT_ASPECT = 2.5f

    /**
     * @param targetWidthPx desired width of the ink content (excluding margin); the
     *   returned canvas is a little larger to fit margins and stroke half-widths.
     * @return a render plan, or null if the signature has no ink.
     */
    fun buildPlan(signature: DrawnSignature, targetWidthPx: Int): DrawnSignatureRenderPlan? {
        if (!signature.hasInk || targetWidthPx <= 0) return null

        val aspect = signature.aspectRatio.coerceAtLeast(0.0001f)
        // Aspect-correct space: height in [0,1], width in [0,aspect] — restores true shape
        // from the per-axis 0..1 normalization so slopes and proportions are preserved.
        val baseWidth = targetWidthPx * BASE_WIDTH_RATIO

        // 1. Per-stroke smoothed sample points in aspect space, with a width multiplier.
        data class SamplePoint(val x: Float, val y: Float, val widthFraction: Float)
        val sampledStrokes: List<List<SamplePoint>> = signature.strokes.mapNotNull { stroke ->
            val pts = stroke.points
            if (pts.isEmpty()) return@mapNotNull null
            val ax = pts.map { it.x * aspect }
            val ay = pts.map { it.y }
            val widthFractions = perPointWidthFractions(pts, aspect)

            if (pts.size == 1) {
                return@mapNotNull listOf(SamplePoint(ax[0], ay[0], widthFractions[0]))
            }

            val out = ArrayList<SamplePoint>((pts.size) * SAMPLES_PER_SEGMENT)
            // Quadratic Bézier through segment midpoints: control = original vertex,
            // endpoints = midpoints of adjacent segments. Classic smooth-stroke scheme.
            var startX = ax[0]
            var startY = ay[0]
            var startW = widthFractions[0]
            for (i in 1 until pts.size) {
                val midX: Float
                val midY: Float
                val midW: Float
                if (i < pts.size - 1) {
                    midX = (ax[i] + ax[i + 1]) / 2f
                    midY = (ay[i] + ay[i + 1]) / 2f
                    midW = (widthFractions[i] + widthFractions[i + 1]) / 2f
                } else {
                    midX = ax[i]
                    midY = ay[i]
                    midW = widthFractions[i]
                }
                val ctrlX = ax[i]
                val ctrlY = ay[i]
                for (s in 1..SAMPLES_PER_SEGMENT) {
                    val t = s.toFloat() / SAMPLES_PER_SEGMENT
                    val inv = 1f - t
                    val bx = inv * inv * startX + 2f * inv * t * ctrlX + t * t * midX
                    val by = inv * inv * startY + 2f * inv * t * ctrlY + t * t * midY
                    val bw = inv * startW + t * midW
                    out += SamplePoint(bx, by, bw)
                }
                startX = midX
                startY = midY
                startW = midW
            }
            out
        }
        if (sampledStrokes.isEmpty()) return null

        // 2. Bounding box of centerlines, expanded by half the widest stroke.
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        for (stroke in sampledStrokes) {
            for (p in stroke) {
                if (p.x < minX) minX = p.x
                if (p.y < minY) minY = p.y
                if (p.x > maxX) maxX = p.x
                if (p.y > maxY) maxY = p.y
            }
        }
        val bboxW = (maxX - minX).coerceAtLeast(1e-4f)
        val bboxH = (maxY - minY).coerceAtLeast(1e-4f)

        // Fit width to the target, but never let a tall-narrow shape scale beyond a
        // bounded height — otherwise a vertical stroke (bboxW -> 0) explodes the canvas.
        val scale = minOf(targetWidthPx / bboxW, (targetWidthPx * MAX_HEIGHT_ASPECT) / bboxH)
        val halfMaxWidth = baseWidth / 2f
        val margin = targetWidthPx * MARGIN_RATIO
        val pad = margin + halfMaxWidth

        val canvasW = (bboxW * scale + 2f * pad)
        val canvasH = (bboxH * scale + 2f * pad)

        // 3. Emit target-pixel dots.
        val renderStrokes = sampledStrokes.map { stroke ->
            RenderStroke(
                stroke.map { p ->
                    RenderDot(
                        x = (p.x - minX) * scale + pad,
                        y = (p.y - minY) * scale + pad,
                        width = (baseWidth * p.widthFraction).coerceAtLeast(1f)
                    )
                }
            )
        }

        return DrawnSignatureRenderPlan(
            widthPx = canvasW.toInt().coerceAtLeast(1),
            heightPx = canvasH.toInt().coerceAtLeast(1),
            strokes = renderStrokes
        )
    }

    private fun perPointWidthFractions(points: List<StrokePoint>, aspect: Float): FloatArray {
        val n = points.size
        val raw = FloatArray(n)
        for (i in 0 until n) {
            val velocity = when {
                n == 1 -> 0f
                i == 0 -> segmentVelocity(points[0], points[1], aspect)
                else -> segmentVelocity(points[i - 1], points[i], aspect)
            }
            raw[i] = StrokeWidthPolicy.widthFraction(velocity, points[i].pressure)
        }
        // Smooth so width doesn't jump between neighboring samples.
        val smoothed = FloatArray(n)
        for (i in 0 until n) {
            var sum = 0f
            var count = 0
            for (j in (i - WIDTH_SMOOTH_RADIUS)..(i + WIDTH_SMOOTH_RADIUS)) {
                if (j in 0 until n) {
                    sum += raw[j]
                    count++
                }
            }
            smoothed[i] = sum / count
        }
        return smoothed
    }

    private fun segmentVelocity(a: StrokePoint, b: StrokePoint, aspect: Float): Float {
        val dx = (b.x - a.x) * aspect
        val dy = (b.y - a.y)
        val dist = sqrt(dx * dx + dy * dy)
        val dt = (b.timestampMs - a.timestampMs).toFloat()
        // Missing/equal timestamps -> treat as still (uniform width) rather than infinite.
        if (dt <= 0f) return 0f
        return dist / dt
    }
}
