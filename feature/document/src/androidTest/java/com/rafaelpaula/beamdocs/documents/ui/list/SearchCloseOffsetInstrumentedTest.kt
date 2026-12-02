package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.ui.list.SearchCloseScene.Companion.LateFrames
import com.rafaelpaula.beamdocs.documents.ui.list.SearchCloseScene.Companion.MatchingFavorite
import com.rafaelpaula.beamdocs.documents.ui.list.SearchCloseScene.Companion.Query
import com.rafaelpaula.beamdocs.documents.ui.list.SearchCloseScene.Companion.StartHits
import com.rafaelpaula.beamdocs.documents.ui.list.SearchCloseScene.Surface
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Closing the search overlay returns Start and Favorites to the same document at the same offset,
 * in the list and on the screen, also after a query whose result could not hold that position and
 * with the position near the list end (App Flow, Start / Home Route, search overlay, invariants
 * (i) and (ii)). The page goes through the route's hold and the results are emitted by the test
 * in the view model's order; Start's reload is held past the skeleton delay, so its loading header
 * is the one the returning list is measured under.
 *
 * Mutations: without the throwaway scroll state the middle trials fail; without the loading
 * Start's search field the trials near the end fail.
 */
@RunWith(AndroidJUnit4::class)
class SearchCloseOffsetInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun startArrowCloseInTheMiddleReturnsToTheSameDocument() =
        startTrial(nearEnd = false) { it.closeWithArrow() }

    @Test
    fun startDoubleBackCloseInTheMiddleReturnsToTheSameDocument() =
        startTrial(nearEnd = false) { it.closeWithTwoBacks() }

    @Test
    fun startArrowCloseNearTheEndReturnsToTheSameDocument() =
        startTrial(nearEnd = true) { it.closeWithArrow() }

    @Test
    fun startDoubleBackCloseNearTheEndReturnsToTheSameDocument() =
        startTrial(nearEnd = true) { it.closeWithTwoBacks() }

    /** Zero hits: the stream still answers with the library's count, not with the empty result. */
    @Test
    fun startCloseAfterAQueryWithoutHitsReturnsToTheSameDocument() =
        startTrial(nearEnd = false, hits = emptyList()) { it.closeWithArrow() }

    /** The anchor near the list end, closed while the query's result is still fading in. */
    @Test
    fun startCloseDuringTheResultCrossfadeKeepsAnAnchorNearTheEnd() {
        val scene = SearchCloseScene(composeRule, Surface.Start)
        scene.show()
        scene.scrollToEnd()
        val reference = scene.reference()

        scene.openSearch()
        scene.queryField().performTextInput(Query)
        composeRule.mainClock.autoAdvance = false
        composeRule.runOnIdle { scene.results.result = DocumentsUiState.Loading }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.runOnIdle { scene.results.result = Surface.Start.result(StartHits, Query) }
        repeat(3) { composeRule.mainClock.advanceTimeByFrame() }

        composeRule.onNodeWithContentDescription(scene.string(R.string.cd_search_close)).performClick()
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.runOnIdle { assertEquals("", scene.results.query) }
        var loading: LoadingHeader? = null
        scene.holdStartLoading { loading = LoadingHeader(scene.header(), scene.addFileCount()) }
        scene.returnAndAssertAnchor(reference)
        assertLoadingHeaderKeptTheField(scene, reference, loading!!)
    }

    @Test
    fun favoritesArrowCloseAfterAQueryReturnsToTheSameDocument() = favoritesTrial { it.closeWithArrow() }

    @Test
    fun favoritesDoubleBackCloseAfterAQueryReturnsToTheSameDocument() = favoritesTrial { it.closeWithTwoBacks() }

    /** Start asks for the library while a query is typed, then loads its preview again after close. */
    private fun startTrial(
        nearEnd: Boolean,
        hits: List<DocumentUiModel> = StartHits,
        close: (SearchCloseScene) -> Unit
    ) {
        val scene = SearchCloseScene(composeRule, Surface.Start)
        scene.show()
        if (nearEnd) scene.scrollToEnd() else scene.scrollToMiddle()
        val reference = scene.reference()

        scene.search(hits)
        close(scene)
        var loading: LoadingHeader? = null
        scene.holdStartLoading { loading = LoadingHeader(scene.header(), scene.addFileCount()) }
        scene.returnAndAssertAnchor(reference)
        assertLoadingHeaderKeptTheField(scene, reference, loading!!)
    }

    /** Favorites keeps receiving the query's result for a few frames after close, then its own. */
    private fun favoritesTrial(close: (SearchCloseScene) -> Unit) {
        val scene = SearchCloseScene(composeRule, Surface.Favorites)
        scene.show()
        scene.scrollToMiddle()
        val reference = scene.reference()

        scene.search(listOf(MatchingFavorite))
        close(scene)
        repeat(LateFrames) { scene.emit(Surface.Favorites.result(listOf(MatchingFavorite), Query)) }
        scene.returnAndAssertAnchor(reference)
    }

    /**
     * UI System, Start loading: after a result with documents the loading header kept its field,
     * without `Dodaj plik`. Checked after the anchor, so a missing field fails on the anchor first.
     */
    private fun assertLoadingHeaderKeptTheField(
        scene: SearchCloseScene,
        reference: SearchCloseScene.Reference,
        loading: LoadingHeader
    ) {
        scene.assertSameBounds("loading header", reference.header.bar, loading.header.bar)
        scene.assertSameBounds("loading title", reference.header.title, loading.header.title)
        scene.assertSameBounds("loading search field", reference.header.field, loading.header.field)
        assertEquals("`Dodaj plik` in the loading header", 0, loading.addFileCount)
    }

    private data class LoadingHeader(val header: SearchCloseScene.Header, val addFileCount: Int)
}
