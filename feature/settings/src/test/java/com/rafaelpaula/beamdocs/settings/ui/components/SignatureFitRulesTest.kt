package com.rafaelpaula.beamdocs.settings.ui.components

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The "side by side or not" rules of the signature screen (`opcje-b-subpages`, P3-AC3), at their edges. */
class SignatureFitRulesTest {

    @Test
    fun `replace and delete stand side by side exactly while both labels fit`() {
        // Two buttons of 22 + 20 + 8 + label + 22 + 1 for rounding, 10 between them.
        assertTrue(signatureActionsFitSideBySide(46.dp, 80.dp, available = 282.dp))
        assertFalse(signatureActionsFitSideBySide(46.dp, 80.dp, available = 281.dp))
        assertFalse(signatureActionsFitSideBySide(46.dp, 81.dp, available = 282.dp))
        assertFalse(signatureActionsFitSideBySide(47.dp, 80.dp, available = 282.dp))
    }

    @Test
    fun `add stands beside the text only while the longest word stays whole`() {
        // 44 disc, 14, the word, 14, a button of 22 + label + 22 + 1.
        assertTrue(addFitsBeside(longestWord = 70.dp, addLabel = 40.dp, available = 227.dp))
        assertFalse(addFitsBeside(longestWord = 70.dp, addLabel = 40.dp, available = 226.dp))
        assertFalse(addFitsBeside(longestWord = 71.dp, addLabel = 40.dp, available = 227.dp))
        assertFalse(addFitsBeside(longestWord = 70.dp, addLabel = 41.dp, available = 227.dp))
    }

    @Test
    fun `add stands beside the text only while the text keeps to two lines`() {
        assertTrue(addFitsBeside(longestWord = 70.dp, addLabel = 40.dp, available = 300.dp, lines = 1))
        assertTrue(addFitsBeside(longestWord = 70.dp, addLabel = 40.dp, available = 300.dp, lines = 2))
        assertFalse(addFitsBeside(longestWord = 70.dp, addLabel = 40.dp, available = 300.dp, lines = 3))
    }

    @Test
    fun `the text's lines are counted at the width left beside the button`() {
        val widths = mutableListOf<Dp>()
        signatureAddFitsBeside(longestWord = 70.dp, addLabel = 40.dp, available = 300.dp) { width ->
            widths += width
            1
        }
        // 300 - 44 - 14 - 14 - (22 + 40 + 22 + 1)
        assertEquals(listOf(143.dp), widths)
    }

    private fun addFitsBeside(longestWord: Dp, addLabel: Dp, available: Dp, lines: Int = 2): Boolean =
        signatureAddFitsBeside(longestWord, addLabel, available) { lines }
}
