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
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchUiState
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * LIST_ENTRY_MOTION_PLAN.md L2: a new page arrives with its rows at rest, a change on the page on
 * screen still moves its rows, and coming back from Detail keeps the page's scroll position.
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

        // The same rows in another order are another page: a re-sort must not slide them.
        scene = Scene(filters(SortOrder.NAME_ASC), documents(6 downTo 1))
        composeRule.mainClock.advanceTimeByFrame()
        val firstFrame = cardTops(1..6)
        composeRule.mainClock.advanceTimeBy(SETTLE_MILLIS)
        val settled = cardTops(1..6)

        assertEquals(settled.keys, firstFrame.keys)
        settled.forEach { (id, top) ->
            assertTrue("row $id moved from ${firstFrame[id]} to $top", abs(top - firstFrame.getValue(id)) <= 0.5f)
        }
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
        assertEquals(before, after)
    }

    @Composable
    private fun ListScene() {
        ScannerAppTheme {
            Box(modifier = Modifier.size(width = 360.dp, height = 640.dp)) {
                val current = scene
                DocumentsScreen(
                    binding = binding(current.filters),
                    uiState = DocumentsUiState.Success(documents = current.documents),
                    selectedIds = emptySet(),
                    overlays = DocumentsOverlayState(isScanning = false, isSaving = false)
                )
            }
        }
    }

    /**
     * The top of every listed card that shows whole on screen, by document id. A card cut by the
     * list's edge, or kept composed past it, reports clipped bounds and is left out.
     */
    private fun cardTops(ids: IntProgression): Map<Long, Float> =
        ids.mapNotNull { index ->
            val id = index.toLong()
            composeRule.onAllNodesWithTag(DocumentListTestTags.card(id))
                .fetchSemanticsNodes()
                .firstOrNull { node -> abs(node.boundsInRoot.height - node.size.height) < 1f }
                ?.let { node -> id to node.boundsInRoot.top }
        }.toMap()

    private data class Scene(val filters: DocumentsFilterBinding, val documents: List<DocumentUiModel>)

    private fun filters(sortOrder: SortOrder) = DocumentsFilterBinding(
        searchQuery = "",
        documentListFilter = null,
        currentFilter = FolderFilter.Folder(FOLDER_ID, "Synthetic folder"),
        categoryFilter = null,
        quickFilter = null,
        sortOrder = sortOrder
    )

    private fun binding(filters: DocumentsFilterBinding) = DocumentsScreenBinding(
        topLevelMode = DocumentsTopLevelMode.Folders,
        forceDocumentList = false,
        sortOrder = filters.sortOrder,
        folders = emptyList(),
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

        /** Longer than any list placement or fade animation. */
        const val SETTLE_MILLIS = 2_000L
    }
}
