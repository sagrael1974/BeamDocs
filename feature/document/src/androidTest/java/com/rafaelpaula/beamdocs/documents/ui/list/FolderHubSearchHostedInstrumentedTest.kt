package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasAnySibling
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubTestTags
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import org.junit.After
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Search and the hub in the hosted Dokumenty tab ([DocumentsHostedRouteScene]): a folder created
 * from Search is scrolled to by id and outlined for 1.2 s on the test clock, nothing replays (B13);
 * Search's folder rows have no swipe and no selection, a tap opens the folder and the row's three dots
 * are the only way to its options (P3, Rafael D3 2026-12-17). Synthetic names only.
 */
@RunWith(AndroidJUnit4::class)
class FolderHubSearchHostedInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = DocumentsHostedRouteScene(composeRule)

    @After
    fun tearDown() = scene.tearDown()

    @Test
    fun b13AFolderCreatedFromSearchOnFolderyIsScrolledToAndOutlinedFor1200Ms() {
        show()
        segmentFolders().performClick()
        scene.settle()
        createFromSearchField(NEW_A)
        assertOutlinedThenCleared(NEW_A_ID)

        tile(NEW_A_ID).performClick()
        scene.settle()
        scene.back()
        assertEquals("a return replays no outline", 0, outlines())
        assertEquals("a return replays no scroll", 0f, hubOffset())
    }

    @Test
    fun b13FromWszystkieSearchClosesOnFolderyAndTheTileIsOutlined() {
        show()
        createFromSearchField(NEW_A)
        assertOutlinedThenCleared(NEW_A_ID)
        segmentFolders().assertIsSelected()
        assertEquals("Search is closed", 0, scene.count(hasTestTag(DocumentListTestTags.SearchField)))
    }

    @Test
    fun b13ALateTileASecondCreationAndAnExcludingFilterBehaveAsWritten() {
        show()
        segmentFolders().performClick()
        scene.settle()

        scene.library.holdCreatedFolders = true
        createByAction(NEW_A)
        advance(LATE_MILLIS)
        assertEquals("not outlined before it is visible", 0, outlines())
        scene.library.holdCreatedFolders = false
        scene.library.releaseHeldFolders()
        val outlinedAt = advanceUntilOutlined(NEW_A_ID)
        assertTrue("found within 1.5 s ($outlinedAt ms)", outlinedAt <= WAIT_MILLIS)

        composeRule.runOnUiThread { scene.snackbar.currentSnackbarData?.dismiss() }
        createByAction(NEW_B)
        val movedAfter = advanceUntilOutlined(NEW_B_ID)
        assertTrue("moved while A was still outlined ($movedAfter ms)", movedAfter < HIGHLIGHT_MILLIS)
        assertEquals("the outline moved to the newer tile", 0, scene.count(outlineOf(NEW_A_ID)))
        advance(HIGHLIGHT_MILLIS + FRAME)
        composeRule.mainClock.autoAdvance = true
        scene.settle()

        scene.dismissSnackbar()
        scene.reselect()
        selectPinnedOnly()
        createByAction(NEW_C)
        advance(WAIT_MILLIS + FRAME)
        assertEquals("an excluded folder is not outlined", 0, outlines())
        assertEquals("nothing scrolled", 0f, hubOffset())
        composeRule.mainClock.autoAdvance = true
        composeRule.onNodeWithTag(FolderHubTestTags.Status).performClick()
        scene.settle()
        assertEquals("no late outline", 0, outlines())
        assertEquals("no late scroll", 0f, hubOffset())
    }

    /** P3-AC1: long press and swipe change nothing; a tap closes Search and opens the folder. */
    @Test
    fun p3Ac1LongPressAndSwipeOnASearchRowChangeNothingAndATapOpensTheFolder() {
        show(documents = AC_DOCUMENTS)
        openSearch(QUERY)
        val node = row(GAMMA_NAME).fetchSemanticsNode()
        assertFalse("the row exposes no long-click action", node.config.contains(SemanticsActions.OnLongClick))
        val resting = node.boundsInRoot

        row(GAMMA_NAME).performTouchInput { longClick() }
        scene.settle()
        assertNothingChanged("long press", resting)
        row(GAMMA_NAME).performTouchInput { swipeLeft() }
        scene.settle()
        assertNothingChanged("swipe left", resting)
        row(GAMMA_NAME).performTouchInput { swipeRight() }
        scene.settle()
        assertNothingChanged("swipe right", resting)

        row(GAMMA_NAME).performClick()
        scene.settle()
        assertEquals("the tap closes Search", 0, scene.count(hasTestTag(DocumentListTestTags.SearchOverlay)))
        assertEquals("the hub is not drawn in the folder", 0, scene.count(hasTestTag(FolderHubTestTags.Grid)))
        composeRule.onNodeWithTag(DocumentListTestTags.card(GAMMA_DOCUMENT)).assertExists()
        scene.back()
        segmentFolders().assertIsSelected()
        composeRule.onNodeWithTag(FolderHubTestTags.Grid).assertExists()
        assertEquals("Back does not reopen Search", 0, scene.count(hasTestTag(DocumentListTestTags.SearchOverlay)))
        assertEquals(emptyList<String>(), scene.library.writes)
    }

    /** P3-AC2: the row's three dots run the one options chain, for that folder only. */
    @Test
    fun p3Ac2TheRowsOptionsButtonRunsTheOneChainForThatFolderOnly() {
        show(documents = AC_DOCUMENTS)
        openSearch(QUERY)
        optionsOf(BETA_NAME).performClick()
        scene.settle()
        assertEquals("opening the options writes nothing", emptyList<String>(), scene.library.writes)
        assertSheetFor(BETA_NAME, documents = 2)
        scene.dismissSheet()
        assertEquals("a dismissed sheet leaves nothing pending", 0, sheetCount())

        scene.library.countFailure = IOException("synthetic count failure")
        optionsOf(BETA_NAME).performClick()
        scene.settle()
        assertTrue(scene.shownMessages.contains(scene.string(R.string.error_load_failed)))
        assertEquals("a failed count opens no sheet", 0, sheetCount())
        scene.dismissSnackbar()
        scene.library.countFailure = null

        openSheetAction(BETA_NAME, R.string.rename)
        composeRule.onNodeWithText(scene.string(R.string.rename_folder_title)).assertExists()
        composeRule.onNodeWithText(scene.string(R.string.cancel)).performClick()
        scene.settle()
        openSheetAction(GAMMA_NAME, R.string.delete)
        composeRule.onNodeWithText(scene.string(R.string.delete_folder_title)).assertExists()
        composeRule.onNodeWithText(scene.string(R.string.cancel)).performClick()
        scene.settle()
        assertEquals("dismissing the sheet or a dialog writes nothing", emptyList<String>(), scene.library.writes)

        scene.library.deleteFailure = IOException("synthetic delete failure")
        confirmDelete(GAMMA_NAME)
        assertTrue(scene.shownMessages.contains(scene.string(R.string.error_delete_failed)))
        assertTrue("the folder stays", scene.library.folders.value.any { it.id == GAMMA })
        assertEquals("its documents stay in it", listOf<Long?>(GAMMA), folderOf(GAMMA_DOCUMENT))
        scene.dismissSnackbar()
        scene.library.deleteFailure = null

        confirmDelete(GAMMA_NAME)
        assertEquals(listOf("delete-keeping:$GAMMA", "delete-keeping:$GAMMA"), scene.library.writes)
        assertFalse("the folder is gone", scene.library.folders.value.any { it.id == GAMMA })
        assertEquals("its document is kept, unfiled", listOf<Long?>(null), folderOf(GAMMA_DOCUMENT))
        assertEquals("the other folders keep theirs", listOf<Long?>(BETA, BETA), folderOf(3L, 4L))
        assertEquals(FOLDERS.size - 1, scene.library.folders.value.size)
        scene.dismissSnackbar()

        openSheetAction(BETA_NAME, R.string.folder_pin)
        assertEquals(listOf("delete-keeping:$GAMMA", "delete-keeping:$GAMMA", "pin:$BETA:true"), scene.library.writes)
        assertEquals("only that folder is pinned", setOf(1L, BETA), scene.library.folders.value.filter { it.isPinned }.map { it.id }.toSet())
        scene.dismissSnackbar()

        openSheetAction(BETA_NAME, R.string.rename)
        val nameField = composeRule.onNode(hasSetTextAction() and !hasAnyAncestor(hasTestTag(DocumentListTestTags.SearchField)))
        nameField.performTextClearance()
        nameField.performTextInput(RENAMED)
        composeRule.onNodeWithText(scene.string(R.string.confirm)).performClick()
        scene.settle()
        assertEquals(listOf("delete-keeping:$GAMMA", "delete-keeping:$GAMMA", "pin:$BETA:true", "rename:$BETA"), scene.library.writes)
        assertEquals("only that folder is renamed", FOLDERS.filter { it.id != GAMMA }.map { if (it.id == BETA) RENAMED else it.name },
            scene.library.folders.value.map { it.name })
    }

    /**
     * P3-AC2: a press on the row's three dots held past the long-press timeout still opens that
     * folder's options; only the row's own long press does nothing (D3).
     */
    @Test
    fun p3Ac2ASlowPressOnTheRowsThreeDotsOpensItsOptions() {
        show(documents = AC_DOCUMENTS)
        openSearch(QUERY)
        optionsOf(BETA_NAME).performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + SLOW_PRESS_EXTRA_MILLIS)
            up()
        }
        scene.settle()
        assertSheetFor(BETA_NAME, documents = 2)
        assertEquals("opening the options writes nothing", emptyList<String>(), scene.library.writes)
        assertEquals("Search stays under the sheet", 1, scene.count(hasTestTag(DocumentListTestTags.SearchOverlay)))
    }

    private fun show(documents: List<DocumentItem> = DOCUMENTS) {
        scene.start(folders = FOLDERS, documents = documents, folderSearch = true)
    }

    private fun assertNothingChanged(phase: String, resting: Rect) {
        assertEquals("$phase: no sheet", 0, sheetCount())
        assertEquals("$phase: no write", emptyList<String>(), scene.library.writes)
        assertEquals("$phase: Search stays", 1, scene.count(hasTestTag(DocumentListTestTags.SearchOverlay)))
        assertEquals("$phase: the query stays", 1, scene.count(hasSetTextAction() and hasText(QUERY) and
            hasAnyAncestor(hasTestTag(DocumentListTestTags.SearchField))))
        assertFalse("$phase: not selected", rowDescription(GAMMA_NAME).contains(scene.string(R.string.cd_document_selected)))
        assertEquals("$phase: no selection bar", 0, scene.count(hasContentDescription(scene.string(R.string.folder_selection_more))))
        assertEquals("$phase: no swipe action", 0, scene.count(hasText(scene.string(R.string.folder_swipe_options))))
        assertEquals("$phase: the row did not move", resting, row(GAMMA_NAME).fetchSemanticsNode().boundsInRoot)
    }

    /** The three dots of the Search row named [name]: the options button whose centre lies in that row. */
    private fun optionsOf(name: String): SemanticsNodeInteraction {
        val rowBounds = row(name).fetchSemanticsNode().boundsInRoot
        val buttons = composeRule.onAllNodes(
            hasContentDescription(scene.string(R.string.cd_folder_options)) and hasClickAction() and
                hasAnyAncestor(hasTestTag(DocumentListTestTags.SearchOverlay))
        )
        val index = buttons.fetchSemanticsNodes().indexOfFirst { it.boundsInRoot.center.y in rowBounds.top..rowBounds.bottom }
        assertTrue("the options button of $name", index >= 0)
        return buttons[index]
    }

    private fun openSheetAction(name: String, label: Int) {
        optionsOf(name).performClick()
        scene.settle()
        composeRule.onNodeWithText(scene.string(label)).performClick()
        scene.settle()
    }

    private fun confirmDelete(name: String) {
        openSheetAction(name, R.string.delete)
        composeRule.onNodeWithText(scene.string(R.string.delete_folder_action)).performClick()
        scene.settle()
    }

    private fun sheetCount(): Int = scene.count(hasText(scene.string(R.string.rename)))

    private fun folderOf(vararg ids: Long): List<Long?> =
        ids.map { id -> scene.library.documents.documents.value.first { it.id == id }.folderId }

    private fun openSearch(query: String) {
        composeRule.onNodeWithContentDescription(scene.string(R.string.folder_search_placeholder)).performClick()
        scene.settle()
        searchField().performTextInput(query)
        scene.settle()
    }

    private fun searchField(): SemanticsNodeInteraction =
        composeRule.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag(DocumentListTestTags.SearchField)))

    private fun createFromSearchField(name: String) {
        openSearch(name)
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.folders_search_create_folder_from_query, name), substring = true)
            .performClick()
        composeRule.mainClock.autoAdvance = false
    }

    /** The same action the Search row sends, for the cases that need the clock held between creations. */
    private fun createByAction(name: String) {
        composeRule.mainClock.autoAdvance = false
        composeRule.runOnUiThread { scene.viewModel.onAction(DocumentsAction.CreateFolderFromSearch(name)) }
    }

    private fun assertOutlinedThenCleared(folderId: Long) {
        val outlinedAt = advanceUntilOutlined(folderId)
        assertTrue("found within 1.5 s ($outlinedAt ms)", outlinedAt <= WAIT_MILLIS)
        val grid = composeRule.onNodeWithTag(FolderHubTestTags.Grid).fetchSemanticsNode().boundsInRoot
        val tile = composeRule.onNodeWithTag(FolderHubTestTags.tile(folderId)).fetchSemanticsNode().boundsInRoot
        assertTrue("the tile is inside the viewport", tile.top >= grid.top && tile.bottom <= grid.bottom)
        assertTrue("the hub scrolled to reach it", hubOffset() > 0f)
        advance(HIGHLIGHT_MILLIS - 2 * FRAME)
        assertEquals("still outlined before 1.2 s", 1, scene.count(outlineOf(folderId)))
        advance(4 * FRAME)
        assertEquals("the outline is gone after 1.2 s", 0, outlines())
        composeRule.mainClock.autoAdvance = true
        scene.settle()
    }

    /** Advances streams and the Compose clock together until [folderId]'s tile is outlined. */
    private fun advanceUntilOutlined(folderId: Long): Long {
        var elapsed = 0L
        while (scene.count(outlineOf(folderId)) == 0) {
            assertTrue("outlined within ${2 * WAIT_MILLIS} ms", elapsed < 2 * WAIT_MILLIS)
            advance(FRAME)
            elapsed += FRAME
        }
        return elapsed
    }

    private fun advance(millis: Long) {
        var left = millis
        while (left > 0) {
            scene.scheduler.advanceTimeBy(FRAME)
            scene.scheduler.runCurrent()
            composeRule.mainClock.advanceTimeBy(FRAME)
            left -= FRAME
        }
    }

    private fun selectPinnedOnly() {
        composeRule.onNodeWithContentDescription(scene.string(R.string.folder_filter_sort), substring = true).performClick()
        scene.settle()
        composeRule.onNodeWithText(scene.string(R.string.folder_show_filter_pinned_only)).performClick()
        scene.settle()
        scene.dismissSheet()
        composeRule.onNodeWithTag(FolderHubTestTags.Status).assertExists()
    }

    private fun outlineOf(folderId: Long) =
        hasTestTag(FolderHubTestTags.Outline) and hasAnyAncestor(hasTestTag(FolderHubTestTags.tile(folderId)))

    private fun outlines(): Int = scene.count(hasTestTag(FolderHubTestTags.Outline))

    private fun hubOffset(): Float =
        composeRule.onNodeWithTag(FolderHubTestTags.Grid).fetchSemanticsNode()
            .config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)!!.value()

    private fun row(name: String): SemanticsNodeInteraction =
        composeRule.onAllNodes(
            hasClickAction() and hasText(name, substring = true) and hasAnyAncestor(hasTestTag(DocumentListTestTags.SearchOverlay))
        ).onFirst()

    private fun resultsList(): SemanticsNodeInteraction =
        composeRule.onNode(hasScrollToIndexAction() and hasAnyAncestor(hasTestTag(DocumentListTestTags.SearchOverlay)))

    private fun rowDescription(name: String): String =
        row(name).fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().joinToString()

    /**
     * The options sheet is open for [name] with its [documents] count: the header lines are siblings of
     * the sheet's Rename action, so the Search row and the hub tile underneath never count.
     */
    private fun assertSheetFor(name: String, documents: Int) {
        val rename = scene.string(R.string.rename)
        val inSheet = hasAnySibling(hasText(rename) or hasAnyDescendant(hasText(rename)))
        assertEquals("the sheet is for $name", 1, scene.count(hasText(name) and inSheet))
        assertEquals("the sheet counts $documents documents", 1,
            scene.count(hasText(scene.plural(R.plurals.folder_document_count, documents)) and inSheet))
    }

    private fun segmentFolders(): SemanticsNodeInteraction = composeRule.onNodeWithTag(DocumentListTestTags.SegmentFolders)

    private fun tile(id: Long): SemanticsNodeInteraction = composeRule.onNodeWithTag(FolderHubTestTags.tile(id))

    private companion object {
        /** Three 16 ms frames: the test clock rounds every advance up to whole frames. */
        const val FRAME = 48L
        const val SLOW_PRESS_EXTRA_MILLIS = 300L
        const val LATE_MILLIS = 600L
        const val WAIT_MILLIS = 1_500L
        const val HIGHLIGHT_MILLIS = 1_200L
        const val ALPHA_NAME = "Synthetic Folder 01"
        const val BETA_NAME = "Synthetic Folder 02"
        const val NEW_A = "Synthetic Folder 20a"
        const val NEW_B = "Synthetic Folder 20b"
        const val NEW_C = "Synthetic Folder 20c"
        const val NEW_A_ID = 31L
        const val NEW_B_ID = 32L

        /** 30 empty folders (names sort the new ones between 20 and 21), 01 pinned, two unfiled documents. */
        val FOLDERS = (1L..30L).map { id ->
            FolderItem(id, "Synthetic Folder %02d".format(id), id, isPinned = id == 1L)
        }
        val DOCUMENTS: List<DocumentItem> = listOf(1L, 2L).map { id ->
            viewModelTestDocument(id = id, thumbnailRef = null)
        }

        /** P3: the query lists folders 01-09; 3 and 4 are in folder 02 (Beta), 5 in folder 03 (Gamma). */
        const val QUERY = "Synthetic Folder 0"
        const val BETA = 2L
        const val GAMMA = 3L
        const val GAMMA_NAME = "Synthetic Folder 03"
        const val GAMMA_DOCUMENT = 5L
        const val RENAMED = "Synthetic Folder 0b"
        val AC_DOCUMENTS: List<DocumentItem> = DOCUMENTS + listOf(3L to BETA, 4L to BETA, 5L to GAMMA).map { (id, folder) ->
            viewModelTestDocument(id = id, thumbnailRef = null, folderId = folder)
        }
    }
}
