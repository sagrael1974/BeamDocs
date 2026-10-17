package com.rafaelpaula.beamdocs.signatures.domain.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StampLimitsTest {
    private val placement = SignaturePlacement(xPercent = 0.1f, yPercent = 0.1f, widthPercent = 0.2f)
    private val signature = PlacedStamp(StampContent.Signature("ref"), placement)

    @Test
    fun `the signature does not count toward the limits`() {
        val stamps = listOf(signature) + texts(pageIndex = 0, count = StampLimits.MAX_ADDED_PER_PAGE)

        assertTrue(StampLimits.isWithinLimits(stamps))
        assertFalse(StampLimits.canAdd(stamps, pageIndex = 0))
        assertTrue(StampLimits.canAdd(stamps, pageIndex = 1))
    }

    @Test
    fun `one more than the page limit is out of limits`() {
        assertFalse(StampLimits.isWithinLimits(texts(pageIndex = 2, count = StampLimits.MAX_ADDED_PER_PAGE + 1)))
    }

    @Test
    fun `the document limit holds across pages`() {
        val atLimit = (0 until StampLimits.MAX_ADDED_PER_DOCUMENT).map { text(pageIndex = it % 4) }

        assertTrue(StampLimits.isWithinLimits(atLimit))
        assertFalse(StampLimits.canAdd(atLimit, pageIndex = 5))
        assertFalse(StampLimits.isWithinLimits(atLimit + text(pageIndex = 5)))
    }

    private fun texts(pageIndex: Int, count: Int) = List(count) { text(pageIndex) }

    private fun text(pageIndex: Int) =
        PlacedStamp(StampContent.Text("x", TextStampKind.Check), placement.copy(pageIndex = pageIndex))
}
