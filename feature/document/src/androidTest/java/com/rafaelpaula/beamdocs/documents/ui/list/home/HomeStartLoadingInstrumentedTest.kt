package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * Start before its first read: blank, then a static skeleton once the read takes longer than
 * [HOME_SKELETON_DELAY_MS], then the result. The header, its height, the top of the list and the
 * first row never move between the three, no spinner or text stands in for the result, and the header actions
 * arrive with the result - never before an empty one.
 *
 * The clock is driven by hand: a skeleton delay is not something `waitForIdle` waits for.
 */
@RunWith(Parameterized::class)
class HomeStartLoadingInstrumentedTest(private val fontScale: Float) {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var uiState by mutableStateOf<DocumentsUiState>(DocumentsUiState.Loading)

    private val onePixel: Float
        get() = 1f / composeRule.activity.resources.displayMetrics.density

    private val case: String get() = "${fontScale}x"

    @Before
    fun holdTheClock() {
        composeRule.mainClock.autoAdvance = false
    }

    @Test
    fun skeletonAppearsOnlyOnceTheReadOutlastsTheDelay() {
        setScene()

        // advanceTimeBy rounds up to whole frames; one frame short of the delay stays below it.
        composeRule.mainClock.advanceTimeBy(HOME_SKELETON_DELAY_MS - FrameMillis)
        skeleton().assertDoesNotExist()

        composeRule.mainClock.advanceTimeBy(2 * FrameMillis)
        skeleton().assertExists()
    }

    @Test
    fun fastResultReplacesTheBlankPageWithoutASkeleton() {
        setScene()
        composeRule.mainClock.advanceTimeBy(HOME_SKELETON_DELAY_MS - FrameMillis)

        uiState = success()
        repeat(FramesToSettle) {
            composeRule.mainClock.advanceTimeByFrame()
            skeleton().assertDoesNotExist()
        }
        composeRule.onNodeWithTag(DocumentListTestTags.List).assertExists()
    }

