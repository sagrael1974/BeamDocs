package com.rafaelpaula.beamdocs.signatures.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import com.rafaelpaula.beamdocs.signatures.domain.model.DrawnSignature
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureInkColor
import com.rafaelpaula.beamdocs.signatures.domain.render.DrawnSignatureGeometry
import com.rafaelpaula.beamdocs.signatures.domain.render.RenderStroke
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Rasterizes a vector [DrawnSignature] onto a transparent bitmap. All shape decisions
 * (Bézier smoothing, per-point width, canvas trimming) come pre-computed from
 * [DrawnSignatureGeometry]; this only strokes round-capped segments between the
 * resulting dots. A drawn signature already has alpha and known bounds, so it must NOT
 * go through the scan/photo `cleanSignature` pipeline.
 */
@Singleton
class DrawnSignatureRenderer @Inject constructor() {

    fun render(signature: DrawnSignature, targetWidthPx: Int = DEFAULT_TARGET_WIDTH_PX): Bitmap? {
        val plan = DrawnSignatureGeometry.buildPlan(signature, targetWidthPx) ?: return null

        val bitmap = Bitmap.createBitmap(plan.widthPx, plan.heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val inkColor = signature.inkColor.toArgb()

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            style = Paint.Style.FILL
        }

        for (stroke in plan.strokes) {
            drawStroke(canvas, stroke, strokePaint, dotPaint)
        }
        return bitmap
    }

    private fun drawStroke(
        canvas: Canvas,
        stroke: RenderStroke,
        strokePaint: Paint,
        dotPaint: Paint
    ) {
        val dots = stroke.dots
        if (dots.isEmpty()) return
        if (dots.size == 1) {
            val d = dots[0]
            canvas.drawCircle(d.x, d.y, d.width / 2f, dotPaint)
            return
        }
        // Round-capped segment per sample pair; width interpolated so it never steps.
        for (i in 1 until dots.size) {
            val a = dots[i - 1]
            val b = dots[i]
            strokePaint.strokeWidth = (a.width + b.width) / 2f
            canvas.drawLine(a.x, a.y, b.x, b.y, strokePaint)
        }
    }

    private fun SignatureInkColor.toArgb(): Int = when (this) {
        SignatureInkColor.Black -> BLACK_INK
        SignatureInkColor.Blue -> BLUE_INK
    }

    private companion object {
        // Sharp on A4 at 240 dpi (~714px at 36% page width) with headroom to spare.
        const val DEFAULT_TARGET_WIDTH_PX = 1600

        // Near-black reads more like ink than pure #000; a document pen blue for the blue option.
        const val BLACK_INK = 0xFF1A1A1A.toInt()
        const val BLUE_INK = 0xFF1B3A8F.toInt()
    }
}
