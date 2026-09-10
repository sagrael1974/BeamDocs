package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeEmptyMotifRuleTest {

    @Test
    fun `the motif shows once the window leaves room for it`() {
        assertTrue(showHomeEmptyMotif(availableHeight = HomeEmptyMotifMinHeight, fontScale = 1f))
        assertFalse(showHomeEmptyMotif(availableHeight = HomeEmptyMotifMinHeight - 1.dp, fontScale = 1f))
    }

    @Test
    fun `larger text needs a taller window before the motif returns`() {
        assertTrue(showHomeEmptyMotif(availableHeight = 560.dp, fontScale = 1.5f))
        assertFalse(showHomeEmptyMotif(availableHeight = 560.dp, fontScale = 2f))
        assertTrue(showHomeEmptyMotif(availableHeight = HomeEmptyMotifMinHeight * 2f, fontScale = 2f))
    }

    @Test
    fun `smaller text never lowers the threshold`() {
        assertFalse(showHomeEmptyMotif(availableHeight = HomeEmptyMotifMinHeight - 1.dp, fontScale = 0.85f))
    }

    @Test
    fun `an unbounded height keeps the motif`() {
        assertTrue(showHomeEmptyMotif(availableHeight = Dp.Infinity, fontScale = 2f))
    }
}
