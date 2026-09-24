package com.rafaelpaula.beamdocs.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

/** The opaque band covers the tabs, their frame and the navigation-bar inset, never the Scan row. */
class NavigationBandTopTest {

    @Test
    fun bandCoversTabsFrameAndInsetOnly() {
        assertEquals(
            100f,
            navigationBandTop(slotHeight = 400f, navigationBarPx = 60f, tabsHeightPx = 200f, edgesPx = 40f),
            0f
        )
    }

    @Test
    fun unmeasuredTabsPaintTheWholeSlot() {
        assertEquals(0f, navigationBandTop(400f, 60f, tabsHeightPx = 0f, edgesPx = 40f), 0f)
    }

    @Test
    fun bandNeverStartsAboveTheSlot() {
        assertEquals(0f, navigationBandTop(200f, 60f, tabsHeightPx = 300f, edgesPx = 40f), 0f)
    }
}