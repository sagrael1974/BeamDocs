package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchUiState
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Closing the search overlay returns Start and Favorites to the same document at the same offset,
 * also after a query whose result could not hold that position (App Flow, Start / Home Route,
 * search overlay). The page goes through the route's hold and the results are emitted by the test
 * in the view model's order, so the covered tab sees the query's result exactly as on the device.
 */
@RunWith(AndroidJUnit4::class)
class SearchCloseOffsetInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val onePixel: Float
        get() = 1f / composeRule.activity.resources.displayMetrics.density

    @Test
    fun startArrowCloseAfterAQueryReturnsToTheSameDocument() = startTrial(close = ::closeWithArrow)

    @Test
    fun startDoubleBackCloseAfterAQueryReturnsToTheSameDocument() = startTrial(close = ::closeWithTwoBacks)

    @Test
    fun startCloseAfterAQueryWithoutHitsReturnsToTheSameDocument() =
        startTrial(close = ::closeWithArrow, hits = emptyList())

    /** The anchor near the list end, closed while the query's result is still fading in. */
    @Test
    fun startCloseDuringTheResultCrossfadeKeepsAnAnchorNearTheEnd() {
        val surface = Surface.Start
        val results = DocumentsRouteTestResults(surface.result(StartDocuments, query = ""))
        show(surface, results)
        scrollList(times = 8)
        val anchor = firstFullyVisible(surface, StartDocuments)

        openSearch(surface)
        queryField().performTextInput(Query)
        composeRule.mainClock.autoAdvance = false
        composeRule.runOnIdle { results.result = DocumentsUiState.Loading }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.runOnIdle { results.result = surface.result(StartHits, Query) }
        repeat(3) { composeRule.mainClock.advanceTimeByFrame() }

        composeRule.onNodeWithContentDescription(string(R.string.cd_search_close)).performClick()
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.runOnIdle { assertEquals("", results.query) }
        composeRule.runOnIdle { results.result = DocumentsUiState.Loading }
        repeat(2) { composeRule.mainClock.advanceTimeByFrame() }
        composeRule.runOnIdle { results.result = surface.result(StartDocuments, query = "") }
        repeat(CrossfadeFrames) { frame ->
            composeRule.mainClock.advanceTimeByFrame()
            offsetInList(surface, anchor.name)?.let { offset ->
                assertEquals("anchor offset in crossfade frame $frame", anchor.offset, offset, onePixel)
            }
        }
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()

        assertAnchorReturned(surface, anchor)
    }

    @Test
    fun favoritesArrowCloseAfterAQueryReturnsToTheSameDocument() = favoritesTrial(close = ::closeWithArrow)

    @Test
    fun favoritesDoubleBackCloseAfterAQueryReturnsToTheSameDocument() = favoritesTrial(close = ::closeWithTwoBacks)

    /** Start asks for the library while a query is typed, then loads its preview again after close. */
    private fun startTrial(close: () -> Unit, hits: List<DocumentUiModel> = StartHits) {
        val surface = Surface.Start
        val results = DocumentsRouteTestResults(surface.result(StartDocuments, query = ""))
        show(surface, results)
        scrollList(times = 1)
        val anchor = firstFullyVisible(surface, StartDocuments)

        search(surface, results, hits)
        close()
        assertSearchClosed(results)
        composeRule.runOnIdle { results.result = DocumentsUiState.Loading }
        composeRule.waitForIdle()
        composeRule.runOnIdle { results.result = surface.result(StartDocuments, query = "") }
        composeRule.waitForIdle()

        assertAnchorReturned(surface, anchor)
    }

    /** Favorites keeps receiving the query's result for a few frames after close, then its own. */
    private fun favoritesTrial(close: () -> Unit) {
        val surface = Surface.Favorites
        val results = DocumentsRouteTestResults(surface.result(FavoriteDocuments, query = ""))
        show(surface, results)
        scrollList(times = 1)
        val anchor = firstFullyVisible(surface, FavoriteDocuments)

        search(surface, results, listOf(MatchingFavorite))
        close()
        assertSearchClosed(results)
        repeat(LateFrames) {
            composeRule.runOnIdle { results.result = surface.result(listOf(MatchingFavorite), Query) }
            composeRule.waitForIdle()
        }
        composeRule.runOnIdle { results.result = surface.result(FavoriteDocuments, query = "") }
        composeRule.waitForIdle()

        assertAnchorReturned(surface, anchor)
    }

    /** Types [Query], emits the query's result as the view model does, and checks the overlay shows [hits] only. */
    private fun search(surface: Surface, results: DocumentsRouteTestResults, hits: List<DocumentUiModel>) {
        openSearch(surface)
        queryField().performTextInput(Query)
        composeRule.runOnIdle { assertEquals(Query, results.query) }
        if (surface == Surface.Start) {
            composeRule.runOnIdle { results.result = DocumentsUiState.Loading }
            composeRule.waitForIdle()
        }
        composeRule.runOnIdle { results.result = surface.result(hits, Query) }
        composeRule.waitForIdle()

        val all = if (surface == Surface.Start) StartDocuments else FavoriteDocuments + MatchingOutsideFavorites
        all.forEach { document ->
            val node = composeRule.onNodeWithTag(DocumentListTestTags.card(document.id))
            if (document in hits) node.assertExists() else node.assertDoesNotExist()
        }
    }

    private fun openSearch(surface: Surface) {
        when (surface) {
            Surface.Start -> composeRule.onNodeWithTag(DocumentListTestTags.HomeSearchField).performClick()
            Surface.Favorites -> composeRule.onNodeWithContentDescription(string(R.string.search_documents_pro)).performClick()
        }
        composeRule.onNodeWithTag(DocumentListTestTags.SearchOverlay).assertExists()
    }

    /** The overlay's text field; its row carries the field tag and merges it. */
    private fun queryField() = composeRule.onNode(
        hasSetTextAction() and hasAnyAncestor(hasTestTag(DocumentListTestTags.SearchField)),
        useUnmergedTree = true
    )

    private fun closeWithArrow() {
        composeRule.onNodeWithContentDescription(string(R.string.cd_search_close)).performClick()
        composeRule.waitForIdle()
    }

    /** The first Back only releases the field's focus: the overlay and the query stay. */
    private fun closeWithTwoBacks() {
        pressBack()
        composeRule.onNodeWithTag(DocumentListTestTags.SearchOverlay).assertExists()
        queryField().assert(hasText(Query))
        pressBack()
    }

    private fun pressBack() {
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
    }

    private fun assertSearchClosed(results: DocumentsRouteTestResults) {
        composeRule.onNodeWithTag(DocumentListTestTags.SearchOverlay).assertDoesNotExist()
        composeRule.runOnIdle { assertEquals("", results.query) }
    }

    private fun assertAnchorReturned(surface: Surface, anchor: Anchor) {
        val returned = offsetInList(surface, anchor.name)
        assertNotNull("anchor ${anchor.name} is not visible after closing search", returned)
        assertEquals("anchor offset after closing search", anchor.offset, returned!!, onePixel)
    }

    private fun show(surface: Surface, results: DocumentsRouteTestResults) {
        composeRule.setContent {
            ScannerAppTheme {
                Box(modifier = Modifier.size(width = 360.dp, height = 420.dp)) {
                    DocumentsRouteTestHost(
                        entry = surface.entry,
                        binding = binding(surface, results),
                        results = results
                    )
                }
            }
        }
    }

    private fun scrollList(times: Int) {
        repeat(times) {
            composeRule.onNodeWithTag(DocumentListTestTags.List).performTouchInput { swipeUp() }
            composeRule.waitForIdle()
        }
    }

    private fun card(surface: Surface, name: String): SemanticsMatcher {
        val tag = when (surface) {
            Surface.Start -> hasTestTag(DocumentListTestTags.HomeRecentCard)
            Surface.Favorites -> SemanticsMatcher("a document list card") { node ->
                node.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(ListCardTagPrefix) == true
            }
        }
        return tag and hasAnyDescendant(hasText(name))
    }

    /** The unclipped top of [name]'s card relative to the list, or null unless exactly one is composed. */
    private fun offsetInList(surface: Surface, name: String): Float? {
        val matcher = card(surface, name)
        if (composeRule.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes().size != 1) return null
        val listTop = composeRule.onNodeWithTag(DocumentListTestTags.List).getUnclippedBoundsInRoot().top.value
        return composeRule.onNode(matcher, useUnmergedTree = true).getUnclippedBoundsInRoot().top.value - listTop
    }

    private fun firstFullyVisible(surface: Surface, documents: List<DocumentUiModel>): Anchor {
        val anchor = documents.firstNotNullOfOrNull { document ->
            offsetInList(surface, document.displayName)
                ?.takeIf { it >= -onePixel }
                ?.let { Anchor(document.displayName, it) }
        }
        assertNotNull("no fully visible document to anchor on", anchor)
        assertTrue("the list was not scrolled", anchor!!.name != documents.first().displayName)
        return anchor
    }

    private fun string(id: Int): String = composeRule.activity.getString(id)

    private fun binding(surface: Surface, results: DocumentsRouteTestResults) = DocumentsScreenBinding(
        topLevelMode = surface.entry.topLevelMode,
        forceDocumentList = false,
        sortOrder = SortOrder.DATE_DESC,
        folders = emptyList(),
        filters = filters(query = ""),
        importAction = DocumentsImportAction(enabled = true, onClick = {}),
        folderSearch = FolderHubSearchBinding(
            query = "",
            uiState = FolderHubSearchUiState(),
            createdFromSearch = null,
            tabReselectionVersion = 0,
            onQueryChange = {}
        ),
        callbacks = DocumentsListCallbacks(
            onAction = results::onAction,
            onDocumentPressStart = {},
            thumbnails = ThumbnailCallbacks(),
            onDocumentMenuExpandedChange = {}
        ),
        canNavigateBackFromDocumentList = false,
        onNavigateBack = {}
    )

    private enum class Surface(val entry: DocumentsRouteEntry) {
        Start(DocumentsRouteEntry(topLevelMode = DocumentsTopLevelMode.Home)),
        Favorites(DocumentsRouteEntry(topLevelMode = DocumentsTopLevelMode.Favorites));

        /** A result as the stream emits it: identified by the view it was computed for. */
        fun result(documents: List<DocumentUiModel>, query: String): DocumentsUiState {
            val identity = requestedIdentityOf(entry, filters(query))
            return if (documents.isEmpty()) {
                DocumentsUiState.Empty(identity = identity)
            } else {
                DocumentsUiState.Success(
                    documents = documents,
                    homeViewCounts = HomeViewCounts(all = StartDocuments.size),
                    identity = identity
                )
            }
        }
    }

    private data class Anchor(val name: String, val offset: Float)

    private companion object {
        const val Query = "Beta"
        const val LateFrames = 3
        val ListCardTagPrefix = DocumentListTestTags.card(0).removeSuffix("0")

        /** Frames past the 220 ms page fade, at 16 ms each. */
        const val CrossfadeFrames = 30

        fun filters(query: String) = DocumentsFilterBinding(
            searchQuery = query,
            documentListFilter = null,
            currentFilter = FolderFilter.All,
            categoryFilter = null,
            quickFilter = null,
            sortOrder = SortOrder.DATE_DESC
        )

        fun document(id: Long, name: String, isFavorite: Boolean = false) = DocumentUiModel(
            id = id,
            fileName = "document-$id.pdf",
            displayName = name,
            formattedDate = "1. Jan 2026",
            pageCount = 1,
            thumbnailUri = null,
            fileUri = "file:///document-$id.pdf",
            formattedSize = "1 MB",
            ocrStatus = OcrStatus.DONE,
            extractedText = null,
            folderName = null,
            folderId = null,
            isFavorite = isFavorite
        )

        val StartDocuments: List<DocumentUiModel> =
            (1L..12L).map { id -> document(id, if (id == 2L) "Synthetic note $Query" else "Synthetic document $id") }
        val StartHits: List<DocumentUiModel> = listOf(StartDocuments[1])

        val MatchingFavorite = document(id = 102L, name = "Favorite note $Query", isFavorite = true)
        val MatchingOutsideFavorites = document(id = 200L, name = "Plain note $Query")
        val FavoriteDocuments: List<DocumentUiModel> =
            (101L..112L).map { id -> if (id == MatchingFavorite.id) MatchingFavorite else document(id, "Favorite document $id", isFavorite = true) }
    }
}