    @Test
    fun skeletonCarriesNoTextAndStartShowsNoSpinner() {
        setScene()
        composeRule.mainClock.advanceTimeBy(HOME_SKELETON_DELAY_MS + FrameMillis)
        skeleton().assertExists()

        // Below the header nothing reads: no names, counts, folders or section titles.
        composeRule.onAllNodes(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.Text) and
                !hasAnyAncestor(hasTestTag(DocumentListTestTags.TopBar))
        ).assertCountEquals(0)
        composeRule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
            .assertCountEquals(0)
    }

    @Test
    fun headerAndListTopStayPutFromBlankThroughSkeletonToResult() {
        setScene()
        composeRule.mainClock.advanceTimeByFrame()
        val blankHeader = bounds(composeRule.onNodeWithTag(DocumentListTestTags.TopBar))
        val blankTitle = startTitle()

        composeRule.mainClock.advanceTimeBy(HOME_SKELETON_DELAY_MS + FrameMillis)
        val skeletonHeader = bounds(composeRule.onNodeWithTag(DocumentListTestTags.TopBar))
        val skeletonTop = bounds(skeleton()).top
        val skeletonRowTop = bounds(composeRule.onAllNodesWithTag(DocumentListTestTags.HomeLoadingSkeletonRow)[0]).top

        uiState = success()
        composeRule.mainClock.advanceTimeBy(SettleMillis)
        val resultTitle = startTitle()
        val listTop = bounds(composeRule.onNodeWithTag(DocumentListTestTags.List)).top
        val cardTop = bounds(composeRule.onAllNodesWithTag(DocumentListTestTags.HomeRecentCard)[0]).top

        assertSameHeader("skeleton", blankHeader, skeletonHeader)
        // The one exception (BeamDocs_UI_System.md -> Start loading, slice 2.2): a result with
        // documents brings the search field and the bento, which push the list down; the title stays.
        assertTrue(
            "$case: title moved from $blankTitle to $resultTitle",
            abs(blankTitle.left - resultTitle.left) <= onePixel && abs(blankTitle.top - resultTitle.top) <= onePixel
        )
        assertTrue("$case: skeleton top $skeletonTop, list top $listTop", listTop >= skeletonTop - onePixel)
        assertTrue("$case: first skeleton row $skeletonRowTop, first card $cardTop", cardTop >= skeletonRowTop - onePixel)
    }

    private fun startTitle(): Rect =
        bounds(composeRule.onNode(hasText("BeamDocs") and hasAnyAncestor(hasTestTag(DocumentListTestTags.TopBar))))

    @Test
    fun emptyResultNeverShowsTheHeaderActions() {
        setScene()
        repeat(FramesToSettle) {
            composeRule.mainClock.advanceTimeByFrame()
            assertNoHeaderActions("loading")
        }

        uiState = DocumentsUiState.Empty()
        repeat(FramesToSettle) {
            composeRule.mainClock.advanceTimeByFrame()
            assertNoHeaderActions("empty")
        }
    }

    @Test
    fun headerActionsArriveWithTheResult() {
        setScene()
        composeRule.mainClock.advanceTimeBy(HOME_SKELETON_DELAY_MS + FrameMillis)
        assertNoHeaderActions("skeleton")

        uiState = success()
        composeRule.mainClock.advanceTimeByFrame()

        headerSearchField().assertCountEquals(1)
        headerActions(R.string.home_add_file).assertCountEquals(1)
    }

    private fun setScene() {
        composeRule.setContent { StartScene() }
    }

    @Composable
    private fun StartScene() {
        ScannerAppTheme {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                Box(modifier = Modifier.size(width = SceneWidth, height = SceneHeight)) {
                    DocumentsScreen(
                        binding = binding(),
                        uiState = uiState,
                        selectedIds = emptySet(),
                        overlays = DocumentsOverlayState(isScanning = false, isSaving = false)
                    )
                }
            }
        }
    }

    private fun skeleton(): SemanticsNodeInteraction =
        composeRule.onNodeWithTag(DocumentListTestTags.HomeLoadingSkeleton)

    private fun headerActions(labelRes: Int) = composeRule.onAllNodes(
        hasContentDescription(composeRule.activity.getString(labelRes)) and
            hasAnyAncestor(hasTestTag(DocumentListTestTags.TopBar))
    )

    private fun headerSearchField() = composeRule.onAllNodes(
        hasTestTag(DocumentListTestTags.HomeSearchField) and hasAnyAncestor(hasTestTag(DocumentListTestTags.TopBar))
    )

    private fun assertNoHeaderActions(phase: String) {
        val search = headerSearchField().fetchSemanticsNodes().size
        val import = headerActions(R.string.home_add_file).fetchSemanticsNodes().size
        assertTrue("$case $phase: search $search, import $import", search == 0 && import == 0)
    }

    private fun assertSameHeader(phase: String, expected: Rect, actual: Rect) {
        assertTrue(
            "$case: header moved in the $phase from $expected to $actual",
            abs(expected.left - actual.left) <= onePixel &&
                abs(expected.top - actual.top) <= onePixel &&
                abs(expected.height - actual.height) <= onePixel
        )
    }

    private fun bounds(node: SemanticsNodeInteraction): Rect =
        node.getUnclippedBoundsInRoot().let { Rect(it.left.value, it.top.value, it.right.value, it.bottom.value) }

    private fun success(): DocumentsUiState = DocumentsUiState.Success(
        documents = Documents,
        homeViewCounts = HomeViewCounts(all = Documents.size)
    )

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

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "fontScale={0}")
        fun fontScales(): List<Array<Any>> = listOf(arrayOf(1f), arrayOf(1.5f), arrayOf(2f))

        private const val FrameMillis = 16L
        private const val FramesToSettle = 30
        private const val SettleMillis = 1_000L
        private val SceneWidth: Dp = 360.dp
        private val SceneHeight: Dp = 640.dp

        private val Documents: List<DocumentUiModel> = (1..3).map { index ->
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
