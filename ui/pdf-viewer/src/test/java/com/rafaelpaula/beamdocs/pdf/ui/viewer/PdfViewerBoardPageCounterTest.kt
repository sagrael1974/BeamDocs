package com.rafaelpaula.beamdocs.pdf.ui.viewer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** B3 and R6 as rules (postscan-b P3): when the board's pill and dots show, and how far a peek fades. */
class PdfViewerBoardPageCounterTest {

    @Test
    fun onePageShowsNoPill() {
        assertFalse(boardCounterShowsPill(1))
        assertTrue(boardCounterShowsPill(2))
        assertTrue(boardCounterShowsPill(40))
    }

    @Test
    fun dotsForTwoToSixPagesThenTextOnly() {
        assertEquals(0, boardCounterDotCount(1))
        assertEquals(2, boardCounterDotCount(2))
        assertEquals(6, boardCounterDotCount(6))
        assertEquals(0, boardCounterDotCount(7))
    }

    @Test
    fun thePeekShowsWhileSettledAndIsGoneFromHalfASwipe() {
        assertEquals(1f, pagePeekVisibility(0f), 0f)
        assertEquals(0.5f, pagePeekVisibility(0.25f), 0.0001f)
        assertEquals(0.5f, pagePeekVisibility(-0.25f), 0.0001f)
        assertEquals(0f, pagePeekVisibility(0.5f), 0f)
        assertEquals(0f, pagePeekVisibility(-1f), 0f)
    }
}
