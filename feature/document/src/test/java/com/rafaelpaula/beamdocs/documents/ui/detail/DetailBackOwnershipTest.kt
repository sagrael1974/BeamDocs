package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.documents.ui.contract.OcrPanelPosition
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DetailBackOwnershipTest {
    @Test
    fun `collapsed OCR leaves Back to the navigation host that can pop the route`() {
        assertTrue(
            leavesCollapsedBackToNavigation(
                navigationOwnsCollapsedBack = true,
                panelPosition = OcrPanelPosition.Collapsed,
                predictiveBackInProgress = false
            )
        )
    }

    @Test
    fun `open OCR keeps Back so it collapses before the document is left`() {
        listOf(OcrPanelPosition.Half, OcrPanelPosition.Expanded).forEach { position ->
            assertFalse(
                "$position",
                leavesCollapsedBackToNavigation(
                    navigationOwnsCollapsedBack = true,
                    panelPosition = position,
                    predictiveBackInProgress = false
                )
            )
        }
    }

    @Test
    fun `a gesture already collapsing OCR keeps Back until it finishes`() {
        assertFalse(
            leavesCollapsedBackToNavigation(
                navigationOwnsCollapsedBack = true,
                panelPosition = OcrPanelPosition.Collapsed,
                predictiveBackInProgress = true
            )
        )
    }

    @Test
    fun `without a route to pop to Detail keeps its own Back`() {
        assertFalse(
            leavesCollapsedBackToNavigation(
                navigationOwnsCollapsedBack = false,
                panelPosition = OcrPanelPosition.Collapsed,
                predictiveBackInProgress = false
            )
        )
    }
}
