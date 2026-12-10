package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.DOM_NAME
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.Q10
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.Q10_MARKER
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.Q11
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.S2_IDS
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.seedS2
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubTestTags
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * C7: a folder's list keeps its position after inline Search (scope AC1, AC3, AC8 in
 * `tmp/c7-folder-search-position/scope.md`), in the hosted Dokumenty tab
 * ([DocumentsHostedRouteScene]) with its own anchor ([FolderSearchPositionProbe]) and shared steps
 * ([FolderSearchPositionSteps]). Each trial captures the anchor before Search and compares it once
 * the unfiltered result is presented and the screen is at rest; the bar title is asserted at rest.
 * Synthetic names only.
 */
@RunWith(AndroidJUnit4::class)
class FolderSearchPositionHostedInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val steps = FolderSearchPositionSteps(composeRule)
    private val scene get() = steps.scene
    private val probe get() = steps.probe

    @After
    fun tearDown() = steps.tearDown()

    /** AC1 (a): Q11 from a scrolled `Dom`, left by the Back sequence: the anchor before Search. */
    @Test
    fun ac1aAQueryThatFilteredLeftByBackReturnsToTheAnchor() {
        val before = steps.scrolledDomWithQ11()
        steps.leaveByBack()
        steps.assertAtRest("AC1 (a)", before, title = DOM_NAME)
    }

    /** AC1 (b): the same, left by the search bar's close arrow. */
    @Test
    fun ac1bAQueryThatFilteredLeftByTheArrowReturnsToTheAnchor() {
        val before = steps.scrolledDomWithQ11()
        composeRule.onNode(hasContentDescription(scene.string(R.string.cd_search_close))).performClick()
        scene.settle()
        steps.assertSearchLeft()
        steps.assertAtRest("AC1 (b)", before, title = DOM_NAME)
    }

    /**
     * AC1 (a), frames before the stream: the Back sequence goes through the activity's dispatcher
     * with the stream scheduler held, so frames are drawn after Search closes and before the 300 ms
     * debounce lets the blank query through, as when a user presses Back.
     * [ac1aAQueryThatFilteredLeftByBackReturnsToTheAnchor] keeps the settled shape (the scene's `back()` passes the debounce before a frame is drawn),
     * which stage 1 showed red on the base; only this shape tells the rule that reads the result's
     * identity from one that reads the live query field (MU3), because they differ only in that window.
     */
    @Test
    fun ac1aFramesBeforeTheStreamLeftByBackReturnToTheAnchor() {
        val before = steps.scrolledDomWithQ11()
        steps.leaveByBackHoldingStream()
        scene.settle()
        steps.assertAtRest("AC1 (a) frames before the stream", before, title = DOM_NAME)
    }

    /**
     * AC1 (b), frames before the stream: the close arrow, then frames drawn before the stream
     * scheduler passes the debounce, then the stream. Both shapes exist for the reason given at
     * [ac1aFramesBeforeTheStreamLeftByBackReturnToTheAnchor].
     */
    @Test
    fun ac1bFramesBeforeTheStreamLeftByTheArrowReturnToTheAnchor() {
        val before = steps.scrolledDomWithQ11()
        composeRule.onNode(hasContentDescription(scene.string(R.string.cd_search_close))).performClick()
        composeRule.waitForIdle()
        steps.assertSearchLeft()
        scene.settle()
        steps.assertAtRest("AC1 (b) frames before the stream", before, title = DOM_NAME)
    }

    /** AC3 (a): the top of `Dom`, Search opened and left without a query. */
    @Test
    fun ac3aAtTheTopSearchWithoutAQueryKeepsHeroHeadingAndFirstCard() {
        val before = steps.topOfDom()
        steps.openSearch()
        steps.leaveByBack()
        steps.assertAtRest("AC3 (a)", before, title = null)
    }

    /** AC3 (b): the top of `Dom`, Q11, left by Back. */
    @Test
    fun ac3bAtTheTopAQueryKeepsHeroHeadingAndFirstCard() {
        val before = steps.topOfDom()
        steps.openSearch()
        steps.typeQuery(Q11)
        steps.leaveByBack()
        steps.assertAtRest("AC3 (b)", before, title = null)
    }

    /** AC3 (c): `Dom` scrolled by half the hero's height, Q11, left by Back. */
    @Test
    fun ac3cHalfwayIntoTheHeroAQueryKeepsTheHeroOffset() {
        steps.openDom()
        probe.scrollBy(probe.heroHeight() / 2f)
        scene.settle()
        val before = probe.anchor()
        val heroTop = requireNotNull(before.heroTop) { "the hero intersects the viewport: $before" }
        assertTrue("the hero's top is above the list's top by a non-zero amount: $before", heroTop < -FolderSearchPositionProbe.TOLERANCE_PX)
        assertTrue("the heading intersects the viewport: $before", before.headingTop != null)
        probe.assertBarTitle("AC3 (c) before Search", null)
        steps.openSearch()
        steps.typeQuery(Q11)
        steps.leaveByBack()
        steps.assertAtRest("AC3 (c)", before, title = null)
    }

    /** AC8 (a): nested `Bez folderu` from the hub's neutral tile, Q10, left by Back. */
    @Test
    fun ac8aNestedBezFolderuReturnsToTheAnchorAfterAQuery() {
        steps.start(seedS2(), S2_IDS)
        composeRule.onNodeWithTag(FolderHubTestTags.Unfiled).performClick()
        scene.settle()
        assertEquals(DocumentsHostedRouteScene.LIST, scene.currentRoute())
        unfiledWithQ10AndBack("AC8 (a)")
        assertEquals("AC8 (a): still the nested list", DocumentsHostedRouteScene.LIST, scene.currentRoute())
    }

    /** AC8 (b): the unfiled list reached by `Pokaż` after moving document 2 of `Dom` to no folder. */
    @Test
    fun ac8bTheUnfiledListOfPokazReturnsToTheAnchorAfterAQuery() {
        steps.start(seedS2(), S2_IDS)
        composeRule.runOnUiThread { scene.viewModel.onAction(DocumentsAction.MoveDocumentToFolder(MOVED, null)) }
        steps.tapSnackbarShow()
        assertEquals("the unfiled list on the Foldery route", FolderFilter.Unfiled, scene.viewModel.currentFilter.value)
        assertEquals(DocumentsHostedRouteScene.FOLDERS, scene.currentRoute())
        assertTrue("document 2 is unfiled now", scene.library.documents.documents.value.single { it.id == MOVED }.folderId == null)
        unfiledWithQ10AndBack("AC8 (b)")
        assertEquals("AC8 (b): still the unfiled list", FolderFilter.Unfiled, scene.viewModel.currentFilter.value)
    }

    /** The unfiled list scrolled until its hero is off screen and card 105 is visible; Q10; Back. */
    private fun unfiledWithQ10AndBack(trial: String) {
        steps.scrollTo(UNFILED_SCROLLED_INDEX)
        val title = scene.string(R.string.unfiled_documents)
        assertFalse("$trial: the hero is off screen", probe.heroVisible())
        assertTrue("$trial: the marker card $Q10_MARKER is visible before Search", probe.cardVisible(Q10_MARKER))
        probe.assertBarTitle("$trial before Search", title)
        val before = probe.anchor()
        steps.openSearch()
        steps.typeQuery(Q10)
        assertFalse("$trial: the marker card is gone under Q10", Q10_MARKER in probe.composedCards())
        assertTrue("$trial: only Q10's hits: ${probe.composedCards()}", probe.composedCards().all { it in 110L..119L })
        steps.leaveByBack()
        steps.assertAtRest(trial, before, title = title)
    }

    private companion object {
        const val UNFILED_SCROLLED_INDEX = 13
        const val MOVED = 2L
    }
}
