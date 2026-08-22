package com.rafaelpaula.beamdocs.signatures.domain.render

import com.rafaelpaula.beamdocs.signatures.domain.model.DrawnSignature
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureInkColor
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureStroke
import com.rafaelpaula.beamdocs.signatures.domain.model.StrokePoint
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.abs

/**
 * The 0..1 normalization exists so one captured signature renders to the same shape at
 * any resolution — the whole reason vectors are stored instead of a screen grab.
 */
class SignatureNormalizationTest {

    private val sample = DrawnSignature(
        strokes = listOf(
            SignatureStroke(
                listOf(
                    StrokePoint(0.10f, 0.60f, 1f, 0L),
                    StrokePoint(0.35f, 0.30f, 1f, 16L),
                    StrokePoint(0.60f, 0.70f, 1f, 32L),
                    StrokePoint(0.90f, 0.40f, 1f, 48L)
                )
            )
        ),
        aspectRatio = 2.2f,
        inkColor = SignatureInkColor.Blue
    )

    @Test
    fun `output aspect ratio is invariant to target resolution`() {
        val ratios = listOf(300, 900, 3000).map { target ->
            val plan = DrawnSignatureGeometry.buildPlan(sample, target)!!
            plan.widthPx.toFloat() / plan.heightPx.toFloat()
        }
        // All rendered sizes describe the same shape, so the aspect must match.
        val reference = ratios.first()
        ratios.forEach { r ->
            assertEquals("aspect drifted across resolutions: $ratios", reference, r, reference * 0.02f)
        }
    }

    @Test
    fun `relative dot positions are invariant to target resolution`() {
        val small = DrawnSignatureGeometry.buildPlan(sample, 400)!!
        val large = DrawnSignatureGeometry.buildPlan(sample, 4000)!!

        val sDots = small.strokes.single().dots
        val lDots = large.strokes.single().dots
        assertEquals(sDots.size, lDots.size)

        // Each dot sits at the same fractional position within its canvas.
        for (i in sDots.indices) {
            val sfx = sDots[i].x / small.widthPx
            val lfx = lDots[i].x / large.widthPx
            val sfy = sDots[i].y / small.heightPx
            val lfy = lDots[i].y / large.heightPx
            assertEquals("x frac drift at $i", 0f, abs(sfx - lfx), 0.01f)
            assertEquals("y frac drift at $i", 0f, abs(sfy - lfy), 0.01f)
        }
    }
}
