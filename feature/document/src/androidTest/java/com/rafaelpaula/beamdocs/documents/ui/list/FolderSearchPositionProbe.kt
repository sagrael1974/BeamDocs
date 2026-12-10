package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.ui.list.components.FolderInteriorTestTags
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/**
 * Where a folder list stands, for C7 (a folder's list keeps its position after inline Search).
 *
 * The anchor is the first document card that intersects the list's viewport (the node
 * [DocumentListTestTags.List]) and its unclipped top measured from the list's unclipped top
 * (`getUnclippedBoundsInRoot`), plus the unclipped tops of the hero and of the heading where they
 * intersect the viewport. Two anchors are the same within [TOLERANCE_PX] pixels. The bar title is
 * asserted separately and only at rest. Synthetic names only.
 */
internal class FolderSearchPositionProbe(private val rule: StartReturnRule, private val ids: List<Long>) {

    /** Tops in pixels from the list's unclipped top; null where the item does not intersect the viewport. */
    data class Anchor(val card: Long, val cardTop: Float, val heroTop: Float?, val headingTop: Float?)

    private data class Span(val top: Float, val bottom: Float)

    private val inList = hasAnyAncestor(hasTestTag(DocumentListTestTags.List))

    fun anchor(): Anchor {
        val list = viewport()
        val cards = ids.mapNotNull { id -> span(hasTestTag(DocumentListTestTags.card(id)), list)?.let { id to it } }
        val first = cards.minByOrNull { it.second.top }
        requireNotNull(first) { "no document card intersects the list's viewport" }
        return Anchor(
            card = first.first,
            cardTop = first.second.top - list.top,
            heroTop = span(hasTestTag(FolderInteriorTestTags.Hero), list)?.let { it.top - list.top },
            headingTop = span(hasTestTag(FolderInteriorTestTags.Heading), list)?.let { it.top - list.top }
        )
    }

    /** True when [id]'s card is composed in the list and intersects its viewport. */
    fun cardVisible(id: Long): Boolean = span(hasTestTag(DocumentListTestTags.card(id)), viewport()) != null

    /** The ids of the cards that intersect the list's viewport, from the top. */
    fun cardsFromTop(): List<Long> {
        val list = viewport()
        return ids.mapNotNull { id -> span(hasTestTag(DocumentListTestTags.card(id)), list)?.let { id to it.top } }
            .sortedBy { it.second }
            .map { it.first }
    }

    /** The ids of every card composed in the list, whatever its position. */
    fun composedCards(): List<Long> = ids.filter { count(hasTestTag(DocumentListTestTags.card(it)) and inList) > 0 }

    fun heroVisible(): Boolean = count(hasTestTag(FolderInteriorTestTags.Hero) and inList) > 0 &&
        span(hasTestTag(FolderInteriorTestTags.Hero), viewport()) != null

    /** The hero's unclipped height in pixels. */
    fun heroHeight(): Float = rule.onNode(hasTestTag(FolderInteriorTestTags.Hero) and inList, useUnmergedTree = true)
        .getUnclippedBoundsInRoot().let { (it.bottom - it.top).value * rule.density.density }

    /** Scrolls the list by [pixels] through its semantics scroll action. */
    fun scrollBy(pixels: Float) {
        rule.onNodeWithTag(DocumentListTestTags.List).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, pixels) }
    }

    fun assertSameAnchor(phase: String, before: Anchor, after: Anchor) {
        assertEquals("$phase: the anchor card (before $before, after $after)", before.card, after.card)
        assertNear("$phase: the anchor card's top (before $before, after $after)", before.cardTop, after.cardTop)
        assertNear("$phase: the hero's top (before $before, after $after)", before.heroTop, after.heroTop)
        assertNear("$phase: the heading's top (before $before, after $after)", before.headingTop, after.headingTop)
    }

    /** The bar title at rest: [expected], or no title when null. */
    fun assertBarTitle(phase: String, expected: String?) {
        val matcher = hasTestTag(FolderInteriorTestTags.BarTitle)
        if (expected == null) {
            assertEquals("$phase: no bar title", 0, count(matcher))
            return
        }
        assertEquals("$phase: one bar title", 1, count(matcher))
        val node = rule.onNode(matcher, useUnmergedTree = true).fetchSemanticsNode()
        assertEquals("$phase: the bar title", expected, node.config.getOrNull(SemanticsProperties.Text)?.joinToString())
        val layouts = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        assertEquals("$phase: the title in one line", 1, layouts.single().lineCount)
    }

    private fun assertNear(message: String, expected: Float?, actual: Float?) {
        if (expected == null || actual == null) {
            assertEquals(message, expected, actual)
            return
        }
        assertTrue(message, abs(expected - actual) <= TOLERANCE_PX)
    }

    private fun viewport(): Span {
        val bounds = rule.onNodeWithTag(DocumentListTestTags.List).getUnclippedBoundsInRoot()
        return Span(bounds.top.value * rule.density.density, bounds.bottom.value * rule.density.density)
    }

    /** [matcher]'s single node inside the list, when it has a height and intersects [list]. */
    private fun span(matcher: SemanticsMatcher, list: Span): Span? {
        val inside = matcher and inList
        if (count(inside) != 1) return null
        val bounds = rule.onNode(inside, useUnmergedTree = true).getUnclippedBoundsInRoot()
        val top = bounds.top.value * rule.density.density
        val bottom = bounds.bottom.value * rule.density.density
        if (bottom - top <= 0f) return null
        return if (top < list.bottom && bottom > list.top) Span(top, bottom) else null
    }

    private fun count(matcher: SemanticsMatcher): Int =
        rule.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes().size

    companion object {
        const val TOLERANCE_PX = 2f

        const val DOM = 1L
        const val EMPTY = 3L
        const val OTHER = 5L
        const val DOM_NAME = "Dom"
        const val DOM_COUNT = 20

        /** Q11 keeps 1 and 10-19 of Dom's rows and drops 2-9 and 20; its marker card is 8. */
        const val Q11 = "Document 1"
        const val Q11_MARKER = 8L
        val Q11_HITS = listOf(1L) + (10L..19L)

        /** Q10 keeps 110-119 of the unfiled rows and drops the others; its marker card is 105. */
        const val Q10 = "Document 11"
        const val Q10_MARKER = 105L

        val S1_IDS = (1L..25L).toList()
        val S2_IDS = S1_IDS + (101L..120L)

        val FOLDERS = listOf(
            FolderItem(DOM, DOM_NAME, 1L),
            FolderItem(EMPTY, "Synthetic Empty", 2L),
            FolderItem(OTHER, "Synthetic Other", 3L)
        )

        /** S1: 1-20 in Dom, 21-22 in Synthetic Other, 23-25 unfiled. */
        fun seedS1(): List<DocumentItem> = S1_IDS.map { id ->
            val folderId = when {
                id <= DOM_COUNT -> DOM
                id <= 22L -> OTHER
                else -> null
            }
            viewModelTestDocument(id = id, thumbnailRef = null, folderId = folderId)
        }

        /** S2: S1 plus the unfiled documents 101-120. */
        fun seedS2(): List<DocumentItem> =
            seedS1() + (101L..120L).map { id -> viewModelTestDocument(id = id, thumbnailRef = null, folderId = null) }
    }
}
