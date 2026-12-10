package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Anchor
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.DOM
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.DOM_NAME
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.FOLDERS
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.Q10
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.Q10_MARKER
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.Q11
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.Q11_HITS
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.Q11_MARKER
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.S1_IDS
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.S2_IDS
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.seedS1
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.seedS2
import com.rafaelpaula.beamdocs.documents.ui.list.components.FolderInteriorTestTags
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
 * ([DocumentsHostedRouteScene]) with its own anchor ([FolderSearchPositionProbe]). Each trial
 * captures the anchor before Search and compares it once the unfiltered result is presented and the
 * screen is at rest; the bar title is asserted at rest. Synthetic names only.
 */
@RunWith(AndroidJUnit4::class)
class FolderSearchPositionHostedInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = DocumentsHostedRouteScene(composeRule)
    private val inBar = hasAnyAncestor(hasTestTag(FolderInteriorTestTags.Bar))
    private lateinit var probe: FolderSearchPositionProbe

    @After
    fun tearDown() = scene.tearDown()

    /** AC1 (a): Q11 from a scrolled `Dom`, left by the Back sequence: the anchor before Search. */
    @Test
    fun ac1aAQueryThatFilteredLeftByBackReturnsToTheAnchor() {
        val before = scrolledDomWithQ11()
        leaveByBack()
        assertAtRest("AC1 (a)", before, title = DOM_NAME)
    }

    /** AC1 (b): the same, left by the search bar's close arrow. */
    @Test
    fun ac1bAQueryThatFilteredLeftByTheArrowReturnsToTheAnchor() {
        val before = scrolledDomWithQ11()
        composeRule.onNode(hasContentDescription(scene.string(R.string.cd_search_close))).performClick()
        scene.settle()
        assertSearchLeft()
        assertAtRest("AC1 (b)", before, title = DOM_NAME)
    }

    /** AC3 (a): the top of `Dom`, Search opened and left without a query. */
    @Test
    fun ac3aAtTheTopSearchWithoutAQueryKeepsHeroHeadingAndFirstCard() {
        val before = topOfDom()
        openSearch()
        leaveByBack()
        assertAtRest("AC3 (a)", before, title = null)
    }

    /** AC3 (b): the top of `Dom`, Q11, left by Back. */
    @Test
    fun ac3bAtTheTopAQueryKeepsHeroHeadingAndFirstCard() {
        val before = topOfDom()
        openSearch()
        typeQuery(Q11)
        leaveByBack()
        assertAtRest("AC3 (b)", before, title = null)
    }

    /** AC3 (c): `Dom` scrolled by half the hero's height, Q11, left by Back. */
    @Test
    fun ac3cHalfwayIntoTheHeroAQueryKeepsTheHeroOffset() {
        openDom()
        probe.scrollBy(probe.heroHeight() / 2f)
        scene.settle()
        val before = probe.anchor()
        val heroTop = requireNotNull(before.heroTop) { "the hero intersects the viewport: $before" }
        assertTrue("the hero's top is above the list's top by a non-zero amount: $before", heroTop < -FolderSearchPositionProbe.TOLERANCE_PX)
        assertTrue("the heading intersects the viewport: $before", before.headingTop != null)
        probe.assertBarTitle("AC3 (c) before Search", null)
        openSearch()
        typeQuery(Q11)
        leaveByBack()
        assertAtRest("AC3 (c)", before, title = null)
    }

    /** AC8 (a): nested `Bez folderu` from the hub's neutral tile, Q10, left by Back. */
    @Test
    fun ac8aNestedBezFolderuReturnsToTheAnchorAfterAQuery() {
        start(seedS2(), S2_IDS)
        composeRule.onNodeWithTag(FolderHubTestTags.Unfiled).performClick()
        scene.settle()
        assertEquals(DocumentsHostedRouteScene.LIST, scene.currentRoute())
        unfiledWithQ10AndBack("AC8 (a)")
        assertEquals("AC8 (a): still the nested list", DocumentsHostedRouteScene.LIST, scene.currentRoute())
    }

    /** AC8 (b): the unfiled list reached by `Pokaż` after moving document 2 of `Dom` to no folder. */
    @Test
    fun ac8bTheUnfiledListOfPokazReturnsToTheAnchorAfterAQuery() {
        start(seedS2(), S2_IDS)
        composeRule.runOnUiThread { scene.viewModel.onAction(DocumentsAction.MoveDocumentToFolder(MOVED, null)) }
        tapSnackbarShow()
        assertEquals("the unfiled list on the Foldery route", FolderFilter.Unfiled, scene.viewModel.currentFilter.value)
        assertEquals(DocumentsHostedRouteScene.FOLDERS, scene.currentRoute())
        assertTrue("document 2 is unfiled now", scene.library.documents.documents.value.single { it.id == MOVED }.folderId == null)
        unfiledWithQ10AndBack("AC8 (b)")
        assertEquals("AC8 (b): still the unfiled list", FolderFilter.Unfiled, scene.viewModel.currentFilter.value)
    }

    /** `Dom` scrolled until the hero is off screen and the marker card is visible; Q11 presented. */
    private fun scrolledDomWithQ11(): Anchor {
        openDom()
        scrollTo(SCROLLED_INDEX)
        assertFalse("the hero is off screen", probe.heroVisible())
        assertTrue("the marker card ${Q11_MARKER} is visible before Search", probe.cardVisible(Q11_MARKER))
        probe.assertBarTitle("before Search", DOM_NAME)
        val before = probe.anchor()
        openSearch()
        typeQuery(Q11)
        assertFalse("the marker card is gone under Q11", Q11_MARKER in probe.composedCards())
        assertTrue("only Q11's hits: ${probe.composedCards()}", probe.composedCards().all { it in Q11_HITS })
        return before
    }

    /** The unfiled list scrolled until its hero is off screen and card 105 is visible; Q10; Back. */
    private fun unfiledWithQ10AndBack(trial: String) {
        scrollTo(UNFILED_SCROLLED_INDEX)
        val title = scene.string(R.string.unfiled_documents)
        assertFalse("$trial: the hero is off screen", probe.heroVisible())
        assertTrue("$trial: the marker card $Q10_MARKER is visible before Search", probe.cardVisible(Q10_MARKER))
        probe.assertBarTitle("$trial before Search", title)
        val before = probe.anchor()
        openSearch()
        typeQuery(Q10)
        assertFalse("$trial: the marker card is gone under Q10", Q10_MARKER in probe.composedCards())
        assertTrue("$trial: only Q10's hits: ${probe.composedCards()}", probe.composedCards().all { it in 110L..119L })
        leaveByBack()
        assertAtRest(trial, before, title = title)
    }

    private fun topOfDom(): Anchor {
        openDom()
        val before = probe.anchor()
        assertTrue("the hero intersects the viewport at the top: $before", before.heroTop != null)
        assertTrue("the heading intersects the viewport at the top: $before", before.headingTop != null)
        probe.assertBarTitle("the top before Search", null)
        return before
    }

    private fun assertAtRest(trial: String, before: Anchor, title: String?) {
        assertEquals("$trial: the unfiltered result", "", scene.viewModel.searchQuery.value)
        probe.assertSameAnchor(trial, before, probe.anchor())
        if (before.heroTop == null) assertFalse("$trial: the hero is off screen", probe.heroVisible())
        probe.assertBarTitle(trial, title)
    }

    private fun start(documents: List<DocumentItem>, ids: List<Long>) {
        probe = FolderSearchPositionProbe(composeRule, ids)
        scene.start(folders = FOLDERS, documents = documents)
        composeRule.onNodeWithTag(DocumentListTestTags.SegmentFolders).performClick()
        scene.settle()
    }

    private fun openDom() {
        start(seedS1(), S1_IDS)
        composeRule.onNodeWithTag(FolderHubTestTags.tile(DOM)).performClick()
        scene.settle()
        assertEquals(FolderFilter.Folder(DOM, DOM_NAME), scene.viewModel.currentFilter.value)
    }

    private fun openSearch() {
        barButton(R.string.search_documents_pro).performClick()
        scene.settle()
        assertEquals("Search is open: no interior bar", 0, scene.count(hasTestTag(FolderInteriorTestTags.Bar)))
    }

    private fun typeQuery(query: String) {
        composeRule.onNode(hasSetTextAction()).performTextInput(query)
        scene.settle()
        assertEquals(query, scene.viewModel.searchQuery.value)
    }

    /** The existing Back sequence: the first Back may only release the field's focus. */
    private fun leaveByBack() {
        repeat(2) { if (scene.count(hasTestTag(FolderInteriorTestTags.Bar)) == 0) scene.back() }
        assertSearchLeft()
    }

    private fun assertSearchLeft() {
        assertEquals("Search is closed: the interior bar", 1, scene.count(hasTestTag(FolderInteriorTestTags.Bar)))
        assertEquals("query cleared", "", scene.viewModel.searchQuery.value)
    }

    /**
     * Taps `Pokaż` in the Move snackbar. The frame clock is held so the snackbar's own timeout
     * cannot pass while the test looks for it; the streams are stepped by hand.
     */
    private fun tapSnackbarShow() {
        val show = hasText(scene.string(R.string.action_show))
        composeRule.mainClock.autoAdvance = false
        try {
            var rounds = 0
            while (scene.count(show) == 0) {
                check(rounds++ < SNACKBAR_ROUNDS) { "the Move snackbar with its action did not show" }
                scene.scheduler.advanceTimeBy(FRAME_MILLIS)
                scene.scheduler.runCurrent()
                composeRule.mainClock.advanceTimeByFrame()
            }
            composeRule.onNode(show).performClick()
            repeat(SNACKBAR_ROUNDS) {
                scene.scheduler.advanceTimeBy(FRAME_MILLIS)
                scene.scheduler.runCurrent()
                composeRule.mainClock.advanceTimeByFrame()
            }
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
        scene.settle()
    }

    private fun barButton(label: Int): SemanticsNodeInteraction =
        composeRule.onNode(hasContentDescription(scene.string(label)) and inBar)

    private fun scrollTo(index: Int) {
        composeRule.onNodeWithTag(DocumentListTestTags.List).performScrollToIndex(index)
        scene.settle()
    }

    private companion object {
        const val SCROLLED_INDEX = 8
        const val UNFILED_SCROLLED_INDEX = 13
        const val MOVED = 2L
        const val SNACKBAR_ROUNDS = 60
        const val FRAME_MILLIS = 16L
    }
}
