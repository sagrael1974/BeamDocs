package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.ui.list.SearchCloseScene.Companion.StartHits
import com.rafaelpaula.beamdocs.documents.ui.list.SearchCloseScene.Surface
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The loading Start keeps its search field only after a result with documents (UI System, Start
 * loading; App Flow, Start / Home Route, search overlay, invariants (ii) and (iii)). An empty
 * library, a library emptied while searching and the screen-wide error clear what the screen
 * knows, so the next loading Start shows the title alone, as on a cold start.
 */
@RunWith(AndroidJUnit4::class)
class StartLoadingHeaderInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    /** The library emptied while searching: the query's result is empty, the loading Start shows the title alone. */
    @Test
    fun anEmptyResultClearsTheField() = clearedTrial { Surface.Start.emptyResult(SearchCloseScene.Query) }

    /** A query's success over an empty library carries a zero count: the loading Start shows the title alone. */
    @Test
    fun aResultOfAnEmptyLibraryClearsTheField() =
        clearedTrial { Surface.Start.result(emptyList(), SearchCloseScene.Query, allInLibrary = 0) }

    /** An error after a result with documents, then Retry: the loading Start shows the title alone. */
    @Test
    fun anErrorClearsTheFieldForTheRetry() {
        val scene = startedScene()
        scene.emit(DocumentsUiState.Error(R.string.retry))
        scene.retry()
        composeRule.runOnIdle { assertEquals(1, scene.results.retries) }
        scene.holdStartLoading { assertTitleOnly(scene) }
    }

    /** The search reopened from the loading Start meets the error: no cards, then the error and Retry. */
    @Test
    fun anErrorUnderTheReopenedSearchLeavesTheErrorAndATitleOnlyRetry() {
        val scene = startedScene()
        scene.scrollToEnd()
        scene.search(StartHits)
        scene.closeWithArrow()
        scene.holdStartLoading()
        composeRule.mainClock.autoAdvance = true
        scene.openSearch()
        scene.emit(DocumentsUiState.Error(R.string.retry))
        scene.assertOverlayShowsExactly(emptyList())

        scene.closeWithArrow()
        scene.retry()
        composeRule.runOnIdle { assertEquals(1, scene.results.retries) }
        scene.holdStartLoading { assertTitleOnly(scene) }
    }

    /** The field of the loading Start opens the same overlay, empty; closing it changes nothing. */
    @Test
    fun theLoadingFieldOpensAnEmptySearchAndClosingItKeepsTheAnchor() {
        val scene = startedScene()
        scene.scrollToEnd()
        val reference = scene.reference()
        scene.search(StartHits)
        scene.closeWithArrow()
        scene.holdStartLoading()
        composeRule.mainClock.autoAdvance = true

        scene.openSearch()
        scene.queryField().assert(hasText(""))
        scene.assertOverlayShowsExactly(emptyList())
        scene.closeWithArrow()
        scene.holdStartLoading()
        scene.returnAndAssertAnchor(reference)
    }

    /** Recreated with the search open on a query's result: the field comes back from that result. */
    @Test
    fun recreationWithTheSearchOpenKeepsTheAnchorNearTheEnd() {
        val scene = SearchCloseScene(composeRule, Surface.Start)
        val restoration = StateRestorationTester(composeRule)
        scene.show(restoration)
        scene.scrollToEnd()
        val reference = scene.reference()
        scene.search(StartHits)

        restoration.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()
        scene.assertOverlayShowsExactly(StartHits)
        scene.closeWithArrow()
        scene.holdStartLoading {
            scene.assertSameBounds("loading search field", reference.header.field, scene.header().field)
        }
        scene.returnAndAssertAnchor(reference)
    }

    /**
     * A hit selected in the search, then closed: while the preview loads in selection, Start's
     * header stays (count, Clear, the field disabled) in the reference bounds, so the returning
     * list keeps the anchor in every frame and after it settles.
     */
    @Test
    fun aSelectionMadeInTheSearchKeepsTheAnchorNearTheEnd() {
        val scene = startedScene()
        scene.scrollToEnd()
        val reference = scene.reference()
        scene.search(StartHits)
        scene.longPressCard(StartHits.single())
        composeRule.runOnIdle { assertEquals(setOf(StartHits.single().id), scene.results.selectedIds) }

        scene.closeWithArrow()
        composeRule.mainClock.autoAdvance = false
        composeRule.runOnIdle { scene.results.result = DocumentsUiState.Loading }
        composeRule.mainClock.advanceTimeBy(SearchCloseScene.LoadingHoldMs)
        composeRule.onNode(
            hasText(composeRule.activity.getString(R.string.selection_count, 1), substring = true) and
                hasAnyAncestor(hasTestTag(DocumentListTestTags.TopBar)),
            useUnmergedTree = true
        ).assertExists()
        composeRule.onNodeWithContentDescription(scene.string(R.string.cd_clear_selection)).assertExists()
        composeRule.onNodeWithTag(DocumentListTestTags.HomeSearchField).assertIsNotEnabled()
        val loading = scene.header()
        scene.assertSameBounds("loading header in selection", reference.header.bar, loading.bar)
        scene.assertSameBounds("loading search field in selection", reference.header.field, loading.field)
        assertEquals("`Dodaj plik` in the loading header", 0, scene.addFileCount())

        scene.returnAndAssertAnchor(reference)
        composeRule.onNodeWithTag(DocumentListTestTags.HomeSearchField).assertIsNotEnabled()
        composeRule.runOnIdle { assertEquals(setOf(StartHits.single().id), scene.results.selectedIds) }
    }

    private fun startedScene(): SearchCloseScene =
        SearchCloseScene(composeRule, Surface.Start).also { it.show() }

    /** From a result with documents to [cleared] under the search, then the loading Start after close. */
    private fun clearedTrial(cleared: () -> DocumentsUiState) {
        val scene = startedScene()
        scene.search(StartHits)
        scene.emit(cleared())
        scene.closeWithArrow()
        scene.holdStartLoading { assertTitleOnly(scene) }
    }

    private fun assertTitleOnly(scene: SearchCloseScene) {
        assertEquals("Start field in the loading header", 0, scene.startFieldCount())
        assertEquals("`Dodaj plik` in the loading header", 0, scene.addFileCount())
    }
}
