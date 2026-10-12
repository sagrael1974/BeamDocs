package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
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
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentsReadiness
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsScreen
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsScreenBinding
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentsStartupReveal
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsTopLevelMode
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsUiState
import com.rafaelpaula.beamdocs.documents.ui.list.FolderHubSearchBinding
import com.rafaelpaula.beamdocs.documents.ui.list.HomeViewCounts
import com.rafaelpaula.beamdocs.documents.ui.list.SortOrder
import com.rafaelpaula.beamdocs.documents.ui.list.ThumbnailCallbacks
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchUiState
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * A documents surface under the start-up splash: it reports its result once the database has
 * answered and only a frame after that result was composed, the result replaces loading without a
 * fade, and an empty Start shows its welcome in place. Without the splash it reports nothing.
 *
 * The clock is driven by hand, frame by frame.
 */
class DocumentsStartupRevealInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var uiState by mutableStateOf<DocumentsUiState>(DocumentsUiState.Loading)
    private val reports = mutableListOf<DocumentsReadiness>()
    private val pendingReveal = DocumentsStartupReveal(pending = true, onReadiness = { reports += it })

    @Before
    fun holdTheClock() {
        composeRule.mainClock.autoAdvance = false
    }

    @Test
    fun aResultIsReportedOnlyAFrameAfterItIsComposed() {
        setScene(pendingReveal)
        advanceFrames(FramesToSettle)
        assertEquals("while loading", emptyList<DocumentsReadiness>(), reports)

        uiState = success()
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.onNodeWithTag(DocumentListTestTags.List).assertExists()
        assertEquals("in the result's own frame", emptyList<DocumentsReadiness>(), reports)

        advanceFrames(2)
        assertEquals(Reported, reports)

        advanceFrames(FramesToSettle)
        assertEquals("one report, however often the result is laid out", Reported, reports)
    }

    @Test
    fun theResultReplacesTheSkeletonWithoutAFadeUnderTheSplash() {
        setScene(pendingReveal)
        composeRule.mainClock.advanceTimeBy(HOME_SKELETON_DELAY_MS + FrameMillis)
        skeleton().assertExists()

        uiState = success()
        advanceFrames(2)

        skeleton().assertDoesNotExist()
    }

    @Test
    fun withoutTheSplashTheResultFadesInAndReportsNothing() {
        setScene(DocumentsStartupReveal.None)
        composeRule.mainClock.advanceTimeBy(HOME_SKELETON_DELAY_MS + FrameMillis)

        uiState = success()
        advanceFrames(2)
        skeleton().assertExists()

        advanceFrames(FramesToSettle)
        skeleton().assertDoesNotExist()
        assertEquals(emptyList<DocumentsReadiness>(), reports)
    }

    @Test
    fun anEmptyStartShowsItsWelcomeInPlaceUnderTheSplash() {
        setScene(pendingReveal)
        uiState = DocumentsUiState.Empty
        advanceFrames(2)
        val firstTop = welcomeTitleTop()

        advanceFrames(FramesToSettle)

        assertEquals("the welcome moved after it was first composed", welcomeTitleTop(), firstTop, 0.5f)
        assertEquals(Reported, reports)
    }

    @Test
    fun anErrorIsAResultToo() {
        setScene(pendingReveal)
        uiState = DocumentsUiState.Error(R.string.import_pdf)
        advanceFrames(3)

        assertEquals(Reported, reports)
    }

    @Test
    fun aFolderHubStillLoadingDoesNotReport() {
        setScene(pendingReveal, topLevelMode = DocumentsTopLevelMode.Folders)
        advanceFrames(FramesToSettle)
        assertEquals("folder hub loading", emptyList<DocumentsReadiness>(), reports)

        uiState = DocumentsUiState.Empty
        advanceFrames(3)

        assertEquals(Reported, reports)
    }

    private fun setScene(
        startupReveal: DocumentsStartupReveal,
        topLevelMode: DocumentsTopLevelMode = DocumentsTopLevelMode.Home
    ) {
        composeRule.setContent {
            ScannerAppTheme {
                Box(modifier = Modifier.size(width = 360.dp, height = 640.dp)) {
                    DocumentsScreen(
                        binding = binding(topLevelMode, startupReveal),
                        uiState = uiState,
                        selectedIds = emptySet(),
                        overlays = DocumentsOverlayState(isScanning = false, isSaving = false)
                    )
                }
            }
        }
    }

    private fun advanceFrames(count: Int) = repeat(count) { composeRule.mainClock.advanceTimeByFrame() }

    private fun skeleton() = composeRule.onNodeWithTag(DocumentListTestTags.HomeLoadingSkeleton)

    private fun welcomeTitleTop(): Float =
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.no_documents_title))
            .getUnclippedBoundsInRoot().top.value

    private fun success(): DocumentsUiState = DocumentsUiState.Success(
        documents = Documents,
        homeViewCounts = HomeViewCounts(all = Documents.size)
    )

    private fun binding(
        topLevelMode: DocumentsTopLevelMode,
        startupReveal: DocumentsStartupReveal
    ) = DocumentsScreenBinding(
        topLevelMode = topLevelMode,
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
        onNavigateBack = {},
        startupReveal = startupReveal
    )

    private companion object {
        const val FrameMillis = 16L
        const val FramesToSettle = 30
        val Reported = listOf(DocumentsReadiness.DATA_PLACED, DocumentsReadiness.SETTLED)

        val Documents: List<DocumentUiModel> = (1..3).map { index ->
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
