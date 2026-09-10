package com.rafaelpaula.beamdocs.documents.ui.list.components

import org.junit.Assert.assertEquals
import org.junit.Test

class InlineSearchBackStepTest {

    @Test
    fun `a focused field gives up focus before anything closes`() {
        assertEquals(
            InlineSearchBackStep.ReleaseFocus,
            inlineSearchBackStep(focused = true, expanded = true, query = "faktura")
        )
        assertEquals(
            InlineSearchBackStep.ReleaseFocus,
            inlineSearchBackStep(focused = true, expanded = false, query = "")
        )
    }

    @Test
    fun `an unfocused field that is still open closes`() {
        assertEquals(
            InlineSearchBackStep.Close,
            inlineSearchBackStep(focused = false, expanded = true, query = "")
        )
        assertEquals(
            InlineSearchBackStep.Close,
            inlineSearchBackStep(focused = false, expanded = false, query = "faktura")
        )
    }

    @Test
    fun `a closed field with a blank query lets Back through`() {
        assertEquals(
            InlineSearchBackStep.PassThrough,
            inlineSearchBackStep(focused = false, expanded = false, query = "")
        )
        assertEquals(
            InlineSearchBackStep.PassThrough,
            inlineSearchBackStep(focused = false, expanded = false, query = "   ")
        )
    }
}
