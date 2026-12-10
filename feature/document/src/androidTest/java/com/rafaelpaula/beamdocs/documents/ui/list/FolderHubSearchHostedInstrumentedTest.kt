package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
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
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubTestTags
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Search and the hub in the hosted Dokumenty tab ([DocumentsHostedRouteScene]): a folder created
 * from Search is scrolled to by id and outlined for 1.2 s on the test clock, nothing replays (B13);
 * Search's folder rows keep swipe, selection and the options button (B15). Synthetic names only.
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

    @Test
    fun b15SearchRowsKeepSwipeSelectionAndTheOptionsButton() {
        show()
        openSearch("Synthetic")
        row(ALPHA_NAME).performTouchInput { swipeLeft() }
        scene.settle()
        composeRule.onNode(hasText(scene.string(R.string.folder_swipe_options)) and isEnabled() and hasClickAction()).performClick()
        scene.settle()
        assertSheetFor(ALPHA_NAME)
        scene.dismissSheet()

        row(ALPHA_NAME).performTouchInput { longClick() }
        scene.settle()
        assertTrue("the long press selected the row", rowDescription(ALPHA_NAME).contains(scene.string(R.string.cd_document_selected)))
        // Observed, unchanged Search code: the bar is the results list's first item and appears
        // above the row the list keeps in view, so it is reached by scrolling the results up.
        resultsList().performScrollToIndex(0)
        scene.settle()
        composeRule.onNode(selectionBar()).performClick()
        scene.settle()
        composeRule.onNode(selectionOptions() and hasClickAction()).performClick()
        scene.settle()
        assertSheetFor(ALPHA_NAME)
        scene.dismissSheet()

        row(ALPHA_NAME).performTouchInput { longClick() }
        scene.settle()
        resultsList().performScrollToIndex(0)
        scene.settle()
        assertEquals("the selection bar is shown", 1, scene.count(selectionBar()))
        searchField().performTextClearance()
        searchField().performTextInput(BETA_NAME)
        scene.settle()
        assertEquals("a folder no longer listed is no longer selected", 0,
            scene.count(selectionBar()))
    }

    private fun show() {
        scene.start(folders = FOLDERS, documents = DOCUMENTS, folderSearch = true)
    }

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

    /** The selection bar's options action; the closed swipe surfaces share its label but are disabled. */
    private fun selectionOptions() =
        (hasContentDescription(scene.string(R.string.folder_selection_options)) or
            hasText(scene.string(R.string.folder_selection_options))) and isEnabled()

    /** The selection bar's overflow, which holds older_selection_options for one selected folder. */
    private fun selectionBar() = hasContentDescription(scene.string(R.string.folder_selection_more))

    private fun outlines(): Int = scene.count(hasTestTag(FolderHubTestTags.Outline))

    private fun hubOffset(): Float =
        composeRule.onNodeWithTag(FolderHubTestTags.Grid).fetchSemanticsNode()
            .config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)!!.value()

    private fun row(name: String): SemanticsNodeInteraction =
        composeRule.onAllNodes(hasClickAction() and hasText(name, substring = true)).onFirst()

    private fun resultsList(): SemanticsNodeInteraction =
        composeRule.onNode(hasScrollToIndexAction() and hasAnyAncestor(hasTestTag(DocumentListTestTags.SearchOverlay)))

    private fun rowDescription(name: String): String =
        row(name).fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().joinToString()

    private fun assertSheetFor(name: String) {
        composeRule.onNodeWithText(scene.string(R.string.rename)).assertExists()
        assertTrue("$name in the sheet", scene.count(hasText(name)) >= 2)
    }

    private fun segmentFolders(): SemanticsNodeInteraction = composeRule.onNodeWithTag(DocumentListTestTags.SegmentFolders)

    private fun tile(id: Long): SemanticsNodeInteraction = composeRule.onNodeWithTag(FolderHubTestTags.tile(id))

    private companion object {
        /** Three 16 ms frames: the test clock rounds every advance up to whole frames. */
        const val FRAME = 48L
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
    }
}
