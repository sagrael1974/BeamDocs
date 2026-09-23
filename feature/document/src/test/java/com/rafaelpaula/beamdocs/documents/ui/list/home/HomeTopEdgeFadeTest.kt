package com.rafaelpaula.beamdocs.documents.ui.list.home

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeTopEdgeFadeTest {

    @Test
    fun headerAtRestIsNotCovered() {
        assertEquals(0f, homeTopEdgeFadeAlpha(0, 0, headerHeightPx = 160), 0f)
    }

    @Test
    fun headerDissolvesInProportionToItsScrolledPart() {
        assertEquals(0.5f, homeTopEdgeFadeAlpha(0, 80, headerHeightPx = 160), 0.0001f)
    }

    @Test
    fun fadeIsFullOnceTheHeaderHasLeft() {
        assertEquals(1f, homeTopEdgeFadeAlpha(1, 0, headerHeightPx = 0), 0f)
        assertEquals(1f, homeTopEdgeFadeAlpha(3, 40, headerHeightPx = 160), 0f)
    }

    @Test
    fun unmeasuredHeaderDoesNotCover() {
        assertEquals(0f, homeTopEdgeFadeAlpha(0, 20, headerHeightPx = 0), 0f)
    }
}
