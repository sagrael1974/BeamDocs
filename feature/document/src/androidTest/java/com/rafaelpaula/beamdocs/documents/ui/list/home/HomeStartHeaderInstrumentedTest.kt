package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListTestTags
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsFilterBinding
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsImportAction
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsListCallbacks
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsOverlayState
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsScreen
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsScreenBinding
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsTopLevelMode
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsUiState
import com.rafaelpaula.beamdocs.documents.ui.list.FolderHubSearchBinding
import com.rafaelpaula.beamdocs.documents.ui.list.HomeViewCounts
import com.rafaelpaula.beamdocs.documents.ui.list.SortOrder
import com.rafaelpaula.beamdocs.documents.ui.list.ThumbnailCallbacks
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchUiState
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The Start header is one bar outside the list: the wordmark and its actions never move while the
 * list scrolls, the list viewport starts below the header, the selection count stays visible at
 * any scroll position, and a restored or search-covered list comes back on the same document at
 * the same offset.
 */
@RunWith(AndroidJUnit4::class)
class HomeStartHeaderInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val searchLabel: String
        get() = composeRule.activity.getString(R.string.search_documents_pro)

    private val importLabel: String
        get() = composeRule.activity.getString(R.string.import_pdf)

    private val onePixel: Float
        get() = 1f / composeRule.activity.resources.displayMetrics.density

    @Test
    fun headerAndActionsStayFixedWhileTheListScrollsBelowThem() {
        composeRule.setContent { StartScene(documents = Documents) }

        val headerAtRest = bounds(composeRule.onNodeWithTag(DocumentListTestTags.TopBar))
        val searchAtRest = bounds(composeRule.onNodeWithContentDescription(searchLabel))
        assertListStartsBelowHeader(headerAtRest)

        scrollList(times = 3)

        assertSameBounds("header", headerAtRest, bounds(composeRule.onNodeWithTag(DocumentListTestTags.TopBar)))
        assertSameBounds("search", searchAtRest, bounds(composeRule.onNodeWithContentDescription(searchLabel)))
        assertListStartsBelowHeader(headerAtRest)
        // One copy of each action: no pinned overlay and no invisible placeholder beside it.
        composeRule.onAllNodesWithContentDescription(searchLabel).assertCountEquals(1)
        composeRule.onAllNodesWithContentDescription(importLabel).assertCountEquals(1)
    }

    @Test
    fun emptyStartHeaderOffersNeitherSearchNorImport() {
        composeRule.setContent { StartScene(documents = emptyList()) }

        composeRule.onNodeWithTag(DocumentListTestTags.TopBar).assertExists()
        composeRule.onAllNodesWithContentDescription(searchLabel).assertCountEquals(0)
        composeRule.onAllNodesWithContentDescription(importLabel).assertCountEquals(0)
    }

    @Test
    fun selectionCountAndClearStayInTheHeaderAfterScrolling() {
        var selectedIds by mutableStateOf(emptySet<Long>())
        composeRule.setContent { StartScene(documents = Documents, selectedIds = selectedIds) }
        scrollList(times = 3)
        val header = bounds(composeRule.onNodeWithTag(DocumentListTestTags.TopBar))

        composeRule.runOnIdle { selectedIds = setOf(Documents.last().id) }

        val count = composeRule.activity.getString(R.string.selection_count, 1)
        assertInside("selection count", bounds(composeRule.onNodeWithText(count)), header)
        val clear = composeRule.activity.getString(R.string.cd_clear_selection)
        assertInside("clear selection", bounds(composeRule.onNodeWithContentDescription(clear)), header)
    }

    @Test
    fun restoredListReturnsToTheSameDocumentAtTheSameOffset() {
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent { StartScene(documents = Documents) }
        scrollList(times = 1)
        val anchor = firstFullyVisibleDocument()

        restorationTester.emulateSavedInstanceStateRestore()

        val restored = offsetInList(anchor.name)
        assertNotNull("anchor ${anchor.name} is not visible after restore", restored)
        assertEquals("anchor offset after restore", anchor.offset, restored!!, onePixel)
    }

    @Test
    fun restoreWithoutTheAnchorDocumentStillShowsTheList() {
        val restorationTester = StateRestorationTester(composeRule)
        var documents by mutableStateOf(Documents)
        restorationTester.setContent { StartScene(documents = documents) }
        scrollList(times = 1)
        val anchor = firstFullyVisibleDocument()

        composeRule.runOnIdle { documents = Documents.filterNot { it.displayName == anchor.name } }
        restorationTester.emulateSavedInstanceStateRestore()

        composeRule.onAllNodesWithText(anchor.name).assertCountEquals(0)
        assertTrue(
            "no document is visible after restoring without the anchor",
            documents.any { offsetInList(it.displayName) != null }
        )
        assertListStartsBelowHeader(bounds(composeRule.onNodeWithTag(DocumentListTestTags.TopBar)))
    }

    @Test
    fun closingSearchReturnsToTheSameDocumentAtTheSameOffset() {
        composeRule.setContent { StartScene(documents = Documents) }
        scrollList(times = 1)
        val anchor = firstFullyVisibleDocument()

        composeRule.onNodeWithContentDescription(searchLabel).performClick()
        composeRule.onNodeWithTag(DocumentListTestTags.SearchOverlay).assertExists()
        // The first Back only releases the field's focus; the second closes the search.
        repeat(2) {
            composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithTag(DocumentListTestTags.SearchOverlay).assertDoesNotExist()

        val returned = offsetInList(anchor.name)
        assertNotNull("anchor ${anchor.name} is not visible after closing search", returned)
        assertEquals("anchor offset after closing search", anchor.offset, returned!!, onePixel)
    }

    @androidx.compose.runtime.Composable
    private fun StartScene(
        documents: List<DocumentUiModel>,
        selectedIds: Set<Long> = emptySet()
    ) {
        ScannerAppTheme {
            Box(modifier = Modifier.size(width = SceneWidth, height = SceneHeight)) {
                DocumentsScreen(
                    binding = binding(),
                    uiState = DocumentsUiState.Success(
                        documents = documents,
                        homeViewCounts = HomeViewCounts(all = documents.size)
                    ),
                    selectedIds = selectedIds,
                    overlays = DocumentsOverlayState(isScanning = false, isSaving = false)
                )
            }
        }
    }

    private fun scrollList(times: Int) {
        repeat(times) {
            composeRule.onNodeWithTag(DocumentListTestTags.List).performTouchInput { swipeUp() }
            composeRule.waitForIdle()
        }
    }

    private fun listBounds(): Rect = bounds(composeRule.onNodeWithTag(DocumentListTestTags.List))

    private fun offsetInList(name: String): Float? {
        val node = composeRule.onAllNodesWithText(name).fetchSemanticsNodes().singleOrNull() ?: return null
        return node.boundsInRoot.top / composeRule.density.density - listBounds().top
    }

    private fun firstFullyVisibleDocument(): Anchor {
        val list = listBounds()
        val anchor = Documents.firstNotNullOfOrNull { document ->
            val node = composeRule.onAllNodesWithText(document.displayName).fetchSemanticsNodes()
                .singleOrNull() ?: return@firstNotNullOfOrNull null
            val top = node.boundsInRoot.top / composeRule.density.density
            if (top >= list.top) Anchor(document.displayName, top - list.top) else null
        }
        assertNotNull("no fully visible document to anchor on", anchor)
        return anchor!!
    }

    private fun assertListStartsBelowHeader(header: Rect) {
        val list = listBounds()
        assertTrue("list top ${list.top} is above header bottom ${header.bottom}", list.top >= header.bottom - onePixel)
    }

    private fun assertSameBounds(label: String, expected: Rect, actual: Rect) {
        assertTrue(
            "$label moved from $expected to $actual",
            abs(expected.top - actual.top) <= onePixel && abs(expected.left - actual.left) <= onePixel
        )
    }

    private fun assertInside(label: String, inner: Rect, outer: Rect) {
        assertTrue(
            "$label $inner is outside the header $outer",
            inner.top >= outer.top - onePixel && inner.bottom <= outer.bottom + onePixel
        )
    }

    private fun bounds(node: androidx.compose.ui.test.SemanticsNodeInteraction): Rect =
        node.getUnclippedBoundsInRoot().let { Rect(it.left.value, it.top.value, it.right.value, it.bottom.value) }

    private fun binding() = DocumentsScreenBinding(
        topLevelMode = DocumentsTopLevelMode.Home,
        forceDocumentList = false,
        sortOrder = SortOrder.DATE_DESC,
        folders = emptyList(),
        filters = DocumentsFilterBinding(
            searchQuery = "",
            documentListFilter = null,
            currentFilter = FolderFilter.All,
            categoryFilter = null,
            quickFilter = null,
            sortOrder = SortOrder.DATE_DESC
        ),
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

    private data class Anchor(val name: String, val offset: Float)

    private companion object {
        val SceneWidth: Dp = 360.dp
        val SceneHeight: Dp = 420.dp

        val Documents: List<DocumentUiModel> = (1..6).map { index ->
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
                folderName = null,
                folderId = null
            )
        }
    }
}
