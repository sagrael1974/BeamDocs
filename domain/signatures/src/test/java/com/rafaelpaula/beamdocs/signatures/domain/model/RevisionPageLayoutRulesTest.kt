package com.rafaelpaula.beamdocs.signatures.domain.model

import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Page tools K1 (reset), P3-a (rotation of a page with elements) and K2 (elements travel with pages). */
class RevisionPageLayoutRulesTest {
    private val source = PageLayout.identity(3)
    private val reordered = layout(listOf(2, 0, 1), listOf(0, 0, 0))
    private val rotated = layout(listOf(0, 1, 2), listOf(0, 90, 0))
    private val element = RevisionElement(1, StampContent.Text("Sample", TextStampKind.Text), SignaturePlacement(1, .2f, .3f, .4f), 4f)

    @Test
    fun `only no elements with the source layout is a reset`() {
        assertTrue(RevisionPageLayoutRules.isReset(emptyList(), source))
        assertFalse("a reorder alone is a revision", RevisionPageLayoutRules.isReset(emptyList(), reordered))
        assertFalse("a rotation alone is a revision", RevisionPageLayoutRules.isReset(emptyList(), rotated))
        assertFalse(RevisionPageLayoutRules.isReset(listOf(element), source))
    }

    @Test
    fun `a page with an element keeps its rotation but may move`() {
        val withElementOnSourcePage2 = listOf(1)

        assertFalse(
            "rotating the page with the element",
            RevisionPageLayoutRules.keepsRotationOfPagesWithElements(source, rotated, withElementOnSourcePage2)
        )
        assertTrue(
            "moving the page with the element",
            RevisionPageLayoutRules.keepsRotationOfPagesWithElements(source, reordered, withElementOnSourcePage2)
        )
        assertTrue(
            "rotating a page without elements",
            RevisionPageLayoutRules.keepsRotationOfPagesWithElements(source, layout(listOf(0, 1, 2), listOf(270, 0, 180)), withElementOnSourcePage2)
        )
        assertTrue(
            "a page already rotated in the committed revision keeps that rotation",
            RevisionPageLayoutRules.keepsRotationOfPagesWithElements(rotated, layout(listOf(1, 2, 0), listOf(0, 90, 0)), withElementOnSourcePage2)
        )
        assertFalse(
            "and may not return to no rotation while it has an element",
            RevisionPageLayoutRules.keepsRotationOfPagesWithElements(rotated, source, withElementOnSourcePage2)
        )
        assertFalse("another page count", RevisionPageLayoutRules.keepsRotationOfPagesWithElements(source, PageLayout.identity(2), emptyList()))
        assertFalse("an element outside the document", RevisionPageLayoutRules.keepsRotationOfPagesWithElements(source, source, listOf(3)))
    }

    /** K2 order 3-1-2: display 1 = source 3, display 2 = source 1, display 3 = source 2 (one-based). */
    @Test
    fun `an element travels with its source page through a reorder`() {
        val onSourcePage2 = element.placement

        val shown = onSourcePage2.onDisplayPage(reordered)

        assertEquals("source page 2 is displayed third", 2, shown.pageIndex)
        assertEquals(onSourcePage2.copy(pageIndex = 2), shown)
        assertEquals("an element added on the third displayed page belongs to source page 2", 1, shown.onSourcePage(reordered).pageIndex)
        assertEquals(onSourcePage2, shown.onSourcePage(reordered))
        assertEquals(onSourcePage2, onSourcePage2.onDisplayPage(source))
    }

    private fun layout(order: List<Int>, rotations: List<Int>) = requireNotNull(PageLayout.of(order, rotations))
}
