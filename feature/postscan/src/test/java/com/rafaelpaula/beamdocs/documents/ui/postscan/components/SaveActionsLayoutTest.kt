package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * B4 / F09: Discard at its whole width and Save with the rest share one row while both whole
 * buttons (label, icon, padding; Save also busy) fit with the gap, and today's font-scale policy
 * does not stack them. Widths in px.
 */
class SaveActionsLayoutTest {

    @Test
    fun wholeButtonsThatFitExactly_keepOneRowWithDiscardAtItsWidth() {
        assertEquals(
            PostScanBarLayout.Row(discardWidth = 300),
            layout(discard = 300, save = 500, busy = 480, row = 300 + GAP + 500)
        )
    }

    @Test
    fun aRowOnePixelShort_stacks() {
        assertEquals(
            PostScanBarLayout.Stack,
            layout(discard = 300, save = 500, busy = 480, row = 300 + GAP + 500 - 1)
        )
    }

    @Test
    fun aBusyLabelWiderThanTheIdleOne_decidesTheRow() {
        // The idle Save fits, the busy one does not: stacked from the start, so saving never flips it.
        assertEquals(
            PostScanBarLayout.Stack,
            layout(discard = 300, save = 500, busy = 501, row = 300 + GAP + 500)
        )
        assertEquals(
            PostScanBarLayout.Row(discardWidth = 300),
            layout(discard = 300, save = 500, busy = 501, row = 300 + GAP + 501)
        )
    }

    @Test
    fun theFontScalePolicy_stacksAt200PercentOnly() {
        val expected = mapOf(
            1.0f to PostScanBarLayout.Row(discardWidth = 300),
            1.5f to PostScanBarLayout.Row(discardWidth = 300),
            2.0f to PostScanBarLayout.Stack
        )
        expected.forEach { (fontScale, layout) ->
            val policy = BeamUi.adaptivePolicyFor(width = 380.dp, fontScale = fontScale)
            assertEquals(
                "font scale $fontScale",
                layout,
                postScanBarLayoutFor(
                    discardWidth = 300,
                    saveWidth = 500,
                    saveBusyWidth = 480,
                    rowWidth = 1000,
                    gap = GAP,
                    policyStacksActions = policy.useStackedActionCta
                )
            )
        }
    }

    @Test
    fun aNarrowWindow_stacksThroughThePolicyEvenWhenTheButtonsFit() {
        val policy = BeamUi.adaptivePolicyFor(width = 319.dp, fontScale = 1f)
        assertEquals(
            PostScanBarLayout.Stack,
            postScanBarLayoutFor(100, 100, 100, 1000, GAP, policy.useStackedActionCta)
        )
    }

    private fun layout(discard: Int, save: Int, busy: Int, row: Int) = postScanBarLayoutFor(
        discardWidth = discard,
        saveWidth = save,
        saveBusyWidth = busy,
        rowWidth = row,
        gap = GAP,
        policyStacksActions = false
    )

    private companion object {
        const val GAP = 26
    }
}
