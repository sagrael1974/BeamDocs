package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Save and Discard share a row only while both labels fit their half on one
 * line. Widths mirror the A065 measurements from the slice 15 audit: a 379dp
 * row, "Verwerfen" and "Dokument speichern" at 100% and 150% font scale.
 */
class SaveActionsLayoutTest {

    @Test
    fun bothLabelsFittingTheirHalf_keepOneRow() {
        assertFalse(
            postScanActionsStacked(
                policyStacksActions = false,
                rowWidth = 379.dp,
                discardLabelWidth = 65.dp,
                saveLabelWidth = 131.dp
            )
        )
    }

    @Test
    fun aLabelThatWouldWrapInItsHalf_stacksTheActions() {
        assertTrue(
            postScanActionsStacked(
                policyStacksActions = false,
                rowWidth = 379.dp,
                discardLabelWidth = 97.dp,
                saveLabelWidth = 196.dp
            )
        )
    }

    @Test
    fun aLongDiscardLabel_stacksTheActionsToo() {
        assertTrue(
            postScanActionsStacked(
                policyStacksActions = false,
                rowWidth = 379.dp,
                discardLabelWidth = 150.dp,
                saveLabelWidth = 90.dp
            )
        )
    }

    @Test
    fun theFontScalePolicy_stillStacksOnItsOwn() {
        assertTrue(
            postScanActionsStacked(
                policyStacksActions = true,
                rowWidth = 379.dp,
                discardLabelWidth = 40.dp,
                saveLabelWidth = 40.dp
            )
        )
    }
}
