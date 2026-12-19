package com.rafaelpaula.beamdocs.documents.ui.list.components

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * P4-AC1: the rule's table (App Flow, Search; supersedes the 2026-09-16 focus step and "selection
 * before keyboard", Rafael 2026-12-17 "Klawiatura wszędzie"): while a search is open a visible
 * keyboard hides first, then a selection clears, then the search closes; with no search open a
 * selection clears and anything else lets Back through. Every combination of the three inputs is
 * listed once.
 */
class InlineSearchBackStepTest {

    @Test
    fun `every combination of keyboard, selection and open search has one step`() {
        val table = listOf(
            Triple(true, true, true) to InlineSearchBackStep.HideKeyboard,
            Triple(true, false, true) to InlineSearchBackStep.HideKeyboard,
            Triple(false, true, true) to InlineSearchBackStep.ClearSelection,
            Triple(false, false, true) to InlineSearchBackStep.Close,
            Triple(true, true, false) to InlineSearchBackStep.ClearSelection,
            Triple(false, true, false) to InlineSearchBackStep.ClearSelection,
            Triple(true, false, false) to InlineSearchBackStep.PassThrough,
            Triple(false, false, false) to InlineSearchBackStep.PassThrough
        )
        table.forEach { (inputs, expected) ->
            val (keyboard, selected, open) = inputs
            assertEquals(
                "keyboard=$keyboard selected=$selected open=$open",
                expected,
                inlineSearchBackStep(keyboardVisible = keyboard, selected = selected, open = open)
            )
        }
    }

    @Test
    fun `a selection in an open search with the keyboard up unwinds keyboard, selection, close - M5`() {
        // M5: Start's selection handler receives the press while the keyboard is still up. The rule
        // must answer with the keyboard first, keep the selection, and close only after both are gone.
        val presses = listOf(
            Pair(true, true),
            Pair(false, true),
            Pair(false, false)
        ).map { (keyboard, selected) -> inlineSearchBackStep(keyboardVisible = keyboard, selected = selected, open = true) }
        assertEquals(
            listOf(InlineSearchBackStep.HideKeyboard, InlineSearchBackStep.ClearSelection, InlineSearchBackStep.Close),
            presses
        )
    }

    @Test
    fun `a search with the keyboard up never closes on one press`() {
        val steps = listOf(true, false).map { keyboard ->
            inlineSearchBackStep(keyboardVisible = keyboard, selected = false, open = true)
        }
        assertEquals(listOf(InlineSearchBackStep.HideKeyboard, InlineSearchBackStep.Close), steps)
    }
}
