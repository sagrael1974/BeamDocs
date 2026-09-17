package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.runtime.saveable.SaverScope
import org.junit.Assert.assertEquals
import org.junit.Test

class InlineSearchStateSaverTest {

    private val scope = SaverScope { true }

    private fun roundTrip(state: InlineSearchState): InlineSearchState {
        val saved = with(InlineSearchState.Saver) { scope.save(state) }!!
        return InlineSearchState.Saver.restore(saved)!!
    }

    @Test
    fun `an open focused search reopens with a focus request`() {
        val restored = roundTrip(InlineSearchState(expanded = true, focused = true, openRequestVersion = 4))

        assertEquals(InlineSearchState(expanded = true, focused = true, openRequestVersion = 1), restored)
    }

    @Test
    fun `an open search the user left stays open without taking focus`() {
        val restored = roundTrip(InlineSearchState(expanded = true, focused = false, openRequestVersion = 2))

        assertEquals(InlineSearchState(expanded = true, focused = false, openRequestVersion = 0), restored)
    }

    @Test
    fun `a closed search stays closed`() {
        assertEquals(InlineSearchState(), roundTrip(InlineSearchState()))
    }
}
