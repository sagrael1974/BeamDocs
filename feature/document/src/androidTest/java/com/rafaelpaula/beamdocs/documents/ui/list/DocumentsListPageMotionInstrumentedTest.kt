package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchUiState
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * LIST_ENTRY_MOTION_PLAN.md L2: a new page arrives with its rows at rest, a change on the page on
 * screen still moves its rows, and coming back from Detail keeps the page's scroll position.
 * L3: a new page crossfades from the outgoing page's own frame, and a frame of the incoming page
 * that arrives during the crossfade waits for its end.
 */
@RunWith(AndroidJUnit4::class)
class DocumentsListPageMotionInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var scene by mutableStateOf(Scene(filters(SortOrder.DATE_DESC), documents(1..6)))

    @Test
    fun aNewPageArrivesWithItsRowsAtRest() {
        composeRule.setContent { ListScene() }
        composeRule.waitForIdle()
        composeRule.mainClock.autoAdvance = false

        // The same rows in another order are another page: a re-sort must not slide them. During
        // the crossfade the outgoing page shows the same cards too, at the old order's places.
        scene = Scene(filters(SortOrder.NAME_ASC), documents(6 downTo 1))
        composeRule.mainClock.advanceTimeByFrame()
        val firstFrame = allCardTops(1..6)
        composeRule.mainClock.advanceTimeBy(SETTLE_MILLIS)
        val settled = cardTops(1..6)

        assertTrue("no card showed whole once the list settled", settled.isNotEmpty())
        assertTrue("first frame showed ${firstFrame.keys}, settled ${settled.keys}", firstFrame.keys.containsAll(settled.keys))
        settled.forEach { (id, top) ->
            val tops = firstFrame.getValue(id)
            assertTrue("row $id settled at $top, first frame had it at $tops", tops.any { abs(it - top) <= 0.5f })
        }
    }

    @Test
    fun aFolderChangeCrossfadesFromTheOutgoingPagesOwnFrame() {
        composeRule.setContent { ListScene() }
        composeRule.waitForIdle()
        composeRule.mainClock.autoAdvance = false

        // The live result is the second folder's only; the first folder's cards can come from its
        // own frame alone.
        scene = Scene(filters(SortOrder.DATE_DESC, OTHER_FOLDER), documents(7..9))
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeBy(MID_CROSSFADE_MILLIS)
        assertTrue("the outgoing folder left at once", hasCard(1))
        assertTrue("the incoming folder is not fading in", hasCard(7))

        composeRule.mainClock.advanceTimeBy(SETTLE_MILLIS)
        assertFalse("the outgoing folder stayed", hasCard(1))
        assertTrue(hasCard(7))
    }

    @Test
    fun theHubAndAFolderCrossfadeBothWays() {
        // A folder only the hub lists: the open folder's title is its own name, not this one.
        scene = Scene(hubFilters(), documents(1..6), listOf(FolderItem(HUB_FOLDER_ID, HUB_FOLDER_NAME, createdAt = 0L)))
        composeRule.setContent { ListScene() }
        composeRule.waitForIdle()
        assertTrue("the hub does not list its folder", hasText(HUB_FOLDER_NAME))
        composeRule.mainClock.autoAdvance = false

        scene = scene.copy(filters = filters(SortOrder.DATE_DESC))
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeBy(MID_CROSSFADE_MILLIS)
        assertTrue("the hub left at once", hasText(HUB_FOLDER_NAME))
        assertTrue("the folder is not fading in", hasCard(1))
        composeRule.mainClock.advanceTimeBy(SETTLE_MILLIS)
        assertFalse("the hub stayed under the folder", hasText(HUB_FOLDER_NAME))

        scene = scene.copy(filters = hubFilters())
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeBy(MID_CROSSFADE_MILLIS)
        assertTrue("the folder left at once", hasCard(1))
        assertTrue("the hub is not fading in", hasText(HUB_FOLDER_NAME))
    }

    @Test
    fun aFrameOfTheIncomingPageDuringTheCrossfadeWaitsForItsEnd() {
        // S3-B3c: the folder's hero and heading stand above the rows; a taller scene keeps the
        // fourth row on screen, where its arrival is visible.
        composeRule.setContent { ListScene(height = TALL_SCENE_HEIGHT) }
        composeRule.waitForIdle()
        composeRule.mainClock.autoAdvance = false

        scene = Scene(filters(SortOrder.DATE_DESC, OTHER_FOLDER), documents(7..9))
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeBy(MID_CROSSFADE_MILLIS)
        scene = scene.copy(documents = documents(7..10))
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeBy(MID_CROSSFADE_MILLIS)
        assertFalse("a row arrived during the crossfade", hasCard(10))

        composeRule.mainClock.advanceTimeBy(SETTLE_MILLIS)
        assertTrue("the held frame was never applied", hasCard(10))
    }

    @Test
    fun aChangeOnThePageOnScreenStillMovesItsRows() {
        composeRule.setContent { ListScene() }
        composeRule.waitForIdle()
        val before = cardTops(2..2).getValue(2)
        composeRule.mainClock.autoAdvance = false

        scene = scene.copy(documents = documents(2..6))
        composeRule.mainClock.advanceTimeByFrame()
        val firstFrame = cardTops(2..2).getValue(2)
        composeRule.mainClock.advanceTimeBy(SETTLE_MILLIS)
        val settled = cardTops(2..2).getValue(2)

        assertTrue("row 2 settled at $settled, expected above $before", settled < before - 1f)
        assertTrue("row 2 jumped to $firstFrame instead of sliding from $before", firstFrame > settled + 1f)
    }

    @Test
    fun comingBackFromDetailKeepsTheFirstVisibleRowAndItsOffset() {
        scene = scene.copy(documents = documents(1..30))
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent { ListScene() }
        composeRule.onNodeWithTag(DocumentListTestTags.List).performScrollToIndex(12)
        composeRule.onNodeWithTag(DocumentListTestTags.List).performTouchInput {
            swipeUp(startY = centerY, endY = centerY - 40f)
        }
        composeRule.waitForIdle()
        val before = cardTops(1..30)

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()
        val after = cardTops(1..30)

        assertTrue("expected a scrolled list, saw rows ${before.keys}", 1L !in before.keys)
        assertTrue("expected at least 3 whole cards, saw ${before.keys}", before.size >= 3)
        assertEquals(before, after)
    }

    @Composable
    private fun ListScene(height: Dp = 640.dp) {
        ScannerAppTheme {
            Box(modifier = Modifier.size(width = 360.dp, height = height)) {
                val current = scene
                DocumentsScreen(
                    binding = binding(current.filters, current.folders),
                    uiState = DocumentsUiState.Success(documents = current.documents),
                    selectedIds = emptySet(),
                    overlays = DocumentsOverlayState(isScanning = false, isSaving = false)
                )
            }
        }
    }

    /**
     * The top of every listed card that shows whole on screen, by document id. A card cut by the
     * list's edge, or kept composed past it, reports clipped bounds and is left out. A card the
     * list composed ahead (prefetch) but has not placed keeps its full bounds: it is left out too.
     */
    private fun cardTops(ids: IntProgression): Map<Long, Float> =
        ids.mapNotNull { index ->
            val id = index.toLong()
            composeRule.onAllNodesWithTag(DocumentListTestTags.card(id))
                .fetchSemanticsNodes()
                .firstOrNull { node -> node.layoutInfo.isPlaced && abs(node.boundsInRoot.height - node.size.height) < 1f }
                ?.let { node -> id to node.boundsInRoot.top }
        }.toMap()

    /** Every top a card shows whole at, by document id: a crossfade can show one card twice. */
    private fun allCardTops(ids: IntProgression): Map<Long, List<Float>> =
        ids.associate { index ->
            val id = index.toLong()
            id to composeRule.onAllNodesWithTag(DocumentListTestTags.card(id))
                .fetchSemanticsNodes()
                .filter { node -> node.layoutInfo.isPlaced && abs(node.boundsInRoot.height - node.size.height) < 1f }
                .map { node -> node.boundsInRoot.top }
        }.filterValues { it.isNotEmpty() }

    private fun hasCard(index: Int): Boolean =
        composeRule.onAllNodesWithTag(DocumentListTestTags.card(index.toLong())).fetchSemanticsNodes().isNotEmpty()

    private fun hasText(text: String): Boolean =
        composeRule.onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private data class Scene(
        val filters: DocumentsFilterBinding,
        val documents: List<DocumentUiModel>,
        val folders: List<FolderItem> = emptyList()
    )

    private fun filters(
        sortOrder: SortOrder,
        folder: FolderFilter = FolderFilter.Folder(FOLDER_ID, "Synthetic folder")
    ) = DocumentsFilterBinding(
        searchQuery = "",
        documentListFilter = null,
        currentFilter = folder,
        categoryFilter = null,
        quickFilter = null,
        sortOrder = sortOrder
    )

    private fun hubFilters() = filters(SortOrder.DATE_DESC, FolderFilter.All)

    private fun binding(filters: DocumentsFilterBinding, folders: List<FolderItem>) = DocumentsScreenBinding(
        topLevelMode = DocumentsTopLevelMode.Folders,
        forceDocumentList = false,
        sortOrder = filters.sortOrder,
        folders = folders,
        filters = filters,
        importAction = DocumentsImportAction(enabled = true, onClick = {}),
        folderSearch = FolderHubSearchBinding(
            query = "",
            uiState = FolderHubSearchUiState(),
            createdFromSearch = null,
            tabReselectionVersion = 0,
            onQueryChange = {}
        ),
        callbacks = DocumentsListCallbacks(
            onAction = {},
            onDocumentPressStart = {},
            thumbnails = ThumbnailCallbacks(),
            onDocumentMenuExpandedChange = {}
        ),
        canNavigateBackFromDocumentList = false,
        onNavigateBack = {}
    )

    private fun documents(ids: IntProgression): List<DocumentUiModel> = ids.map { index ->
        DocumentUiModel(
            id = index.toLong(),
            fileName = "document-$index.pdf",
            displayName = "Synthetic document $index",
            formattedDate = "1. Jan 2026",
            pageCount = 1,
            thumbnailUri = null,
            fileUri = "file:///document-$index.pdf",
            formattedSize = "1 MB",
            ocrStatus = OcrStatus.DONE,
            extractedText = null,
            folderId = FOLDER_ID
        )
    }

    private companion object {
        const val FOLDER_ID = 10L
        val OTHER_FOLDER = FolderFilter.Folder(11L, "Second synthetic folder")
        const val HUB_FOLDER_ID = 12L
        const val HUB_FOLDER_NAME = "Synthetic hub folder"

        /** Inside the incoming page's 220 ms fade and the outgoing page's 120 ms one. */
        const val MID_CROSSFADE_MILLIS = 60L

        val TALL_SCENE_HEIGHT = 880.dp

        /** Longer than any list placement or fade animation. */
        const val SETTLE_MILLIS = 2_000L
    }
}
