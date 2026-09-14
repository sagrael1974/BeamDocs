package com.rafaelpaula.beamdocs.signatures.ui

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * When the signing bar keeps Cancel and Save on one row. The row splits 1:2 after
 * an 8 dp gap, and each button pads its content by 24 dp on both sides, so in a
 * row of width W Cancel's label has (W - 8) / 3 - 48 and Save's content
 * 2 (W - 8) / 3 - 48.
 */
class SignatureActionRowFitTest {

    @Test
    fun `labels that fit their shares keep one row`() {
        // A065 portrait: the bar is 371 dp wide inside the host's margins.
        assertTrue(signatureActionsFitOneRow(371.dp, cancelLabelWidth = 68.dp, saveContentWidth = 190.dp))
    }

    @Test
    fun `a cancel label wider than its third stacks the actions`() {
        // The column beside a landscape page: 320 dp leaves Cancel 56 dp of label room.
        assertFalse(signatureActionsFitOneRow(320.dp, cancelLabelWidth = 68.dp, saveContentWidth = 100.dp))
    }

    @Test
    fun `save content wider than its two thirds stacks the actions`() {
        assertFalse(signatureActionsFitOneRow(371.dp, cancelLabelWidth = 40.dp, saveContentWidth = 200.dp))
    }

    @Test
    fun `the label room is what is left after the gap and the padding`() {
        // Cancel room reaches 60 dp exactly at 3 * (60 + 48) + 8 = 332 dp.
        assertTrue(signatureActionsFitOneRow(332.dp, cancelLabelWidth = 60.dp, saveContentWidth = 40.dp))
        assertFalse(signatureActionsFitOneRow(331.dp, cancelLabelWidth = 60.dp, saveContentWidth = 40.dp))
    }
}
