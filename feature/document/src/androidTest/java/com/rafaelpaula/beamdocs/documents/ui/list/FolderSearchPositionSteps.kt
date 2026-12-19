package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Anchor
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.DOM
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.DOM_NAME
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.FOLDERS
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.Q11
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.Q11_HITS
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.Q11_MARKER
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.S1_IDS
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.seedS1
import com.rafaelpaula.beamdocs.documents.ui.list.components.FolderInteriorTestTags
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubTestTags
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

/**
 * The steps the C7 trials share (a folder's list keeps its position after inline Search), over the
 * hosted Dokumenty tab ([DocumentsHostedRouteScene]) and the C7 anchor ([FolderSearchPositionProbe]).
 * "Holding the stream" means the view model's scheduler is not advanced, so a changed query has not
 * passed the debounce; "holding the clock" means `mainClock.autoAdvance = false` and frames are
 * stepped by hand. Synthetic names only.
 */
internal class FolderSearchPositionSteps(private val composeRule: StartReturnRule) {
    val scene = DocumentsHostedRouteScene(composeRule)
    lateinit var probe: FolderSearchPositionProbe
        private set
    private val inBar = hasAnyAncestor(hasTestTag(FolderInteriorTestTags.Bar))

    fun tearDown() = scene.tearDown()

    fun start(
        documents: List<DocumentItem>,
        ids: List<Long>,
        prepare: (FolderLibraryFake) -> Unit = {},
        restoration: StateRestorationTester? = null
    ) {
        probe = FolderSearchPositionProbe(composeRule, ids)
        scene.start(folders = FOLDERS, documents = documents, prepare = prepare, restoration = restoration)
        composeRule.onNodeWithTag(DocumentListTestTags.SegmentFolders).performClick()
        scene.settle()
    }

    fun openDom(
        documents: List<DocumentItem> = seedS1(),
        prepare: (FolderLibraryFake) -> Unit = {},
        restoration: StateRestorationTester? = null
    ) {
        start(documents, S1_IDS, prepare, restoration)
        composeRule.onNodeWithTag(FolderHubTestTags.tile(DOM)).performClick()
        scene.settle()
        assertEquals(FolderFilter.Folder(DOM, DOM_NAME), scene.viewModel.currentFilter.value)
    }

    /** `Dom` scrolled until the hero is off screen and the marker card is visible: the anchor. */
    fun scrolledDom(
        prepare: (FolderLibraryFake) -> Unit = {},
        restoration: StateRestorationTester? = null
    ): Anchor {
        openDom(prepare = prepare, restoration = restoration)
        scrollTo(SCROLLED_INDEX)
        assertFalse("the hero is off screen", probe.heroVisible())
        assertTrue("the marker card $Q11_MARKER is visible before Search", probe.cardVisible(Q11_MARKER))
        probe.assertBarTitle("before Search", DOM_NAME)
        return probe.anchor()
    }

    /** [scrolledDom], then Search with Q11 presented. */
    fun scrolledDomWithQ11(
        prepare: (FolderLibraryFake) -> Unit = {},
        restoration: StateRestorationTester? = null
    ): Anchor {
        val before = scrolledDom(prepare, restoration)
        openSearch()
        typeQuery(Q11)
        assertQ11Presented()
        return before
    }

    fun assertQ11Presented() {
        assertFalse("the marker card is gone under Q11", Q11_MARKER in probe.composedCards())
        assertTrue("only Q11's hits: ${probe.composedCards()}", probe.composedCards().all { it in Q11_HITS })
    }

    /**
     * Scrolls Q11's hits to a card and offset that are neither the start nor the end of the list (at
     * the end, a taller viewport after Search closes could not keep the offset): their anchor.
     */
    fun scrollHits(): Anchor {
        probe.scrollBy(HITS_SCROLL_PX)
        scene.settle()
        assertTrue("the hits are away from the start", listScrollPosition() > 0f)
        assertFalse("the hits are away from the end: ${probe.cardsFromTop()}", probe.cardVisible(Q11_HITS.min()))
        return probe.anchor()
    }

    fun topOfDom(): Anchor {
        openDom()
        val before = probe.anchor()
        assertTrue("the hero intersects the viewport at the top: $before", before.heroTop != null)
        assertTrue("the heading intersects the viewport at the top: $before", before.headingTop != null)
        probe.assertBarTitle("the top before Search", null)
        return before
    }

