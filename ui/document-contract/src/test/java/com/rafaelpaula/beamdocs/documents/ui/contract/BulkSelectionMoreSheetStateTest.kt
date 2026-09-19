package com.rafaelpaula.beamdocs.documents.ui.contract

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BulkSelectionMoreSheetStateTest {

    @Test
    fun `a new state starts closed`() {
        assertFalse(BulkSelectionMoreSheetState().isOpen)
    }

    @Test
    fun `dismissing closes the sheet without running an action`() {
        val state = BulkSelectionMoreSheetState()
        state.open()

        state.dismiss()

        assertFalse(state.isOpen)
    }

    @Test
    fun `choosing closes the sheet before the action runs`() {
        val state = BulkSelectionMoreSheetState()
        state.open()
        var openWhenRun: Boolean? = null

        state.choose { openWhenRun = state.isOpen }

        assertEquals(false, openWhenRun)
        assertFalse(state.isOpen)
    }

    @Test
    fun `a second choice while the sheet is leaving runs nothing`() {
        val state = BulkSelectionMoreSheetState()
        state.open()
        var runs = 0

        state.choose { runs += 1 }
        state.choose { runs += 1 }

        assertEquals(1, runs)
    }

    @Test
    fun `reopening allows exactly one more choice`() {
        val state = BulkSelectionMoreSheetState()
        var runs = 0

        state.choose { runs += 1 }
        state.open()
        assertTrue(state.isOpen)
        state.choose { runs += 1 }

        assertEquals(1, runs)
    }
}
