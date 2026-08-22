package com.rafaelpaula.beamdocs.signatures.domain.render

import com.rafaelpaula.beamdocs.signatures.domain.model.DrawnSignature
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureInkColor
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureStroke
import com.rafaelpaula.beamdocs.signatures.domain.model.StrokePoint
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawnSignatureGeometryTest {

    private fun stroke(vararg xy: Pair<Float, Float>): SignatureStroke =
        SignatureStroke(
            xy.mapIndexed { i, (x, y) -> StrokePoint(x, y, pressure = 1f, timestampMs = i * 16L) }
        )

    private fun signature(
        strokes: List<SignatureStroke>,
        aspectRatio: Float = 2f
    ) = DrawnSignature(strokes, aspectRatio, SignatureInkColor.Black)

    @Test
    fun `empty signature yields no plan`() {
        assertNull(DrawnSignatureGeometry.buildPlan(signature(emptyList()), 800))
        val onlyEmptyStroke = signature(listOf(SignatureStroke(emptyList())))
        assertNull(DrawnSignatureGeometry.buildPlan(onlyEmptyStroke, 800))
    }

    @Test
    fun `non-positive target yields no plan`() {
        val sig = signature(listOf(stroke(0.1f to 0.1f, 0.9f to 0.9f)))
        assertNull(DrawnSignatureGeometry.buildPlan(sig, 0))
    }

    @Test
    fun `produces geometry for a real stroke`() {
        val sig = signature(listOf(stroke(0.1f to 0.5f, 0.5f to 0.4f, 0.9f to 0.5f)))
        val plan = DrawnSignatureGeometry.buildPlan(sig, 800)
        assertNotNull(plan)
        plan!!
        assertTrue(plan.widthPx > 0 && plan.heightPx > 0)
        assertTrue(plan.strokes.single().dots.isNotEmpty())
        // Every dot has a visible, positive width.
        assertTrue(plan.strokes.single().dots.all { it.width >= 1f })
    }

    @Test
    fun `canvas scales proportionally with target size`() {
        val sig = signature(listOf(stroke(0.1f to 0.2f, 0.4f to 0.8f, 0.9f to 0.3f)))
        val small = DrawnSignatureGeometry.buildPlan(sig, 400)!!
        val large = DrawnSignatureGeometry.buildPlan(sig, 2400)!!

        // 6x target -> ~6x canvas in both dimensions (all lengths are linear in target).
        assertTrue(ratioNear(large.widthPx.toFloat() / small.widthPx, 6f, tol = 0.05f))
        assertTrue(ratioNear(large.heightPx.toFloat() / small.heightPx, 6f, tol = 0.05f))
    }

    @Test
    fun `wide ink produces a landscape canvas, tall ink a portrait one`() {
        // Horizontal line across the drawing area (aspect 2 widens it further).
        val wide = DrawnSignatureGeometry.buildPlan(
            signature(listOf(stroke(0.05f to 0.5f, 0.95f to 0.5f))), 800
        )!!
        assertTrue("expected landscape, got ${wide.widthPx}x${wide.heightPx}", wide.widthPx > wide.heightPx)

        // Vertical line in a tall (aspect 0.5) area.
        val tall = DrawnSignatureGeometry.buildPlan(
            signature(listOf(stroke(0.5f to 0.05f, 0.5f to 0.95f)), aspectRatio = 0.5f), 800
        )!!
        assertTrue("expected portrait, got ${tall.widthPx}x${tall.heightPx}", tall.heightPx > tall.widthPx)
    }

    private fun ratioNear(value: Float, target: Float, tol: Float): Boolean =
        value in (target * (1 - tol))..(target * (1 + tol))
}
