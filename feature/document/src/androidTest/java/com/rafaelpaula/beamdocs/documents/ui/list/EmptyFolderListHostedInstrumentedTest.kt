package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.ui.list.components.FolderInteriorTestTags
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubTestTags
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import kotlin.math.abs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * What an empty folder list offers (queue item (xxi) of S3-B3, scope `tmp/s3b3c-review-findings/scope.md`
 * AC2, AC3, AC4, AC6, AC9, AC10, AC11) in the hosted Dokumenty tab ([DocumentsHostedRouteScene]):
 * an empty nested list offers no reset, a folder list whose folder total is 0 offers no Search, and
 * outside those the exits are as before. Lists are emptied the way a user empties them: a move from
 * the list, its snackbar let pass by dismissing it, or `Pokaż` tapped. Synthetic names only.
 */
@RunWith(AndroidJUnit4::class)
class EmptyFolderListHostedInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val steps = FolderSearchPositionSteps(composeRule)
    private val scene get() = steps.scene
    private val inBar = hasAnyAncestor(hasTestTag(FolderInteriorTestTags.Bar))

    @After
    fun tearDown() = steps.tearDown()

    /** AC2: nested `Bez folderu` emptied by a move offers its sentence only; Back shows root `Foldery`. */
    @Test
    fun ac2AnEmptiedNestedBezFolderuOffersNoReset() {
        emptyNestedBezFolderu()
        assertHero(scene.string(R.string.unfiled_documents), 0)
        assertEquals("the sentence", 1, scene.count(hasText(scene.string(R.string.empty_unassigned_documents))))
        assertEquals("still the nested list", DocumentsHostedRouteScene.LIST, scene.currentRoute())
        assertEquals("still Unfiled", FolderFilter.Unfiled, scene.viewModel.currentFilter.value)
        assertEquals("no view_all link", 0, scene.count(hasText(scene.string(R.string.view_all))))
        assertEquals("no pill", 0, scene.count(hasTestTag(FolderInteriorTestTags.ViewAllButton)))
        assertBackShowsFoldery()
    }

    /** AC3: a folder shown by `Pokaż` on nested `Bez folderu` and emptied later offers no pill. */
    @Test
    fun ac3AFolderShownByPokazOnANestedListAndEmptiedOffersNoPill() {
        openNestedBezFolderu()
        moveFirstCardTo(EMPTY_NAME)
        steps.tapSnackbarShow()
        assertEquals(FolderFilter.Folder(EMPTY, EMPTY_NAME), scene.viewModel.currentFilter.value)
        assertHero(EMPTY_NAME, 1)
        moveFirstCardTo(scene.string(R.string.no_folder))
        letSnackbarPass()
        assertHero(EMPTY_NAME, 0)
        val body = composeRule.activity.getString(R.string.empty_folder_body, scene.string(R.string.detail_action_move_short))
        assertEquals("the title", 1, scene.count(hasText(scene.string(R.string.empty_folder_title))))
        assertEquals("the body", 1, scene.count(hasText(body)))
        assertEquals("still the nested list", DocumentsHostedRouteScene.LIST, scene.currentRoute())
        assertEquals("no pill", 0, scene.count(hasTestTag(FolderInteriorTestTags.ViewAllButton)))
        assertBackShowsFoldery()
    }

    /** AC4: a no-hit query in nested `Bez folderu` offers exactly `clear_search`, which keeps filter and route. */
    @Test
    fun ac4ANoHitQueryInNestedBezFolderuOffersOnlyClearSearch() {
        openNestedBezFolderu(documents = seed() + doc(UNFILED + 1, null))
        steps.openSearch()
        steps.typeQuery(NO_HIT)
        assertEquals("clear_search", 1, scene.count(hasText(scene.string(R.string.clear_search))))
        assertNoReset("a no-hit query")
        composeRule.onNode(hasText(scene.string(R.string.clear_search)) and hasClickAction()).performClick()
        scene.settle()
        assertEquals("query cleared", "", scene.viewModel.searchQuery.value)
        assertEquals("still Unfiled", FolderFilter.Unfiled, scene.viewModel.currentFilter.value)
        assertEquals("still the nested list", DocumentsHostedRouteScene.LIST, scene.currentRoute())
    }

    /** AC6: an unfiled list shown by `Pokaż` in the Dokumenty entry and emptied keeps `view_all` -> root `Foldery`. */
    @Test
    fun ac6AnEmptiedUnfiledListOutsideNestedListsKeepsViewAll() {
        start(seed())
        composeRule.onNodeWithTag(FolderHubTestTags.tile(OTHER)).performClick()
        scene.settle()
        moveFirstCardTo(scene.string(R.string.no_folder))
        steps.tapSnackbarShow()
        assertEquals("the unfiled list", FolderFilter.Unfiled, scene.viewModel.currentFilter.value)
        assertEquals("same entry", DocumentsHostedRouteScene.FOLDERS, scene.currentRoute())
        moveFirstCardTo(OTHER_NAME)
        letSnackbarPass()
        assertEquals("view_all", 1, scene.count(hasText(scene.string(R.string.view_all))))
        composeRule.onNode(hasText(scene.string(R.string.view_all)) and hasClickAction()).performClick()
        scene.settle()
        assertEquals(FolderFilter.All, scene.viewModel.currentFilter.value)
        assertEquals("", scene.viewModel.searchQuery.value)
        assertNull(scene.viewModel.categoryFilter.value)
        assertNull(scene.viewModel.quickFilter.value)
        assertEquals("same entry", DocumentsHostedRouteScene.FOLDERS, scene.currentRoute())
        composeRule.onNodeWithTag(FolderHubTestTags.Grid).assertExists()
    }

    /**
     * AC9: an empty folder from the hub and an emptied nested `Bez folderu` hold one enabled button,
     * Back, and no Search; a folder with documents holds one enabled Search; bar height and Back
     * bounds equal within 1 px in all three. All three are measured first, then asserted.
     */
    @Test
    fun ac9AnEmptyFolderListsBarHoldsOnlyBack() {
        start(seed() + doc(UNFILED, null))
        composeRule.onNodeWithTag(FolderHubTestTags.tile(DOM)).performClick()
        scene.settle()
        val filled = measureBar("populated folder")
        scene.back()
        composeRule.onNodeWithTag(FolderHubTestTags.tile(EMPTY)).performClick()
        scene.settle()
        val empty = measureBar("empty folder")
        scene.back()
        composeRule.onNodeWithTag(FolderHubTestTags.Unfiled).performClick()
        scene.settle()
        moveFirstCardTo(OTHER_NAME)
        letSnackbarPass()
        val nested = measureBar("empty nested Bez folderu")
        val table = listOf(filled, empty, nested).joinToString("; ")
        // The measurement as evidence (logcat, tag System.out): bar and Back bounds in px.
        println("AC9 bars [$table]")
        assertEquals("populated folder: one enabled Search [$table]", 1, filled.enabledSearch)
        listOf(empty, nested).forEach { bar ->
            assertEquals("${bar.where}: one enabled button [$table]", 1, bar.enabledButtons)
            assertEquals("${bar.where}: no Search node [$table]", 0, bar.searchNodes)
        }
        listOf(empty, nested).forEach { bar ->
            assertTrue("${bar.where}: bar height [$table]", abs(bar.bar.height - filled.bar.height) <= 1f)
            assertTrue("${bar.where}: Back bounds [$table]", sameBounds(bar.back, filled.back))
        }
    }

    /**
     * AC10: Search left by Back after a no-hit query, the stream held: on every frame after Search has
     * closed and before the stream resumes the list still shows the no-hit result and the bar holds
     * Search; the same while the stream resumes and at rest.
     */
    @Test
    fun ac10TheNoHitResultAfterSearchClosesKeepsSearchInTheBar() {
        start(seed())
        composeRule.onNodeWithTag(FolderHubTestTags.tile(DOM)).performClick()
        scene.settle()
        steps.openSearch()
        steps.typeQuery(NO_HIT)
        assertEquals("the no-hit result", emptyList<Long>(), cards())
        var sampled = 0
        steps.withHeldClock {
            var backs = 0
            while (steps.searchOpen()) {
                check(backs++ < 2) { "Search did not close after two Backs" }
                composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
                repeat(CLOSE_FRAMES) { if (steps.searchOpen()) steps.stepFrame(stream = false) }
            }
            assertEquals("query cleared in the view model", "", scene.viewModel.searchQuery.value)
            repeat(HELD_FRAMES) {
                steps.stepFrame(stream = false)
                assertEquals("frame $sampled after the close: the no-hit result", emptyList<Long>(), cards())
                assertEquals("frame $sampled after the close: Search in the bar", 1, enabledSearch())
                sampled += 1
            }
            var frames = 0
            while (cards().isEmpty()) {
                check(frames++ < MAX_FRAMES) { "the unfiltered result never came in" }
                steps.stepFrame(stream = true)
                assertEquals("frame $frames as the stream resumes: Search in the bar", 1, enabledSearch())
            }
        }
        scene.settle()
        assertTrue("sampled frames: $sampled", sampled > 0)
        assertEquals("at rest: Search in the bar", 1, enabledSearch())
        assertTrue("at rest: the folder's rows", cards().isNotEmpty())
    }

    /**
     * AC11: a folder with one document, emptied by a move while inline Search is open: field and close
     * work, the body is the old one with its text link; after the close the bar has no Search and the
     * body is the empty folder with hero and pill.
     */
    @Test
    fun ac11AFolderEmptiedDuringSearchKeepsTheOldBodyUntilSearchCloses() {
        start(seed())
        composeRule.onNodeWithTag(FolderHubTestTags.tile(OTHER)).performClick()
        scene.settle()
        steps.openSearch()
        moveFirstCardTo(DOM_NAME)
        letSnackbarPass()
        steps.assertSearchOpen()
        assertEquals("the field", 1, scene.count(hasSetTextAction()))
        assertEquals("no hero", 0, scene.count(hasTestTag(FolderInteriorTestTags.Hero)))
        assertEquals("the old body's text link", 1, scene.count(hasText(scene.string(R.string.empty_folder_view_all_documents))))
        assertEquals("no pill", 0, scene.count(hasTestTag(FolderInteriorTestTags.ViewAllButton)))
        steps.typeQuery(NO_HIT)
        assertEquals("the field works", NO_HIT, scene.viewModel.searchQuery.value)
        assertEquals("clear_search", 1, scene.count(hasText(scene.string(R.string.clear_search))))
        composeRule.onNode(hasContentDescription(scene.string(R.string.cd_search_close))).performClick()
        scene.settle()
        steps.assertSearchLeft()
        assertEquals("still the folder", FolderFilter.Folder(OTHER, OTHER_NAME), scene.viewModel.currentFilter.value)
        composeRule.onNodeWithTag(FolderInteriorTestTags.Hero).assertExists()
        composeRule.onNodeWithTag(FolderInteriorTestTags.EmptyFolder).assertExists()
        assertEquals("the pill", 1, scene.count(hasTestTag(FolderInteriorTestTags.ViewAllButton)))
        assertEquals("after the close: no Search node", 0, scene.count(hasContentDescription(scene.string(R.string.search_documents_pro))))
    }

    /** Hub with one unfiled document; `Bez folderu` opened and the document moved into `Synthetic Other`. */
    private fun emptyNestedBezFolderu() {
        openNestedBezFolderu()
        moveFirstCardTo(OTHER_NAME)
        letSnackbarPass()
    }

    private fun openNestedBezFolderu(documents: List<DocumentItem> = seed() + doc(UNFILED, null)) {
        start(documents)
        composeRule.onNodeWithTag(FolderHubTestTags.Unfiled).performClick()
        scene.settle()
        assertEquals(DocumentsHostedRouteScene.LIST, scene.currentRoute())
    }

    private fun start(documents: List<DocumentItem>) {
        scene.start(folders = FOLDERS, documents = documents)
        composeRule.onNodeWithTag(DocumentListTestTags.SegmentFolders).performClick()
        scene.settle()
    }

    /** Selects the first card on screen and moves it through the shell's `Przenieś` to [target]. */
    private fun moveFirstCardTo(target: String) {
        val card = requireNotNull(cards().firstOrNull()) { "no card to move" }
        composeRule.onNodeWithTag(DocumentListTestTags.card(card)).performTouchInput { longClick() }
        scene.settle()
        val chrome = requireNotNull(scene.selectionChrome) { "the shell's selection bar" }
        composeRule.runOnUiThread { chrome.onMove() }
        scene.settle()
        composeRule.onAllNodes(hasText(target) and hasClickAction()).onLast().performClick()
        scene.settle()
    }

    /** The Move snackbar is let pass without `Pokaż`: it shows, then it is dismissed. */
    private fun letSnackbarPass() {
        check(scene.snackbar.currentSnackbarData != null) { "the Move snackbar did not show" }
        scene.dismissSnackbar()
    }

    private fun assertBackShowsFoldery() {
        scene.back()
        assertEquals("Back shows root Foldery", DocumentsHostedRouteScene.FOLDERS, scene.currentRoute())
        composeRule.onNodeWithTag(FolderHubTestTags.Grid).assertExists()
    }

    private fun assertNoReset(where: String) {
        assertEquals("$where: no view_all", 0, scene.count(hasText(scene.string(R.string.view_all))))
        assertEquals("$where: no folder link", 0, scene.count(hasText(scene.string(R.string.empty_folder_view_all_documents))))
        assertEquals("$where: no pill", 0, scene.count(hasTestTag(FolderInteriorTestTags.ViewAllButton)))
    }

    private fun assertHero(name: String, count: Int) {
        assertEquals("hero name", name, text(FolderInteriorTestTags.HeroName))
        assertEquals("hero count", scene.plural(R.plurals.folder_document_count, count), text(FolderInteriorTestTags.HeroCount))
    }

    private fun text(tag: String): String? = composeRule.onNodeWithTag(tag, useUnmergedTree = true)
        .fetchSemanticsNode().config.getOrNull(SemanticsProperties.Text)?.joinToString()

    private class Bar(val where: String, val bar: Rect, val back: Rect, val enabledButtons: Int, val enabledSearch: Int, val searchNodes: Int) {
        override fun toString() = "$where: bar $bar h=${bar.height}, Back $back, enabled buttons $enabledButtons, " +
            "enabled Search $enabledSearch, Search nodes $searchNodes"
    }

    private fun measureBar(where: String): Bar = Bar(
        where = where,
        bar = composeRule.onNodeWithTag(FolderInteriorTestTags.Bar, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot,
        back = composeRule.onNode(hasContentDescription(scene.string(R.string.back)) and inBar).fetchSemanticsNode().boundsInRoot,
        enabledButtons = merged(hasClickAction() and isEnabled() and inBar),
        enabledSearch = enabledSearch(),
        searchNodes = scene.count(hasContentDescription(scene.string(R.string.search_documents_pro)))
    )

    private fun enabledSearch(): Int = merged(hasContentDescription(scene.string(R.string.search_documents_pro)) and inBar and isEnabled())

    private fun merged(matcher: SemanticsMatcher): Int = composeRule.onAllNodes(matcher).fetchSemanticsNodes().size

    private fun sameBounds(a: Rect, b: Rect): Boolean =
        abs(a.left - b.left) <= 1f && abs(a.top - b.top) <= 1f && abs(a.right - b.right) <= 1f && abs(a.bottom - b.bottom) <= 1f

    private fun cards(): List<Long> = ALL_IDS.filter { scene.count(hasTestTag(DocumentListTestTags.card(it))) > 0 }

    private companion object {
        const val DOM = 1L
        const val EMPTY = 3L
        const val OTHER = 5L
        const val DOM_NAME = "Dom"
        const val OTHER_NAME = "Synthetic Other"
        const val EMPTY_NAME = "Synthetic Empty"
        const val UNFILED = 9L
        const val NO_HIT = "zzqx no hit"
        const val CLOSE_FRAMES = 30
        const val HELD_FRAMES = 30
        const val MAX_FRAMES = 120
        val ALL_IDS = (1L..10L).toList()

        val FOLDERS = listOf(
            FolderItem(DOM, DOM_NAME, 1L),
            FolderItem(EMPTY, EMPTY_NAME, 2L),
            FolderItem(OTHER, OTHER_NAME, 3L)
        )

        fun doc(id: Long, folderId: Long?): DocumentItem = viewModelTestDocument(id = id, thumbnailRef = null, folderId = folderId)

        /** 1-4 in Dom, 5 alone in Synthetic Other, none unfiled. */
        fun seed(): List<DocumentItem> = (1L..4L).map { doc(it, DOM) } + doc(OTHER, OTHER)
    }
}
