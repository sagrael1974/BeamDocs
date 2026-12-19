package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.semantics.SemanticsActions
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.ui.list.components.FolderInteriorTestTags
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubTestTags
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import java.io.IOException
import kotlin.math.abs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.transform
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The folder interior's bar in the hosted Dokumenty tab ([DocumentsHostedRouteScene]), S3-B3c C1, C5,
 * C6 and C7: round Back, Search and the overflow, the folder name once the hero has scrolled off,
 * inline Search, selection, Detail and Retry. Synthetic names only.
 */
@RunWith(AndroidJUnit4::class)
class FolderInteriorBarHostedInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = DocumentsHostedRouteScene(composeRule)
    private val inBar = hasAnyAncestor(hasTestTag(FolderInteriorTestTags.Bar))

    @After
    fun tearDown() = scene.tearDown()

    /** C1: round Back and Search, no title while the hero shows; Back returns as today; nested Wszystkie keeps its bar. */
    @Test
    fun c1TheInteriorBarHasRoundBackAndSearchAndBackReturnsAsToday() {
        start()
        tile(DOM).performClick()
        scene.settle()
        assertInteriorBarAtRest("folder")
        barButton(R.string.back).performClick()
        scene.settle()
        assertEquals("Back from a folder shows Foldery", FolderFilter.All, scene.viewModel.currentFilter.value)
        assertEquals(DocumentsHostedRouteScene.FOLDERS, scene.currentRoute())
        composeRule.onNodeWithTag(FolderHubTestTags.Grid).assertExists()

        composeRule.onNodeWithTag(FolderHubTestTags.Unfiled).performClick()
        scene.settle()
        assertEquals(DocumentsHostedRouteScene.LIST, scene.currentRoute())
        assertInteriorBarAtRest("nested Bez folderu")
        barButton(R.string.back).performClick()
        scene.settle()
        assertEquals("Back from nested Bez folderu pops the list", DocumentsHostedRouteScene.FOLDERS, scene.currentRoute())

        composeRule.runOnUiThread { scene.nav.navigate("list/${DocumentListFilter.ALL.routeKey}") }
        scene.settle()
        assertEquals("nested Wszystkie has no interior bar", 0, scene.count(hasTestTag(FolderInteriorTestTags.Bar)))
        val inMaterialBar = hasAnyAncestor(hasTestTag(DocumentListTestTags.TopBar))
        assertEquals("its title", 1, scene.count(hasText(scene.string(R.string.documents_header)) and inMaterialBar))
        assertEquals("its overflow", 1, scene.count(hasContentDescription(scene.string(R.string.post_scan_more_actions)) and inMaterialBar))
    }

    /** C5: the third round button holds `Importuj PDF` and `Sortuj` with today's visibility. */
    @Test
    fun c5TheOverflowOffersImportAndSortWithTodaysVisibility() {
        start()
        tile(DOM).performClick()
        scene.settle()
        openOverflow()
        assertEquals(1, scene.count(hasText(scene.string(R.string.import_pdf))))
        assertEquals(1, scene.count(hasText(scene.string(R.string.sort_title))))
        listOf(R.string.folder_pin, R.string.folder_unpin, R.string.rename, R.string.delete).forEach { label ->
            assertEquals("no ${scene.string(label)} in the menu", 0, scene.count(hasText(scene.string(label))))
        }
        composeRule.onNode(hasText(scene.string(R.string.import_pdf))).performClick()
        scene.settle()
        assertEquals("the screen's import ran once", 1, scene.importClicks)

        openOverflow()
        composeRule.onNode(hasText(scene.string(R.string.sort_title))).performClick()
        scene.settle()
        assertEquals("today's sort dialog", 1, scene.count(hasText(scene.string(R.string.sort_title))))
        scene.dismissSheet()

        composeRule.onNodeWithTag(DocumentListTestTags.card(20L)).performTouchInput { longClick() }
        scene.settle()
        assertEquals("not reachable while selecting", 0, mergedCount(overflowMatcher() and isEnabled()))
        barButton(R.string.cd_clear_selection).performClick()
        scene.settle()

        barButton(R.string.back).performClick()
        scene.settle()
        tile(EMPTY).performClick()
        scene.settle()
        assertEquals("absent in an empty folder", 0, scene.count(overflowMatcher()))

        barButton(R.string.back).performClick()
        scene.settle()
        composeRule.onNodeWithTag(FolderHubTestTags.Unfiled).performClick()
        scene.settle()
        assertEquals("nested Bez folderu with documents", 1, scene.count(overflowMatcher()))
    }

    /** C5: with import disabled the item is disabled and a tap dispatches nothing; an empty Bez folderu has no overflow. */
    @Test
    fun c5DisabledImportDispatchesNothingAndAnEmptyBezFolderuHasNoOverflow() {
        scene.importEnabled = false
        start(documents = seed().filter { it.folderId != null })
        tile(DOM).performClick()
        scene.settle()
        openOverflow()
        val import = composeRule.onNode(hasText(scene.string(R.string.import_pdf)))
        import.assertIsNotEnabled()
        import.performClick()
        scene.settle()
        assertEquals("nothing dispatched", 0, scene.importClicks)

        composeRule.runOnUiThread { scene.nav.navigate("list/${DocumentListFilter.UNASSIGNED.routeKey}") }
        scene.settle()
        assertEquals("the interior bar", 1, scene.count(hasTestTag(FolderInteriorTestTags.Bar)))
        assertEquals("no overflow without documents", 0, scene.count(overflowMatcher()))
    }

    /** C6: once the hero has scrolled off the bar names the folder in one line; scrolled back, it does not. */
    @Test
    fun c6TheBarNamesTheFolderOnlyWhileTheHeroIsOffScreen() {
        start()
        tile(DOM).performClick()
        scene.settle()
        assertEquals("no title while the hero shows", 0, scene.count(hasTestTag(FolderInteriorTestTags.BarTitle)))

        scrollTo(SCROLLED_INDEX)
        assertEquals("the hero is off screen", 0, scene.count(hasTestTag(FolderInteriorTestTags.Hero)))
        assertBarTitle(DOM_NAME)

        scrollTo(0)
        composeRule.onNodeWithTag(FolderInteriorTestTags.Hero).assertExists()
        assertEquals("scrolled back: no title", 0, scene.count(hasTestTag(FolderInteriorTestTags.BarTitle)))
    }

    /**
     * C7: inline Search hides hero and heading, shows only matching rows or the no-hit state; the
     * Back sequence brings both back with the bar title that matches the hero, and the folder total.
     * Opened and closed without a query, and after a query that filtered the rows, the list keeps its
     * position: the hero stays off screen and the bar names the folder (App Flow, folder interior item 7).
     */
    @Test
    fun c7InlineSearchHidesHeroAndHeadingAndBackRestoresThem() {
        start()
        tile(DOM).performClick()
        scene.settle()
        scrollTo(SCROLLED_INDEX)
        val before = topCard()
        assertBarTitle(DOM_NAME)

        barButton(R.string.search_documents_pro).performClick()
        scene.settle()
        assertEquals("no hero in Search", 0, scene.count(hasTestTag(FolderInteriorTestTags.Hero)))
        assertEquals("no heading in Search", 0, scene.count(hasTestTag(FolderInteriorTestTags.Heading)))
        leaveSearch()
        assertSamePosition(before, topCard())
        assertBarTitle(DOM_NAME)

        barButton(R.string.search_documents_pro).performClick()
        scene.settle()
        composeRule.onNode(hasSetTextAction()).performTextInput("Document 20")
        scene.settle()
        assertEquals("only the matching row", listOf(20L), visibleCards())
        assertEquals(0, scene.count(hasTestTag(FolderInteriorTestTags.Hero)))
        composeRule.onNode(hasSetTextAction()).performTextInput(" zzqx")
        scene.settle()
        assertEquals("the no-hit state", 1, scene.count(hasText(scene.string(R.string.clear_search))))
        assertEquals(0, scene.count(hasTestTag(FolderInteriorTestTags.Hero)))
        leaveSearch()
        assertEquals("hero off screen", 0, scene.count(hasTestTag(FolderInteriorTestTags.Hero)))
        assertBarTitle(DOM_NAME)
        scrollTo(0)
        composeRule.onNodeWithTag(FolderInteriorTestTags.Heading).assertExists()
        assertHeroCount(DOM_COUNT)
    }

    /** Back until Search is closed: with the keyboard up the first Back hides it (szukaj-b P4), then one Back closes. */
    private fun leaveSearch() {
        repeat(2) { if (scene.count(hasTestTag(FolderInteriorTestTags.Bar)) == 0) scene.back() }
        assertEquals("still in the folder", FolderFilter.Folder(DOM, DOM_NAME), scene.viewModel.currentFilter.value)
        assertEquals("query cleared", "", scene.viewModel.searchQuery.value)
    }

    /**
     * C7: selection shows the count and Close, Search cannot be reached, `Przenieś` opens the move
     * dialog and cancelling writes nothing; Close restores the bar.
     */
    @Test
    fun c7SelectionKeepsCountAndCloseAndCancellingTheMoveWritesNothing() {
        start()
        tile(DOM).performClick()
        scene.settle()
        val folders = scene.library.documents.documents.value.associate { it.id to it.folderId }
        composeRule.onNodeWithTag(DocumentListTestTags.card(20L)).performTouchInput { longClick() }
        scene.settle()
        assertBarTitle(composeRule.activity.getString(R.string.selection_count, 1))
        barButton(R.string.cd_clear_selection).assertExists()
        assertEquals("Search cannot be reached", 0, mergedCount(hasContentDescription(scene.string(R.string.search_documents_pro)) and inBar and isEnabled()))
        assertEquals("no Back while selecting", 0, scene.count(hasContentDescription(scene.string(R.string.back)) and inBar))

        val chrome = requireNotNull(scene.selectionChrome) { "the shell's selection bar" }
        assertEquals(1, chrome.selectedCount)
        composeRule.runOnUiThread { chrome.onMove() }
        scene.settle()
        assertEquals("the move dialog", 1, scene.count(hasText(scene.string(R.string.move_to_folder))))
        scene.dismissSheet()
        assertEquals("cancelling writes nothing", folders, scene.library.documents.documents.value.associate { it.id to it.folderId })
        assertEquals(emptyList<String>(), scene.library.writes)

        barButton(R.string.cd_clear_selection).performClick()
        scene.settle()
        assertInteriorBarAtRest("after Close")
    }

    /**
     * C7: Detail and back keeps the folder and its position; after a failed read Retry shows the same folder.
     * AC12 (rule M2): the bar offers Search in the error state and after the retry.
     */
    @Test
    fun c7DetailKeepsTheFolderAndPositionAndRetryShowsTheSameFolder() {
        val reads = MutableStateFlow<List<DocumentItem>?>(seed())
        scene.start(folders = FOLDERS, documents = seed(), prepare = { library ->
            library.documents.librarySource = reads.transform { read -> emit(read ?: throw IOException("synthetic read failure")) }
        })
        composeRule.onNodeWithTag(DocumentListTestTags.SegmentFolders).performClick()
        scene.settle()
        tile(DOM).performClick()
        scene.settle()
        scrollTo(SCROLLED_INDEX)
        val before = topCard()
        // The second card on screen is whole; the first may sit half under the bar.
        composeRule.onNodeWithTag(DocumentListTestTags.card(cardsFromTop()[1])).performClick()
        scene.settle()
        assertEquals(DocumentsHostedRouteScene.DETAIL, scene.currentRoute())
        composeRule.runOnUiThread { scene.nav.popBackStack() }
        scene.settle()
        assertEquals(FolderFilter.Folder(DOM, DOM_NAME), scene.viewModel.currentFilter.value)
        assertSamePosition(before, topCard())
        assertBarTitle(DOM_NAME)

        reads.value = null
        scene.settle()
        composeRule.onNode(hasText(scene.string(R.string.retry))).assertExists()
        assertEquals("AC12: Search in the error state", 1, barSearchCount())
        reads.value = seed()
        composeRule.onNode(hasText(scene.string(R.string.retry))).performClick()
        scene.settle()
        assertEquals("Retry keeps the folder", FolderFilter.Folder(DOM, DOM_NAME), scene.viewModel.currentFilter.value)
        assertTrue("its cards", visibleCards().isNotEmpty() && visibleCards().all { it <= DOM_COUNT })
        assertEquals("AC12: Search after the retry", 1, barSearchCount())
    }

    private fun barSearchCount(): Int =
        mergedCount(hasContentDescription(scene.string(R.string.search_documents_pro)) and inBar and isEnabled())

    private fun start(documents: List<DocumentItem> = seed()) {
        scene.start(folders = FOLDERS, documents = documents)
        composeRule.onNodeWithTag(DocumentListTestTags.SegmentFolders).performClick()
        scene.settle()
    }

    private fun assertInteriorBarAtRest(where: String) {
        assertEquals("$where: one interior bar", 1, scene.count(hasTestTag(FolderInteriorTestTags.Bar)))
        assertEquals("$where: round Back", 1, scene.count(hasContentDescription(scene.string(R.string.back)) and inBar))
        assertEquals("$where: round Search", 1, mergedCount(hasContentDescription(scene.string(R.string.search_documents_pro)) and inBar and isEnabled()))
        assertEquals("$where: no title while the hero shows", 0, scene.count(hasTestTag(FolderInteriorTestTags.BarTitle)))
        composeRule.onNodeWithTag(FolderInteriorTestTags.Hero).assertExists()
        // Round: the button is as wide as it is high.
        val back = composeRule.onNode(hasContentDescription(scene.string(R.string.back)) and inBar).fetchSemanticsNode().boundsInRoot
        assertTrue("$where: round Back ${back.width} x ${back.height}", abs(back.width - back.height) < 1f)
    }

    private fun assertBarTitle(expected: String) {
        val node = composeRule.onNodeWithTag(FolderInteriorTestTags.BarTitle, useUnmergedTree = true)
        assertEquals(expected, node.fetchSemanticsNode().config.getOrNull(SemanticsProperties.Text)?.joinToString())
        val layouts = mutableListOf<TextLayoutResult>()
        node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        assertEquals("the title in one line", 1, layouts.single().lineCount)
    }

    private fun assertHeroCount(count: Int) {
        val countNode = composeRule.onNodeWithTag(FolderInteriorTestTags.HeroCount, useUnmergedTree = true)
        assertEquals(
            "the hero counts the folder's total",
            scene.plural(R.plurals.folder_document_count, count),
            countNode.fetchSemanticsNode().config.getOrNull(SemanticsProperties.Text)?.joinToString()
        )
    }

    private fun openOverflow() {
        composeRule.onNode(overflowMatcher()).performClick()
        scene.settle()
    }

    private fun overflowMatcher(): SemanticsMatcher =
        hasContentDescription(scene.string(R.string.post_scan_more_actions)) and inBar

    private fun barButton(label: Int): SemanticsNodeInteraction =
        composeRule.onNode(hasContentDescription(scene.string(label)) and inBar)

    private fun tile(id: Long): SemanticsNodeInteraction = composeRule.onNodeWithTag(FolderHubTestTags.tile(id))

    private fun scrollTo(index: Int) {
        composeRule.onNodeWithTag(DocumentListTestTags.List).performScrollToIndex(index)
        scene.settle()
    }

    private fun visibleCards(): List<Long> =
        ALL_IDS.filter { scene.count(hasTestTag(DocumentListTestTags.card(it))) > 0 }

    /** The cards on screen with their top edges, top-most first. */
    private fun cardTops(): List<Pair<Long, Float>> =
        ALL_IDS.mapNotNull { id ->
            composeRule.onAllNodes(hasTestTag(DocumentListTestTags.card(id))).fetchSemanticsNodes()
                .firstOrNull()?.let { id to it.boundsInRoot.top }
        }.sortedBy { it.second }

    private fun topCard(): Pair<Long, Float> = cardTops().first()

    private fun cardsFromTop(): List<Long> = cardTops().map { it.first }

    /** Counts in the merged tree, where a button carries its own enabled state. */
    private fun mergedCount(matcher: SemanticsMatcher): Int =
        composeRule.onAllNodes(matcher).fetchSemanticsNodes().size

    private fun assertSamePosition(before: Pair<Long, Float>, after: Pair<Long, Float>) {
        assertEquals("the same first card", before.first, after.first)
        assertTrue("the same offset: $before vs $after", abs(before.second - after.second) < 2f)
    }

    private companion object {
        const val DOM = 1L
        const val EMPTY = 3L
        const val OTHER = 5L
        const val DOM_NAME = "Dom"
        const val DOM_COUNT = 20
        const val SCROLLED_INDEX = 8
        val ALL_IDS = (1L..25L).toList()

        val FOLDERS = listOf(
            FolderItem(DOM, DOM_NAME, 1L),
            FolderItem(EMPTY, "Synthetic Empty", 2L),
            FolderItem(OTHER, "Synthetic Other", 3L)
        )

        /** 1-20 in Dom, 21-22 in Other, 23-25 unfiled. */
        fun seed(): List<DocumentItem> = ALL_IDS.map { id ->
            val folderId = when {
                id <= DOM_COUNT -> DOM
                id <= 22L -> OTHER
                else -> null
            }
            viewModelTestDocument(id = id, thumbnailRef = null, folderId = folderId)
        }
    }
}