    fun openSearch() {
        barButton(R.string.search_documents_pro).performClick()
        scene.settle()
        assertSearchOpen()
    }

    fun assertSearchOpen() {
        assertEquals("Search is open: no interior bar", 0, scene.count(hasTestTag(FolderInteriorTestTags.Bar)))
    }

    fun typeQuery(query: String) {
        typeQueryHoldingStream(query)
        scene.settle()
    }

    /** Types into the field; the query reaches the view model, its result has not passed the debounce. */
    fun typeQueryHoldingStream(query: String) {
        composeRule.onNode(hasSetTextAction()).performTextInput(query)
        composeRule.waitForIdle()
        assertTrue("the view model has the typed query", scene.viewModel.searchQuery.value.endsWith(query))
    }

    /** Back until Search is closed: with the keyboard up the first Back hides it (szukaj-b P4), then one Back closes. */
    fun leaveByBack() {
        repeat(2) { if (searchOpen()) scene.back() }
        assertSearchLeft()
    }

    /** The Back sequence through the activity's dispatcher, the stream held ([DocumentsHostedRouteScene.backHoldingStream]). */
    fun leaveByBackHoldingStream() {
        repeat(2) { if (searchOpen()) scene.backHoldingStream() }
        assertSearchLeft()
    }

    fun searchOpen(): Boolean = scene.count(hasTestTag(FolderInteriorTestTags.Bar)) == 0

    fun assertSearchLeft() {
        assertEquals("Search is closed: the interior bar", 1, scene.count(hasTestTag(FolderInteriorTestTags.Bar)))
        assertEquals("query cleared", "", scene.viewModel.searchQuery.value)
    }

    /** Once the unfiltered result is presented and the screen is at rest: [before], hero and title. */
    fun assertAtRest(trial: String, before: Anchor, title: String?) {
        assertEquals("$trial: the unfiltered result", "", scene.viewModel.searchQuery.value)
        probe.assertSameAnchor(trial, before, probe.anchor())
        if (before.heroTop == null) assertFalse("$trial: the hero is off screen", probe.heroVisible())
        probe.assertBarTitle(trial, title)
    }

    /** Taps `Pokaż` in the Move snackbar, the frame clock held so its timeout cannot pass. */
    fun tapSnackbarShow() {
        val show = hasText(scene.string(R.string.action_show))
        withHeldClock {
            var rounds = 0
            while (scene.count(show) == 0) {
                check(rounds++ < SNACKBAR_ROUNDS) { "the Move snackbar with its action did not show" }
                stepFrame(stream = true)
            }
            composeRule.onNode(show).performClick()
            repeat(SNACKBAR_ROUNDS) { stepFrame(stream = true) }
        }
        scene.settle()
    }

    /** Runs [block] with `mainClock.autoAdvance = false`, restoring it afterwards. */
    fun <T> withHeldClock(block: () -> T): T {
        composeRule.mainClock.autoAdvance = false
        try {
            return block()
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
    }

    /** One frame of the held clock; with [stream] the view model's scheduler moves by a frame first. */
    fun stepFrame(stream: Boolean) {
        if (stream) {
            scene.scheduler.advanceTimeBy(FRAME_MILLIS)
            scene.scheduler.runCurrent()
        }
        composeRule.mainClock.advanceTimeByFrame()
    }

    /** The list's scroll position as its semantics report it: 0 at the start of the list. */
    fun listScrollPosition(): Float = composeRule.onNodeWithTag(DocumentListTestTags.List).fetchSemanticsNode()
        .config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)
        .let { requireNotNull(it) { "the list reports no scroll range" }.value() }

    fun barButton(label: Int): SemanticsNodeInteraction =
        composeRule.onNode(hasContentDescription(scene.string(label)) and inBar)

    fun scrollTo(index: Int) {
        composeRule.onNodeWithTag(DocumentListTestTags.List).performScrollToIndex(index)
        scene.settle()
    }

    companion object {
        const val SCROLLED_INDEX = 8
        const val SNACKBAR_ROUNDS = 60
        const val FRAME_MILLIS = 16L

        /** Scrolls Q11's hits away from their start, short of their end, by this many pixels. */
        const val HITS_SCROLL_PX = 200f
    }
}
