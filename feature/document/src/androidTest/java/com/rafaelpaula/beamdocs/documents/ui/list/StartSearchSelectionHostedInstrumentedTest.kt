package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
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
 * binding and [DocumentsViewModel], stays as it was while the folder rows lose theirs. Synthetic
 * documents only.
 */
@RunWith(AndroidJUnit4::class)
class StartSearchSelectionHostedInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = StartReturnScene(composeRule)

    @After
    fun tearDown() = scene.tearDown()

    @Test
    fun p3Ac3ALongPressedStartHitIsSelectedATapTogglesASecondAndClearKeepsTheQuery() {
        scene.start(StartReturnScene.documents(3)) { scene.ProductionBindingRoute(startEntry, isCurrentBackStackEntry = true) }
        scene.settle()
        composeRule.onNode(
            hasTestTag(DocumentListTestTags.HomeSearchField) and hasAnyAncestor(hasTestTag(DocumentListTestTags.TopBar))
        ).performClick()
        scene.settle()
        field().performTextInput(QUERY)
        scene.settle()
        assertEquals("every document is a hit", setOf(1L, 2L, 3L), (1L..3L).filter { scene.count(hit(it)) > 0 }.toSet())

        composeRule.onNode(hit(2L)).performTouchInput { longClick() }
        scene.settle()
        assertEquals("the long-pressed hit is selected", setOf(2L), selectedHits())
        assertEquals("the selection bar shows one", 1, scene.count(hasText(count(1))))

        composeRule.onNode(hit(3L)).performClick()
        scene.settle()
        assertEquals("a tap toggles a second hit", setOf(2L, 3L), selectedHits())
        assertEquals("the selection bar shows two", 1, scene.count(hasText(count(2))))

        composeRule.onNode(hasContentDescription(scene.string(R.string.cd_clear_selection))).performClick()
        scene.settle()
        assertEquals("clear leaves nothing selected", emptySet<Long>(), selectedHits())
        assertEquals("the selection bar is gone", 0, scene.count(hasText(count(2))))
        assertEquals("Search stays", 1, scene.count(hasTestTag(DocumentListTestTags.SearchOverlay)))
        assertEquals("the query is kept", 1, scene.count(hasSetTextAction() and hasText(QUERY) and inOverlay()))
        assertEquals("the hits stay", setOf(1L, 2L, 3L), (1L..3L).filter { scene.count(hit(it)) > 0 }.toSet())
    }

    private fun field(): SemanticsNodeInteraction = composeRule.onNode(hasSetTextAction() and inOverlay())

    private fun inOverlay(): SemanticsMatcher = hasAnyAncestor(hasTestTag(DocumentListTestTags.SearchOverlay))

    private fun hit(id: Long): SemanticsMatcher = hasTestTag(DocumentListTestTags.card(id)) and inOverlay()

    private fun selectedHits(): Set<Long> = (1L..3L).filter { id ->
        scene.count(isSelected() and inOverlay() and (hasTestTag(DocumentListTestTags.card(id)) or
            hasAnyAncestor(hasTestTag(DocumentListTestTags.card(id))))) > 0
    }.toSet()

    private fun count(n: Int): String = composeRule.activity.getString(R.string.selection_count, n)

    private companion object {
        const val QUERY = "Document"
    }
}
