package com.rafaelpaula.beamdocs.documents.ui.list.components

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * P4-AC1: the rule's table (App Flow, Search; supersedes the 2026-09-16 focus step): a visible
 * keyboard hides before anything closes, an open search without a keyboard closes, a closed one lets
 * Back through. Every combination of the two inputs is listed once.
 */
class InlineSearchBackStepTest {

    @Test
    fun `a visible keyboard hides first and the search stays open`() {
        assertEquals(
            InlineSearchBackStep.HideKeyboard,
            inlineSearchBackStep(keyboardVisible = true, open = true)
        )
    }

    @Test
    fun `an open search without a keyboard closes in one press`() {
        assertEquals(
            InlineSearchBackStep.Close,
            inlineSearchBackStep(keyboardVisible = false, open = true)
        )
    }

    @Test
    fun `a closed search lets Back through whatever the keyboard does`() {
        assertEquals(
            InlineSearchBackStep.PassThrough,
            inlineSearchBackStep(keyboardVisible = false, open = false)
        )
        assertEquals(
            InlineSearchBackStep.PassThrough,
            inlineSearchBackStep(keyboardVisible = true, open = false)
        )
    }

    @Test
    fun `a search with the keyboard up never closes on one press - M5`() {
        // M5: once a cleared selection re-enables the handler, the press reaches the app while the
        // keyboard is still up. The rule must answer with the keyboard, not with the close.
        val steps = listOf(true, false).map { keyboard -> inlineSearchBackStep(keyboardVisible = keyboard, open = true) }
        assertEquals(listOf(InlineSearchBackStep.HideKeyboard, InlineSearchBackStep.Close), steps)
    }
}
