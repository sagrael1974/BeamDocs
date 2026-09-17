package com.rafaelpaula.beamdocs.core.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrCornerGeometryTest {

    @Test
    fun `bounds contain every corner of a rotated quadrilateral`() {
        val bounds = OcrCornerGeometry.boundsOf(
            listOf(
                CanonicalOcrPoint(10f, 20f),
                CanonicalOcrPoint(110f, 40f),
                CanonicalOcrPoint(108f, 70f),
                CanonicalOcrPoint(8f, 50f)
            )
        )

        assertEquals(CanonicalOcrBox(left = 8f, top = 20f, right = 110f, bottom = 70f), bounds)
    }

    @Test
    fun `no corners give no bounds and no angle`() {
        assertNull(OcrCornerGeometry.boundsOf(emptyList()))
        assertNull(OcrCornerGeometry.angleDegOf(emptyList()))
        assertNull(OcrCornerGeometry.angleDegOf(listOf(CanonicalOcrPoint(1f, 1f))))
    }

    @Test
    fun `upright text has no rotation`() {
        val angle = OcrCornerGeometry.angleDegOf(
            listOf(CanonicalOcrPoint(10f, 20f), CanonicalOcrPoint(110f, 20f))
        )

        assertEquals(0f, requireNotNull(angle), 0.001f)
    }

    @Test
    fun `a top edge sloping down reads as a positive rotation`() {
        val angle = OcrCornerGeometry.angleDegOf(
            listOf(CanonicalOcrPoint(0f, 0f), CanonicalOcrPoint(100f, 100f))
        )

        assertEquals(45f, requireNotNull(angle), 0.001f)
    }

    @Test
    fun `a quarter turn reads as ninety degrees`() {
        val angle = OcrCornerGeometry.angleDegOf(
            listOf(CanonicalOcrPoint(50f, 0f), CanonicalOcrPoint(50f, 90f))
        )

        assertEquals(90f, requireNotNull(angle), 0.001f)
    }

    @Test
    fun `two corners in the same place give no angle`() {
        val angle = OcrCornerGeometry.angleDegOf(
            listOf(CanonicalOcrPoint(7f, 7f), CanonicalOcrPoint(7f, 7f))
        )

        assertNull(angle)
    }

    @Test
    fun `upright corners add nothing beyond the box they sit on`() {
        val box = CanonicalOcrBox(left = 10f, top = 20f, right = 110f, bottom = 50f)
        val corners = listOf(
            CanonicalOcrPoint(10f, 20f),
            CanonicalOcrPoint(110f, 20f),
            CanonicalOcrPoint(110f, 50f),
            CanonicalOcrPoint(10f, 50f)
        )

        assertTrue(OcrCornerGeometry.addNothingBeyond(corners, box))
        assertTrue(OcrCornerGeometry.addNothingBeyond(emptyList(), box))
    }

    @Test
    fun `rotated corners say more than the box`() {
        val corners = listOf(
            CanonicalOcrPoint(10f, 20f),
            CanonicalOcrPoint(110f, 40f),
            CanonicalOcrPoint(108f, 70f),
            CanonicalOcrPoint(8f, 50f)
        )

        assertFalse(OcrCornerGeometry.addNothingBeyond(corners, OcrCornerGeometry.boundsOf(corners)))
        assertFalse(OcrCornerGeometry.addNothingBeyond(corners, null))
    }

    @Test
    fun `a box is usable only with a positive width and height`() {
        assertTrue(OcrCornerGeometry.isUsable(CanonicalOcrBox(0f, 0f, 10f, 4f)))
        assertFalse(OcrCornerGeometry.isUsable(null))
        assertFalse(OcrCornerGeometry.isUsable(CanonicalOcrBox(10f, 0f, 10f, 4f)))
        assertFalse(OcrCornerGeometry.isUsable(CanonicalOcrBox(0f, 4f, 10f, 4f)))
    }
}
