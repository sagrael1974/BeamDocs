package com.rafaelpaula.beamdocs.documents.ui.list

import org.junit.Assert.assertSame
import org.junit.Test

class DocumentsPageCrossfadeTest {
    private data class Frame(val page: String, val version: Int)

    private val keyOf: (Frame) -> String = Frame::page
    private val pageA = Frame("a", 1)
    private val pageB = Frame("b", 1)
    private val pageBLater = Frame("b", 2)

    @Test
    fun `the first frame is shown`() {
        assertSame(pageA, pageFrameToShow(pageA, target = null, current = null, keyOf = keyOf))
    }

    @Test
    fun `with no change running a new frame of the page is shown at once`() {
        assertSame(pageBLater, pageFrameToShow(pageBLater, target = pageB, current = pageB, keyOf = keyOf))
    }

    @Test
    fun `a new page starts its change`() {
        assertSame(pageB, pageFrameToShow(pageB, target = pageA, current = pageA, keyOf = keyOf))
    }

    @Test
    fun `a new frame of the incoming page is held while its change runs`() {
        assertSame(pageB, pageFrameToShow(pageBLater, target = pageB, current = pageA, keyOf = keyOf))
    }

    @Test
    fun `a frame of another page retargets a running change at once`() {
        val pageC = Frame("c", 1)
        assertSame(pageC, pageFrameToShow(pageC, target = pageB, current = pageA, keyOf = keyOf))
        val backToA = Frame("a", 2)
        assertSame(backToA, pageFrameToShow(backToA, target = pageB, current = pageA, keyOf = keyOf))
    }
}
