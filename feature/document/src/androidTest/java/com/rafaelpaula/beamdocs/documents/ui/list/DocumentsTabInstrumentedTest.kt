package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The Dokumenty tab root (BeamDocs_App_Flow.md -> Dokumenty) through a real `NavHost`: the real
 * [DocumentsViewModel] over the in-memory fakes, the production screen, a Detail stand-in and a
 * second tab for the tab switch. Synthetic documents and folders only.
 */
@RunWith(AndroidJUnit4::class)
class DocumentsTabInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = StartReturnScene(composeRule)
    private lateinit var nav: NavHostController

    @After
    fun tearDown() = scene.tearDown()

    @Test
    fun loadingShowsNoCountsThenChipsNarrowTheListAndKeepTheirTotals() {
        show(settle = false)
        segmentAll().assertIsSelected().assert(hasContentDescription(string(R.string.documents_segment_all)))
        chip(DocumentsChip.Important).assertIsNotEnabled()

        scene.settle()
        segmentAll().assert(hasContentDescription(documentsLabel(R.string.documents_segment_all, 6)))
        segmentFolders().assert(hasContentDescription(foldersLabel(2)))
        assertEquals(ALL_IDS, visibleCards())
        assertTotals()

        chip(DocumentsChip.Important).performClick()
        scene.settle()
        assertEquals(setOf(1L, 2L), visibleCards())
        countLine().assertTextEquals(plural(R.plurals.folder_document_count, 2))
        assertTotals()

        chip(DocumentsChip.WithDueDate).performClick()
        scene.settle()
        chip(DocumentsChip.Important).assertIsNotSelected()
        assertEquals(setOf(1L, 3L, 5L), visibleCards())
        assertTotals()

        chip(DocumentsChip.WithDueDate).performClick()
        scene.settle()
        chip(DocumentsChip.WithDueDate).assertIsNotSelected()
        assertEquals(ALL_IDS, visibleCards())
        countLine().assertTextEquals(plural(R.plurals.folder_document_count, 6))
    }

    @Test
    fun aChipWithoutDocumentsOffersTheWholeLibraryBack() {
        show(items = seed().map { it.copy(isFavorite = false) })

        chip(DocumentsChip.Important).performClick()
        scene.settle()
        composeRule.onNodeWithTag(DocumentListTestTags.FilterEmpty).assertExists()
        assertEquals(emptySet<Long>(), visibleCards())

        composeRule.onNodeWithText(string(R.string.documents_filter_show_all)).performClick()
        scene.settle()
        chip(DocumentsChip.Important).assertIsNotSelected()
        assertEquals(ALL_IDS, visibleCards())
    }

    /** Since S4a the `Ważne` chip is the only place for marked documents (the Ważne tab is gone). */
    @Test
    fun theImportantChipShowsOnlyMarkedDocumentsAndDropsOneWhoseFlagIsCleared() {
        val reads = MutableStateFlow<List<DocumentItem>?>(seed())
        show(librarySource = reads)

        chip(DocumentsChip.Important).performClick()
        scene.settle()
        assertEquals(setOf(1L, 2L), visibleCards())

        reads.value = seed().map { if (it.id == 1L) it.copy(isFavorite = false) else it }
        scene.settle()
        chip(DocumentsChip.Important).assertIsSelected()
        assertEquals(setOf(2L), visibleCards())
        chip(DocumentsChip.Important).assert(hasContentDescription(documentsLabel(R.string.favorites, 1)))
    }

    /** S4a removed the hub's `Terminy` shortcut: due dates alone show no shortcut row tile. */
    @Test
    fun theHubOffersOnlyBezFolderuAndOnlyWhileUnfiledDocumentsExist() {
        show(items = seed().map { if (it.folderId == null) it.copy(folderId = 8L) else it })
        segmentFolders().performClick()
        scene.settle()
        assertEquals("due dates exist but no unfiled document", 0, shortcutCount(R.string.folders_shortcut_unfiled_title))
        assertEquals(0, shortcutCount(R.string.reminders_screen_title))
    }

    @Test
    fun theHubShowsBezFolderuWithUnfiledDocumentsAndNoTerminyShortcut() {
        show()
        segmentFolders().performClick()
        scene.settle()
        assertEquals(1, shortcutCount(R.string.folders_shortcut_unfiled_title))
        assertEquals(0, shortcutCount(R.string.reminders_screen_title))
    }

    @Test
    fun switchAndChipsAreDisabledWhileSelecting() {
        show()
        chip(DocumentsChip.Unfiled).performClick()
        scene.settle()

        composeRule.onNodeWithTag(DocumentListTestTags.card(1L)).performTouchInput { longClick() }
        scene.settle()
        listOf(segmentAll(), segmentFolders()).forEach { it.assertIsNotEnabled() }
        DocumentsChip.entries.forEach { chip(it).assertIsNotEnabled() }
        assertEquals(setOf(1L, 3L), visibleCards())

        back()
        listOf(segmentAll(), segmentFolders()).forEach { it.assertIsEnabled() }
        DocumentsChip.entries.forEach { chip(it).assertIsEnabled() }
        chip(DocumentsChip.Unfiled).assertIsSelected()
    }

    @Test
    fun segmentAndChipSurviveDetailAndATabSwitch() {
        show()
        chip(DocumentsChip.Unfiled).performClick()
        scene.settle()

        composeRule.runOnUiThread { nav.navigate(DETAIL) }
        scene.settle()
        composeRule.runOnUiThread { nav.popBackStack() }
        scene.settle()
        chip(DocumentsChip.Unfiled).assertIsSelected()
        assertEquals(setOf(1L, 3L), visibleCards())

        switchTab(START)
        switchTab(FOLDERS)
        segmentAll().assertIsSelected()
        chip(DocumentsChip.Unfiled).assertIsSelected()
        assertEquals(setOf(1L, 3L), visibleCards())

        segmentFolders().performClick()
        scene.settle()
        switchTab(START)
        switchTab(FOLDERS)
        segmentFolders().assertIsSelected()
        composeRule.onAllNodesWithText(FOLDER_ALPHA).onFirst().assertExists()
    }

    @Test
    fun aFolderFromTheHubReturnsToFolderyAndAnErrorRetriesOnTheSameChip() {
        val reads = MutableStateFlow<List<DocumentItem>?>(seed())
        show(librarySource = reads)

        segmentFolders().performClick()
        scene.settle()
        composeRule.onAllNodesWithText(FOLDER_ALPHA).onFirst().performClick()
        scene.settle()
        assertEquals(setOf(2L, 4L, 5L), visibleCards())
        back()
        segmentFolders().assertIsSelected()
        composeRule.onAllNodesWithText(FOLDER_ALPHA).onFirst().assertExists()

        segmentAll().performClick()
        chip(DocumentsChip.Important).performClick()
        scene.settle()
        reads.value = null
        scene.settle()
        composeRule.onNodeWithText(string(R.string.retry)).assertExists()

        reads.value = seed()
        composeRule.onNodeWithText(string(R.string.retry)).performClick()
        scene.settle()
        segmentAll().assertIsSelected()
        chip(DocumentsChip.Important).assertIsSelected()
        assertEquals(setOf(1L, 2L), visibleCards())
        assertTotals()
    }

    @Test
    fun oneReselectScrollsOnceAndIsNeverReplayed() {
        val many = (1L..30L).map { id -> document(id, DAY_A.minusDays(id)) }
        show(items = many)

        scrollDown()
        reselect()
        assertEquals("the reselect scrolled to the top", true, topCardCount() > 0)

        scrollDown()
        composeRule.runOnUiThread { nav.navigate(DETAIL) }
        scene.settle()
        composeRule.runOnUiThread { nav.popBackStack() }
        scene.settle()
        assertEquals("a return from Detail does not replay it", 0, topCardCount())

        segmentFolders().performClick()
        scene.settle()
        segmentAll().performClick()
        scene.settle()
        assertEquals("a segment switch does not replay it", 0, topCardCount())
    }

    @Test
    fun searchFindsWhatTheChipExcludesAndAFolderHitReturnsToFoldery() {
        show(folderSearch = true)
        chip(DocumentsChip.Important).performClick()
        scene.settle()

        openSearch("Document 4")
        composeRule.onAllNodes(hasText("Document 4", substring = true), useUnmergedTree = true)
            .onFirst().assertExists()
        back()
        back()
        assertEquals("", scene.folderSearchHolder?.query?.value)
        chip(DocumentsChip.Important).assertIsSelected()
        assertEquals(setOf(1L, 2L), visibleCards())

        openSearch("Alpha")
        // The folder row, not a document row that names the folder: it carries the folder's count.
        composeRule.onAllNodes(
            hasText(FOLDER_ALPHA, substring = true) and
                hasText(plural(R.plurals.folder_document_count, 3), substring = true)
        ).onFirst().performClick()
        scene.settle()
        assertEquals(setOf(2L, 4L, 5L), visibleCards())
        back()
        segmentFolders().assertIsSelected()
        assertEquals(0, scene.count(hasTestTag(DocumentListTestTags.SearchField)))
        assertEquals("", scene.folderSearchHolder?.query?.value)
    }

    private fun show(
        items: List<DocumentItem> = seed(),
        settle: Boolean = true,
        folderSearch: Boolean = false,
        librarySource: MutableStateFlow<List<DocumentItem>?>? = null
    ) {
        scene.start(
            items = items,
            folders = FakeFoldersRepository(MutableStateFlow(FOLDERS_SEED)),
            recent = StartReturnScene.RecentRead.Documents(items),
            reminders = REMINDERS,
            folderSearch = folderSearch
        ) { Host() }
        librarySource?.let { source ->
            scene.repository.librarySource = source.map { it ?: throw IOException("synthetic read failure") }
        }
        scene.settle()
        composeRule.runOnUiThread { nav.navigate(FOLDERS) }
        composeRule.waitForIdle()
        if (settle) scene.settle()
    }

    @Composable
    private fun Host() {
        val navController = rememberNavController()
        nav = navController
        NavHost(navController = navController, startDestination = START) {
            route(START, startEntry, navController)
            route(FOLDERS, DocumentsRouteEntry(DocumentsTopLevelMode.Folders), navController)
            composable(DETAIL) { Text("Detail cover") }
        }
    }

    private fun NavGraphBuilder.route(name: String, entry: DocumentsRouteEntry, navController: NavHostController) {
        composable(name) { backStackEntry -> scene.NavHostRoute(entry, navController, backStackEntry) }
    }

    /** A tab tap as the shell makes it: the tab's state is saved and restored. */
    private fun switchTab(route: String) {
        composeRule.runOnUiThread {
            nav.navigate(route) {
                popUpTo(START) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
        scene.settle()
    }

    private fun reselect() {
        composeRule.runOnUiThread { scene.foldersTabReselectionVersion.intValue += 1 }
        scene.settle()
    }

    private fun scrollDown() {
        composeRule.onNodeWithTag(DocumentListTestTags.List).performScrollToIndex(SCROLL_INDEX)
        scene.settle()
        assertEquals("scrolled away from the top", 0, topCardCount())
    }

    /** The newest document, first in the list. */
    private fun topCardCount(): Int = scene.count(hasTestTag(DocumentListTestTags.card(1L)))

    private fun openSearch(query: String) {
        composeRule.onNodeWithContentDescription(string(R.string.folder_search_placeholder)).performClick()
        scene.settle()
        composeRule.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag(DocumentListTestTags.SearchField)))
            .performTextInput(query)
        scene.settle()
    }

    private fun back() {
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        scene.settle()
    }

    private fun assertTotals() {
        chip(DocumentsChip.Important).assert(hasContentDescription(documentsLabel(R.string.favorites, 2)))
        chip(DocumentsChip.WithDueDate)
            .assert(hasContentDescription(documentsLabel(R.string.documents_filter_with_due_date, 3)))
        chip(DocumentsChip.Unfiled).assert(hasContentDescription(documentsLabel(R.string.no_folder, 2)))
    }

    /** A shortcut tile: one clickable node whose description starts with its label. */
    private fun shortcutCount(labelId: Int): Int =
        scene.count(hasClickAction() and hasContentDescription("${string(labelId)}, ", substring = true))

    private fun visibleCards(): Set<Long> =
        (1L..30L).filter { scene.count(hasTestTag(DocumentListTestTags.card(it))) > 0 }.toSet()

    private fun segmentAll(): SemanticsNodeInteraction = composeRule.onNodeWithTag(DocumentListTestTags.SegmentAll)

    private fun segmentFolders(): SemanticsNodeInteraction =
        composeRule.onNodeWithTag(DocumentListTestTags.SegmentFolders)

    private fun chip(chip: DocumentsChip): SemanticsNodeInteraction =
        composeRule.onNodeWithTag(DocumentListTestTags.chip(chip.name))

    private fun countLine(): SemanticsNodeInteraction = composeRule.onNodeWithTag(DocumentListTestTags.CountLine)

    private fun string(id: Int): String = composeRule.activity.getString(id)

    private fun plural(id: Int, count: Int): String = composeRule.activity.resources.getQuantityString(id, count, count)

    private fun documentsLabel(labelId: Int, count: Int): String =
        composeRule.activity.resources.getQuantityString(
            R.plurals.documents_option_documents_a11y,
            count,
            string(labelId),
            count
        )

    private fun foldersLabel(count: Int): String =
        composeRule.activity.resources.getQuantityString(
            R.plurals.documents_option_folders_a11y,
            count,
            string(R.string.folders),
            count
        )

    private companion object {
        const val START = "start"
        const val FOLDERS = "folders"
        const val DETAIL = "detail"
        const val SCROLL_INDEX = 25
        const val FOLDER_ALPHA = "Synthetic Alpha"
        const val FOLDER_BETA = "Synthetic Beta"
        val ALL_IDS = (1L..6L).toSet()
        val DAY_A: LocalDate = LocalDate.of(2026, 9, 15)
        val DAY_B: LocalDate = LocalDate.of(2026, 9, 10)

        val FOLDERS_SEED = listOf(FolderItem(7L, FOLDER_ALPHA, 1L), FolderItem(8L, FOLDER_BETA, 2L))

        /** 1 and 3 unfiled; 1 and 2 important; 1, 3 and 5 with a due date (3 and 5 past); 6 in Beta. */
        fun seed(): List<DocumentItem> = listOf(
            document(1L, DAY_A, isFavorite = true),
            document(2L, DAY_A, folderId = 7L, isFavorite = true),
            document(3L, DAY_B),
            document(4L, DAY_B, folderId = 7L),
            document(5L, DAY_B, folderId = 7L),
            document(6L, DAY_B, folderId = 8L)
        )

        /** A due date of a missing document (99) counts for nothing. */
        val REMINDERS = listOf(
            reminder(1L, "2026-10-01"),
            reminder(3L, "2026-09-01"),
            reminder(5L, "2026-09-12"),
            reminder(99L, "2026-10-02")
        )

        fun document(
            id: Long,
            day: LocalDate,
            folderId: Long? = null,
            isFavorite: Boolean = false
        ): DocumentItem =
            viewModelTestDocument(id = id, thumbnailRef = null, folderId = folderId, isFavorite = isFavorite)
                .copy(createdAt = day.atTime(8, 0).toInstant(ZoneOffset.UTC).toEpochMilli() + id)

        fun reminder(documentId: Long, dueDate: String): DocumentReminder =
            DocumentReminder(
                reminderId = "synthetic-$documentId",
                documentId = documentId,
                title = "Synthetic due date",
                dueDate = dueDate,
                reminderOption = DocumentReminderOption.NONE,
                source = DocumentReminderSource.MANUAL,
                createdAt = 1L,
                updatedAt = 1L
            )
    }
}
