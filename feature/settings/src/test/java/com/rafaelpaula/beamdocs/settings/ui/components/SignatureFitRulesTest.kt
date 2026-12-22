package com.rafaelpaula.beamdocs.settings.ui.components

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The three "side by side or not" rules of the signature screen (`opcje-b-subpages`, P3-AC3), at their edges. */
class SignatureFitRulesTest {

    @Test
    fun `replace and delete stand side by side exactly while both labels fit`() {
        // Two buttons of 24 + 20 + 8 + label + 24 + 1 for rounding, 10 between them.
        assertTrue(signatureActionsFitSideBySide(46.dp, 80.dp, available = 290.dp))
        assertFalse(signatureActionsFitSideBySide(46.dp, 80.dp, available = 289.dp))
        assertFalse(signatureActionsFitSideBySide(46.dp, 81.dp, available = 290.dp))
        assertFalse(signatureActionsFitSideBySide(47.dp, 80.dp, available = 290.dp))
    }

    @Test
    fun `add stands beside the text exactly while the longest word stays whole`() {
        // 44 disc, 14, the word, 14, a button of 24 + label + 24 + 1.
        assertTrue(signatureAddFitsBeside(longestWord = 70.dp, addLabel = 40.dp, available = 231.dp))
        assertFalse(signatureAddFitsBeside(longestWord = 70.dp, addLabel = 40.dp, available = 230.dp))
        assertFalse(signatureAddFitsBeside(longestWord = 71.dp, addLabel = 40.dp, available = 231.dp))
        assertFalse(signatureAddFitsBeside(longestWord = 70.dp, addLabel = 41.dp, available = 231.dp))
    }

    @Test
    fun `one label too wide for its tile turns all three into rows`() {
        // (320 - 2 * 10) / 3 = 100 a tile; 8 at each side and 1 for rounding leave 83.
        assertTrue(signatureSourceTilesFit(listOf(40.dp, 83.dp, 50.dp), available = 320.dp))
        assertFalse(signatureSourceTilesFit(listOf(40.dp, 84.dp, 50.dp), available = 320.dp))
        assertFalse(signatureSourceTilesFit(listOf(40.dp, 83.dp, 50.dp), available = 317.dp))
    }
}
