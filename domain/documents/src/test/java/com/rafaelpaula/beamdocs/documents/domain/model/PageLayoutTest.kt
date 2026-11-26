package com.rafaelpaula.beamdocs.documents.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Page tools K1-K3: the page layout of a revision and its one display <-> source mapping. */
class PageLayoutTest {

    @Test
    fun `identity is the source layout of every page in order without extra rotation`() {
        val identity = PageLayout.identity(3)

        assertTrue(identity.isSource)
        assertEquals(listOf(0, 1, 2), identity.displayOrder)
        assertEquals(listOf(0, 0, 0), identity.extraRotations)
        assertEquals(3, identity.pageCount)
        assertEquals(identity, PageLayout.of(listOf(0, 1, 2), listOf(0, 0, 0)))
        assertThrows(IllegalArgumentException::class.java) { PageLayout.identity(0) }
    }

    @Test
    fun `only a full permutation with quarter-turn rotations is a layout`() {
        assertNotNull(PageLayout.of(listOf(2, 0, 1), listOf(0, 90, 180)))
        assertNotNull(PageLayout.of(listOf(0), listOf(270)))

        assertNull("45 degrees", PageLayout.of(listOf(0, 1), listOf(0, 45)))
        assertNull("360 is not stored", PageLayout.of(listOf(0, 1), listOf(360, 0)))
        assertNull("negative", PageLayout.of(listOf(0, 1), listOf(-90, 0)))
        assertNull("repeated index", PageLayout.of(listOf(0, 0, 2), listOf(0, 0, 0)))
        assertNull("missing index", PageLayout.of(listOf(0, 1, 3), listOf(0, 0, 0)))
        assertNull("index out of range", PageLayout.of(listOf(-1, 0), listOf(0, 0)))
        assertNull("rotation list shorter", PageLayout.of(listOf(1, 0), listOf(0)))
        assertNull("empty", PageLayout.of(emptyList(), emptyList()))
    }

    @Test
    fun `a reorder or a rotation alone is not the source layout`() {
        assertFalse(requireNotNull(PageLayout.of(listOf(1, 0), listOf(0, 0))).isSource)
        assertFalse(requireNotNull(PageLayout.of(listOf(0, 1), listOf(0, 90))).isSource)
    }

    /** K2 order 3-1-2: display 1 = source 3, display 2 = source 1, display 3 = source 2 (one-based). */
    @Test
    fun `display and source indices map to each other and back`() {
        val layout = requireNotNull(PageLayout.of(listOf(2, 0, 1), listOf(0, 90, 0)))

        assertEquals(listOf(2, 0, 1), (0 until 3).map(layout::sourceIndexOf))
        assertEquals(listOf(1, 2, 0), (0 until 3).map(layout::displayIndexOf))
        (0 until 3).forEach { index ->
            assertEquals(index, layout.displayIndexOf(layout.sourceIndexOf(index)))
            assertEquals(index, layout.sourceIndexOf(layout.displayIndexOf(index)))
        }
        assertEquals("the rotation belongs to source page 2, shown third", 90, layout.extraRotationOf(1))
        assertEquals(90, layout.extraRotationOf(layout.sourceIndexOf(2)))
    }

    @Test
    fun `the layout is copied so a caller cannot change it afterwards`() {
        val order = mutableListOf(1, 0)
        val layout = requireNotNull(PageLayout.of(order, listOf(0, 0)))

        order[0] = 0

        assertEquals(listOf(1, 0), layout.displayOrder)
    }
}
