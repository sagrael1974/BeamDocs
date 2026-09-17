package com.rafaelpaula.beamdocs.core.ui.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SectionHeaderFitTest {

    @Test
    fun `title and action share the row when both fit`() {
        assertTrue(sectionHeaderFitsOneRow(titleWidthPx = 300, actionWidthPx = 400, availableWidthPx = 700))
    }

    @Test
    fun `a title that would be cut beside the action stacks`() {
        assertFalse(sectionHeaderFitsOneRow(titleWidthPx = 301, actionWidthPx = 400, availableWidthPx = 700))
    }

    @Test
    fun `a title alone wider than the header stacks so it can wrap`() {
        assertFalse(sectionHeaderFitsOneRow(titleWidthPx = 701, actionWidthPx = 0, availableWidthPx = 700))
    }
}
