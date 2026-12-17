package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * P3-AC3 (szukaj-b P3, SR-25): document selection in Start's Search, hosted over the production
 * route action handler and [DocumentsViewModel] ([DocumentsHostedRouteScene] opened on Start), stays
 * as it was while Search's folder rows lose theirs. Synthetic documents only.
 */
@RunWith(AndroidJUnit4::class)
class StartSearchSelectionHostedInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = DocumentsHostedRouteScene(composeRule)

    @After
    fun tearDown() = scene.tearDown()

    @Test
    fun p3Ac3ALongPressedStartHitIsSelectedATapTogglesASecondAndClearKeepsTheQuery() {
        scene.start(folders = emptyList(), documents = DOCUMENTS, startOnHome = true)
        composeRule.onNode(
            hasTestTag(DocumentListTestTags.HomeSearchField) and hasAnyAncestor(hasTestTag(DocumentListTestTags.TopBar)),
            useUnmergedTree = true
        ).performClick()
        scene.settle()
        field().performTextInput(QUERY)
        scene.settle()
        assertEquals("the view model has the query", QUERY, scene.viewModel.searchQuery.value)
        assertEquals("every document is a hit", IDS, hits())

        composeRule.onNode(hit(2L)).performTouchInput { longClick() }
        scene.settle()
        assertEquals("the long-pressed hit is selected", setOf(2L), selectedHits())
        assertEquals("the selection bar shows one", 1, scene.count(hasText(count(1)) and inOverlay()))

        composeRule.onNode(hit(3L)).performClick()
        scene.settle()
        assertEquals("a tap toggles a second hit on", setOf(2L, 3L), selectedHits())
        assertEquals("the selection bar shows two", 1, scene.count(hasText(count(2)) and inOverlay()))
        composeRule.onNode(hit(3L)).performClick()
        scene.settle()
        assertEquals("a second tap toggles it off", setOf(2L), selectedHits())
        composeRule.onNode(hit(3L)).performClick()
        scene.settle()
        assertEquals(setOf(2L, 3L), selectedHits())

        composeRule.onNode(hasContentDescription(scene.string(R.string.cd_clear_selection))).performClick()
        scene.settle()
        assertEquals("clear leaves nothing selected", emptySet<Long>(), selectedHits())
        assertEquals("the selection bar is gone", 0, scene.count(hasText(count(2)) and inOverlay()))
        assertEquals("Search stays", 1, scene.count(hasTestTag(DocumentListTestTags.SearchOverlay)))
        assertEquals("the query is kept", 1, scene.count(hasSetTextAction() and hasText(QUERY) and inOverlay()))
        assertEquals("the hits stay", IDS, hits())
        assertEquals("nothing was written", emptyList<String>(), scene.library.writes)
    }

    private fun field(): SemanticsNodeInteraction =
        composeRule.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag(DocumentListTestTags.SearchField)))

    private fun inOverlay(): SemanticsMatcher = hasAnyAncestor(hasTestTag(DocumentListTestTags.SearchOverlay))

    /** A hit in Search: the card's own tag, or Start's card tag with that document's title. */
    private fun hit(id: Long): SemanticsMatcher = inOverlay() and (hasTestTag(DocumentListTestTags.card(id)) or
        (hasTestTag(DocumentListTestTags.HomeRecentCard) and hasAnyDescendant(hasText("Document $id", substring = true))))

    private fun hits(): Set<Long> = IDS.filter { scene.count(hit(it)) > 0 }.toSet()

    private fun selectedHits(): Set<Long> = IDS.filter { id ->
        scene.count(isSelected() and (hit(id) or hasAnyAncestor(hit(id)))) > 0
    }.toSet()

    private fun count(n: Int): String = composeRule.activity.getString(R.string.selection_count, n)

    private companion object {
        const val QUERY = "Document"
        val IDS = setOf(1L, 2L, 3L)

        /** Newest first, as the recent query returns them; synthetic, without thumbnails. */
        val DOCUMENTS = listOf(3L, 2L, 1L).map { id -> viewModelTestDocument(id = id, thumbnailRef = null) }
    }
}
