package com.rafaelpaula.beamdocs.signatures.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Where the selected element's toolbar goes in the view: above, below, over the element's top
 * when neither side has room, inside the view sideways, and nowhere once the element is out
 * of view. Pixels of a 400 x 600 view with a 200 x 60 toolbar.
 */
class SelectionToolbarPlacementTest {

    private val metrics = ToolbarPlacementMetrics(gapAbove = 8f, gapBelow = 32f, margin = 8f, arrowInset = 20f)

    @Test
    fun `above the element when it fits there, centred on it`() {
        val placement = place(ToolbarRect(150f, 300f, 250f, 340f))

        assertEquals(ToolbarSide.Above, placement?.side)
        assertEquals(232f, placement?.y)
        assertEquals(100f, placement?.x)
        assertEquals(100f, placement?.arrowX)
    }

    @Test
    fun `just enough room above still goes above`() {
        // 8 margin + 60 toolbar + 8 gap = 76.
        assertEquals(ToolbarSide.Above, place(ToolbarRect(150f, 76f, 250f, 100f))?.side)
        assertEquals(ToolbarSide.Below, place(ToolbarRect(150f, 75f, 250f, 100f))?.side)
    }

    @Test
    fun `below the element near the view's top, past the knob's touch area`() {
        val placement = place(ToolbarRect(150f, 10f, 250f, 50f))

        assertEquals(ToolbarSide.Below, placement?.side)
        assertEquals(82f, placement?.y)
    }

    @Test
    fun `over the element's top when it fills the view's height`() {
        val placement = place(ToolbarRect(0f, -100f, 400f, 700f))

        assertEquals(ToolbarSide.Over, placement?.side)
        assertEquals(8f, placement?.y)
    }

    @Test
    fun `sideways it stays inside the view and the arrow still points at the element`() {
        val atLeft = place(ToolbarRect(-20f, 300f, 40f, 340f))
        assertEquals(8f, atLeft?.x)
        assertEquals(20f, atLeft?.arrowX)

        val atRight = place(ToolbarRect(360f, 300f, 400f, 340f))
        assertEquals(192f, atRight?.x)
        // The element's middle is past the toolbar's rounded end: the arrow stops at the inset.
        assertEquals(180f, atRight?.arrowX)
    }

    @Test
    fun `a toolbar wider than the view is centred in it`() {
        val placement = SelectionToolbarPlacement.place(
            element = ToolbarRect(10f, 300f, 50f, 340f),
            viewWidth = 180f,
            viewHeight = 600f,
            toolbarWidth = 200f,
            toolbarHeight = 60f,
            metrics = metrics
        )

        assertEquals(-10f, placement?.x)
    }

    @Test
    fun `nothing once no part of the element is in view`() {
        assertNull(place(ToolbarRect(-100f, 300f, 0f, 340f)))
        assertNull(place(ToolbarRect(400f, 300f, 500f, 340f)))
        assertNull(place(ToolbarRect(150f, -50f, 250f, 0f)))
        assertNull(place(ToolbarRect(150f, 600f, 250f, 640f)))
    }

    @Test
    fun `a sliver of the element in view keeps the toolbar`() {
        assertEquals(ToolbarSide.Above, place(ToolbarRect(150f, 590f, 250f, 640f))?.side)
    }

    private fun place(element: ToolbarRect) = SelectionToolbarPlacement.place(
        element = element,
        viewWidth = 400f,
        viewHeight = 600f,
        toolbarWidth = 200f,
        toolbarHeight = 60f,
        metrics = metrics
    )
}
