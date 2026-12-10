package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Anchor
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.DOM
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.DOM_NAME
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.OTHER
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.Q11
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.Q11_HITS
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.Q11_MARKER
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.S1_IDS
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionProbe.Companion.seedS1
import com.rafaelpaula.beamdocs.documents.ui.list.FolderSearchPositionSteps.Companion.SCROLLED_INDEX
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
 * C7: the frames around a folder's inline Search (scope AC3 (d), AC4, AC5, AC7 (d), AC8 (c) in
 * `tmp/c7-folder-search-position/scope.md`). Where a criterion names a frame, the frame clock is
 * held and the view model's stream scheduler is driven apart from it ([FolderSearchPositionSteps]).
 * Hosted Dokumenty tab, synthetic names only.
 */
@RunWith(AndroidJUnit4::class)
class FolderSearchPositionFrameInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val steps = FolderSearchPositionSteps(composeRule)
    private val scene get() = steps.scene
    private val probe get() = steps.probe

    @After
    fun tearDown() = steps.tearDown()

    /**
     * AC3 (d): Search tapped while `Dom`'s content still fades in from the hub, the fade let end,
     * Search left without a query: hero, heading and first card as `Dom` shows them when opened.
     */
    @Test
    fun ac3dSearchTappedDuringTheFadeInKeepsHeroHeadingAndFirstCard() {
        val opened = steps.topOfDom()
        scene.back()
        assertEquals("back on the hub", 1, scene.count(hasTestTag(FolderHubTestTags.tile(DOM))))
        steps.withHeldClock {
            composeRule.onNodeWithTag(FolderHubTestTags.tile(DOM)).performClick()
            var frames = 0
            while (!probe.heroVisible()) {
                check(frames++ < MAX_FRAMES) { "Dom's content never came in" }
                steps.stepFrame(stream = true)
            }
            assertEquals("the hub still fades out", 1, scene.count(hasTestTag(FolderHubTestTags.tile(DOM))))
            steps.barButton(R.string.search_documents_pro).performClick()
            repeat(2) { steps.stepFrame(stream = true) }
        }
        scene.settle()
        steps.assertSearchOpen()
        assertEquals("the fade has ended", 0, scene.count(hasTestTag(FolderHubTestTags.tile(DOM))))
        steps.leaveByBack()
        steps.assertAtRest("AC3 (d)", opened, title = null)
    }

    /**
     * AC4 (a): Search opened in a scrolled `Dom` shows no hero, no heading and the reference (the list
     * as Search shows it from the unscrolled folder) in the first frame after the tap and at rest;
     * Q11 then shows its first hit at the start of the list.
     */
    @Test
    fun ac4aSearchFromAScrolledFolderStartsAtTheStartOfTheRows() {
        val reference = searchReference()
        scrollToMarker()
        steps.withHeldClock {
            steps.barButton(R.string.search_documents_pro).performClick()
            var frames = 0
            while (!steps.searchOpen()) {
                check(frames++ < MAX_FRAMES) { "Search never opened" }
                steps.stepFrame(stream = false)
            }
            assertNoHeroNoHeading("AC4 (a) first frame")
            probe.assertSameAnchor("AC4 (a) first frame", reference, probe.anchor())
        }
        scene.settle()
        assertNoHeroNoHeading("AC4 (a) at rest")
        probe.assertSameAnchor("AC4 (a) at rest", reference, probe.anchor())
        steps.typeQuery(Q11)
        val first = probe.anchor()
        assertEquals("AC4 (a): Q11's first hit", Q11_HITS.max(), first.card)
        assertEquals("AC4 (a): at the start of the list", 0f, steps.listScrollPosition())
        assertEquals("AC4 (a): where the reference's first card is", reference.cardTop, first.cardTop, FolderSearchPositionProbe.TOLERANCE_PX)
    }

    /**
     * AC4 (b): Search reopened before the debounce of the Back continues the hits where they were;
     * the folder's own view then returns to its anchor, and a later Search starts at the reference.
     */
    @Test
    fun ac4bSearchReopenedBeforeTheDebounceContinuesTheHits() {
        val reference = searchReference()
        val before = scrollToMarker()
        steps.openSearch()
        steps.typeQuery(Q11)
        steps.assertQ11Presented()
        val hits = steps.scrollHits()

        steps.leaveByBackHoldingStream()
        steps.barButton(R.string.search_documents_pro).performClick()
        composeRule.waitForIdle()
        steps.assertSearchOpen()
        probe.assertSameAnchor("AC4 (b) reopened", hits, probe.anchor())

        scene.settle()
        steps.assertSearchOpen()
        val rows = probe.composedCards()
        assertTrue("Search shows the folder's rows: $rows", rows.any { it !in Q11_HITS })
        steps.leaveByBack()
        steps.assertAtRest("AC4 (b)", before, title = DOM_NAME)
        steps.openSearch()
        probe.assertSameAnchor("AC4 (b) a new Search", reference, probe.anchor())
    }

    /**
     * AC5: after Q11, the Back sequence with the stream held keeps the marker card absent; then, frame
     * by frame, the first frame that composes the marker card already has the anchor before Search.
     */
    @Test
    fun ac5TheReturnFrameAlreadyHasTheAnchor() {
        val before = steps.scrolledDomWithQ11()
        steps.leaveByBackHoldingStream()
        assertFalse("the marker card is still absent after the closing Back", Q11_MARKER in probe.composedCards())
        steps.withHeldClock {
            scene.scheduler.advanceTimeBy(PAST_DEBOUNCE_MILLIS)
            scene.scheduler.runCurrent()
            var frames = 0
            while (Q11_MARKER !in probe.composedCards()) {
                check(frames++ < MAX_FRAMES) { "the unfiltered result never came in" }
                steps.stepFrame(stream = true)
            }
            probe.assertSameAnchor("AC5 the first frame with the marker card", before, probe.anchor())
        }
        scene.settle()
        steps.assertAtRest("AC5", before, title = DOM_NAME)
    }

    /**
     * AC7 (d): Q11's result first presented after the closing Back: no frame shows the marker card
     * while Q11's rows are drawn; the blank result then returns to the anchor before Search.
     */
    @Test
    fun ac7dAResultPresentedAfterTheCloseNeverMovesTheFolder() {
        val before = steps.scrolledDom()
        steps.openSearch()
        steps.typeQueryHoldingStream(Q11)
        steps.withHeldClock {
            var rounds = 0
            while (!viewModelHoldsQ11()) {
                check(rounds++ < MAX_FRAMES) {
                    val held = scene.viewModel.uiState.value.resultIdentity
                    "the view model never held Q11's result: ${held?.javaClass?.simpleName} " +
                        "${(held as? DocumentsResultIdentity.Library)?.searchQuery}"
                }
                scene.scheduler.advanceTimeBy(FolderSearchPositionSteps.FRAME_MILLIS)
                scene.scheduler.runCurrent()
                composeRule.waitForIdle()
            }
            assertTrue("Q11's result is not presented yet: ${probe.composedCards()}", probe.composedCards().any { it in NON_HITS })
            var q11Frames = 0
            repeat(2) {
                if (steps.searchOpen()) {
                    composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
                    q11Frames += stepAndCheckMarker()
                }
            }
            steps.assertSearchLeft()
            repeat(HELD_FRAMES) { q11Frames += stepAndCheckMarker() }
            assertTrue("a frame after the close drew Q11's rows", q11Frames > 0)
        }
        scene.settle()
        steps.assertAtRest("AC7 (d)", before, title = DOM_NAME)
    }

    /**
     * AC8 (c): a hit moved to `Synthetic Other` during Search and `Pokaż` tapped: the new page's list
     * starts at its start, not at the offset of `Dom`'s hits; Back shows its hero and rows from the start.
     */
    @Test
    fun ac8cAChangeOfPageDuringSearchStartsTheNewPageAtItsStart() {
        steps.openDom()
        steps.openSearch()
        steps.typeQuery(Q11)
        steps.scrollHits()
        val moved = probe.cardsFromTop()[1]
        composeRule.onNodeWithTag(DocumentListTestTags.card(moved)).performTouchInput { longClick() }
        scene.settle()
        val chrome = requireNotNull(scene.selectionChrome) { "the shell's selection bar" }
        composeRule.runOnUiThread { chrome.onMove() }
        scene.settle()
        composeRule.onNode(hasText(OTHER_NAME)).performClick()
        steps.tapSnackbarShow()
        assertEquals("the page of Synthetic Other", FolderFilter.Folder(OTHER, OTHER_NAME), scene.viewModel.currentFilter.value)
        steps.assertSearchOpen()
        assertTrue("the moved hit is listed: ${probe.composedCards()}", moved in probe.composedCards())
        assertEquals("AC8 (c): the new page's list at its start", 0f, steps.listScrollPosition())
        steps.leaveByBack()
        assertEquals("AC8 (c): rows from the start", 0f, steps.listScrollPosition())
        val after = probe.anchor()
        assertTrue("AC8 (c): the hero and the heading are shown: $after", after.heroTop != null && after.headingTop != null)
    }

    /** `Dom` at its top, Search opened without a query: the reference; Search left again. */
    private fun searchReference(): Anchor {
        steps.topOfDom()
        steps.openSearch()
        assertNoHeroNoHeading("the reference")
        val reference = probe.anchor()
        steps.leaveByBack()
        return reference
    }

    private fun scrollToMarker(): Anchor {
        steps.scrollTo(SCROLLED_INDEX)
        assertFalse("the hero is off screen", probe.heroVisible())
        assertTrue("the marker card is visible before Search", probe.cardVisible(Q11_MARKER))
        return probe.anchor()
    }

    private fun assertNoHeroNoHeading(phase: String) {
        assertEquals("$phase: no hero", 0, scene.count(hasTestTag(FolderInteriorTestTags.Hero)))
        assertEquals("$phase: no heading", 0, scene.count(hasTestTag(FolderInteriorTestTags.Heading)))
    }

    private fun viewModelHoldsQ11(): Boolean =
        (scene.viewModel.uiState.value.resultIdentity as? DocumentsResultIdentity.Library)?.searchQuery == Q11

    /** One held frame without the stream; the marker card is absent whenever Q11's rows are drawn. 1 if they were. */
    private fun stepAndCheckMarker(): Int {
        steps.stepFrame(stream = false)
        val cards = probe.composedCards()
        val q11Rows = cards.isNotEmpty() && cards.any { it in Q11_HITS } && cards.none { it in NON_HITS }
        if (q11Rows) assertFalse("the marker card while Q11's rows are drawn: $cards", Q11_MARKER in cards)
        return if (q11Rows) 1 else 0
    }

    private companion object {
        const val OTHER_NAME = "Synthetic Other"
        const val MAX_FRAMES = 120
        const val HELD_FRAMES = 30
        const val PAST_DEBOUNCE_MILLIS = 400L

        /** Dom's rows that Q11 drops, apart from the marker card. */
        val NON_HITS = S1_IDS.filter { it <= 20L && it !in Q11_HITS && it != Q11_MARKER }
    }
}
