package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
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
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListTestTags
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsAction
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
 * The Start header is one bar outside the list: the BeamDocs mark, `Dodaj plik` and the search field never move while the
 * list scrolls, the list viewport starts below the header, the selection count stays visible at
 * any scroll position, and a restored or search-covered list comes back on the same document at
 * the same offset.
 */
@RunWith(AndroidJUnit4::class)
class HomeStartHeaderInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val importLabel: String
        get() = composeRule.activity.getString(R.string.home_add_file)

    private var importEnabled by mutableStateOf(true)
    private var importClicks = 0
    private val actions = mutableListOf<DocumentsAction>()

    private val inHeader = hasAnyAncestor(hasTestTag(DocumentListTestTags.TopBar))
    private val markMatcher = hasText("BeamDocs") and inHeader

    private fun searchField() = composeRule.onNodeWithTag(DocumentListTestTags.HomeSearchField)

    private val onePixel: Float
        get() = 1f / composeRule.activity.resources.displayMetrics.density

    @Test
    fun headerAndActionsStayFixedWhileTheListScrollsBelowThem() {
        composeRule.setContent { StartScene(documents = Documents) }

        val headerAtRest = bounds(composeRule.onNodeWithTag(DocumentListTestTags.TopBar))
        val searchAtRest = bounds(searchField())
        assertListStartsBelowHeader(headerAtRest)

        scrollList(times = 3)

        assertSameBounds("header", headerAtRest, bounds(composeRule.onNodeWithTag(DocumentListTestTags.TopBar)))
        assertSameBounds("search", searchAtRest, bounds(searchField()))
        assertListStartsBelowHeader(headerAtRest)
        // One copy of each action: no pinned overlay and no invisible placeholder beside it.
        composeRule.onAllNodesWithTag(DocumentListTestTags.HomeSearchField).assertCountEquals(1)
        composeRule.onAllNodesWithContentDescription(importLabel).assertCountEquals(1)
    }

    /** AC1 of nav v2 S2: the one heading in the header is the BeamDocs mark; the `Start` title is gone. */
    @Test
    fun theMarkIsTheOneHeadingInTheHeaderAndTheStartTitleIsGone() {
        composeRule.setContent { StartScene(documents = Documents) }

        val headings = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading) and inHeader
        composeRule.onAllNodes(headings, useUnmergedTree = true).assertCountEquals(1)
        composeRule.onNode(headings, useUnmergedTree = true).assert(hasText("BeamDocs"))
        composeRule.onAllNodes(hasText(composeRule.activity.getString(R.string.bottom_nav_home)) and inHeader, useUnmergedTree = true)
            .assertCountEquals(0)
    }

    /**
     * AC2 and AC3 of nav v2 S2: the mark starts at the title inset, selection replaces it with the
     * count at the same place and leaves no mark semantics, and the header keeps one height.
     */
    @Test
    fun theMarkStartsAtTheTitleInsetAndSelectionReplacesItWithoutMovingTheHeader() {
        var selectedIds by mutableStateOf(emptySet<Long>())
        composeRule.setContent { StartScene(documents = Documents, selectedIds = selectedIds) }
        val header = bounds(composeRule.onNodeWithTag(DocumentListTestTags.TopBar))
        val mark = bounds(composeRule.onNode(markMatcher))
        assertTrue("mark starts at ${mark.left}, inside the 20 dp title inset", mark.left >= 20f - onePixel)

        composeRule.runOnIdle { selectedIds = setOf(Documents.first().id) }

        composeRule.onAllNodes(markMatcher, useUnmergedTree = true).assertCountEquals(0)
        val count = bounds(composeRule.onNodeWithText(composeRule.activity.getString(R.string.selection_count, 1)))
        assertEquals("count starts where the mark did", mark.left, count.left, onePixel)
        val inSelection = bounds(composeRule.onNodeWithTag(DocumentListTestTags.TopBar))
        assertEquals("header height", header.height, inSelection.height, onePixel)
    }

    /**
     * AC5 of nav v2 S2: at 200% font scale and 360 dp the mark stays on one line, not ellipsized
     * (read from its text layout: `hasVisualOverflow` lies for wrap-content text), and `Dodaj plik`
     * keeps its 48 dp square in the row.
     */
    @Test
    fun theMarkIsNotEllipsizedAtTwoHundredPercentFontScale() {
        composeRule.setContent { StartScene(documents = Documents, fontScale = 2f) }

        val layouts = mutableListOf<TextLayoutResult>()
        val mark = composeRule.onNode(markMatcher, useUnmergedTree = true).fetchSemanticsNode()
        mark.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
        val layout = layouts.single()
        assertEquals("mark line count", 1, layout.lineCount)
        assertTrue("the mark must not be ellipsized", !layout.isLineEllipsized(0))
        val add = bounds(composeRule.onNodeWithContentDescription(importLabel))
        assertEquals("add file width", 48f, add.width, onePixel)
        assertEquals("add file height", 48f, add.height, onePixel)
    }

    @Test
    fun emptyStartHeaderOffersNeitherSearchNorImport() {
        composeRule.setContent { StartScene(documents = emptyList()) }

        composeRule.onNodeWithTag(DocumentListTestTags.TopBar).assertExists()
        composeRule.onAllNodesWithTag(DocumentListTestTags.HomeSearchField).assertCountEquals(0)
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

    /** AC1: header, then the field, then the bento, then the section heading, then the rows. */
    @Test
    fun startReadsHeaderFieldBentoSectionThenRows() {
        composeRule.setContent { StartScene(documents = Documents, counts = HomeViewCounts(all = Documents.size, unfiled = 2)) }

        val title = bounds(composeRule.onNode(markMatcher))
        val field = bounds(searchField())
        val bento = bounds(composeRule.onNodeWithTag(DocumentListTestTags.HomeBento))
        val heading = bounds(composeRule.onNodeWithText(composeRule.activity.getString(R.string.recent_documents)))
        val firstRow = bounds(composeRule.onAllNodesWithTag(DocumentListTestTags.HomeRecentCard)[0])
        val tops = listOf(title.top, field.top, bento.top, heading.top, firstRow.top)
        assertEquals("top-to-bottom order $tops", tops.sorted(), tops)
        searchField().assertHasClickAction()
        // The field's one label is its visible hint.
        searchField().assert(hasText(composeRule.activity.getString(R.string.home_search_field_hint)))
    }

    /** AC1: in selection the field stays in place but does nothing, and the tiles have no action. */
    @Test
    fun selectionKeepsTheFieldInPlaceDisabledAndTheTilesInert() {
        var selectedIds by mutableStateOf(emptySet<Long>())
        composeRule.setContent {
            StartScene(documents = Documents, selectedIds = selectedIds, counts = HomeViewCounts(all = Documents.size, unfiled = 2))
        }
        val fieldAtRest = bounds(searchField())

        composeRule.runOnIdle { selectedIds = setOf(Documents.first().id) }

        assertSameBounds("field in selection", fieldAtRest, bounds(searchField()))
        searchField().assertIsNotEnabled()
        searchField().performClick()
        composeRule.onNodeWithTag(DocumentListTestTags.SearchOverlay).assertDoesNotExist()
        composeRule.onNodeWithTag(DocumentListTestTags.HomeTileUnfiled).assertHasNoClickAction()
        composeRule.onAllNodesWithContentDescription(importLabel).assertCountEquals(0)
        composeRule.onNodeWithTag(DocumentListTestTags.HomeTileUnfiled).performClick()
        assertTrue("an inert tile sent $actions", actions.none { it is DocumentsAction.OpenDocumentListFilter })
    }

    /** AC1: `Dodaj plik` runs the existing import once, and nothing while acquisition disables it. */
    @Test
    fun addFileRunsTheImportOnceAndNothingWhileDisabled() {
        composeRule.setContent { StartScene(documents = Documents) }

        composeRule.onNodeWithContentDescription(importLabel).performClick()
        composeRule.runOnIdle { assertEquals(1, importClicks) }

        composeRule.runOnIdle { importEnabled = false }
        composeRule.onNodeWithContentDescription(importLabel).assertIsNotEnabled().performClick()
        composeRule.runOnIdle { assertEquals(1, importClicks) }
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

        searchField().performClick()
        composeRule.onNodeWithTag(DocumentListTestTags.SearchOverlay).assertExists()
        // szukaj-b P4: a Back with the keyboard up hides it, the next closes; without a keyboard one
        // Back closes, and a further Back would leave the activity, so Back is pressed only while open.
        repeat(2) {
            if (composeRule.onAllNodesWithTag(DocumentListTestTags.SearchOverlay).fetchSemanticsNodes().isNotEmpty()) {
                composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
                composeRule.waitForIdle()
            }
        }
        composeRule.onNodeWithTag(DocumentListTestTags.SearchOverlay).assertDoesNotExist()

        val returned = offsetInList(anchor.name)
        assertNotNull("anchor ${anchor.name} is not visible after closing search", returned)
        assertEquals("anchor offset after closing search", anchor.offset, returned!!, onePixel)
    }

    @androidx.compose.runtime.Composable
    private fun StartScene(
        documents: List<DocumentUiModel>,
        selectedIds: Set<Long> = emptySet(),
        counts: HomeViewCounts = HomeViewCounts(all = documents.size),
        fontScale: Float = 1f
    ) {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
            ScannerAppTheme {
                Box(modifier = Modifier.size(width = SceneWidth, height = SceneHeight)) {
                    DocumentsScreen(
                        binding = binding(),
                        uiState = DocumentsUiState.Success(
                            documents = documents,
                            homeViewCounts = counts
                        ),
                        selectedIds = selectedIds,
                        overlays = DocumentsOverlayState(isScanning = false, isSaving = false)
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

    private fun listBounds(): Rect = bounds(composeRule.onNodeWithTag(DocumentListTestTags.List))

    private fun offsetInList(name: String): Float? {
        if (composeRule.onAllNodes(card(name), useUnmergedTree = true).fetchSemanticsNodes().size != 1) return null
        return cardTop(name) - listBounds().top
    }

    /** The row of [name]: the card node, which merges its title, so one node per document. */
    private fun card(name: String) = hasTestTag(DocumentListTestTags.HomeRecentCard) and hasAnyDescendant(hasText(name))

    /**
     * The unclipped top of [name]'s card. A clipped bound sits at the list top for a row that is
     * partly scrolled away, and a title's own text node is not a stable measure across recreation
     * (the same card, at the same place, reported its title 12 dp apart before and after restore).
     */
    private fun cardTop(name: String): Float = composeRule.onNode(card(name), useUnmergedTree = true).getUnclippedBoundsInRoot().top.value

    private fun firstFullyVisibleDocument(): Anchor {
        val list = listBounds()
        val anchor = Documents.firstNotNullOfOrNull { document ->
            if (composeRule.onAllNodes(card(document.displayName), useUnmergedTree = true).fetchSemanticsNodes().size != 1) {
                return@firstNotNullOfOrNull null
            }
            val top = cardTop(document.displayName)
            if (top >= list.top - onePixel) Anchor(document.displayName, top - list.top) else null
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
        importAction = DocumentsImportAction(enabled = importEnabled, onClick = { importClicks++ }),
        folderSearch = FolderHubSearchBinding(
            query = "",
            uiState = FolderHubSearchUiState(),
            createdFromSearch = null,
            tabReselectionVersion = 0,
            onQueryChange = {}
        ),
        callbacks = DocumentsListCallbacks(
            onAction = { actions += it },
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
