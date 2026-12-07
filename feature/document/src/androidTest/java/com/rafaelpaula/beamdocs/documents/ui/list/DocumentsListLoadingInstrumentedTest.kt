package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.components.LIST_LOADING_INDICATOR_DELAY_MS
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchUiState
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A document list opened before its first matching read - first seen on the former Ważne tab on
 * A065 (L4 QA, 2026-10-22), here the nested "all documents" list - stays blank, and its spinner shows only once the read outlasts
 * [LIST_LOADING_INDICATOR_DELAY_MS]. A fast read replaces the blank page without a spinner frame.
 *
 * The clock is driven by hand: the delay is not something `waitForIdle` waits for.
 */
@RunWith(AndroidJUnit4::class)
class DocumentsListLoadingInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var uiState by mutableStateOf<DocumentsUiState>(DocumentsUiState.Loading)

    @Before
    fun holdTheClock() {
        composeRule.mainClock.autoAdvance = false
    }

    @Test
    fun spinnerAppearsOnlyOnceTheReadOutlastsTheDelay() {
        setScene()

        // advanceTimeBy rounds up to whole frames; one frame short of the delay stays below it.
        composeRule.mainClock.advanceTimeBy(LIST_LOADING_INDICATOR_DELAY_MS - FrameMillis)
        spinners().assertCountEquals(0)

        composeRule.mainClock.advanceTimeBy(2 * FrameMillis)
        spinners().assertCountEquals(1)
    }

    @Test
    fun fastResultReplacesTheBlankPageWithoutASpinner() {
        setScene()
        composeRule.mainClock.advanceTimeBy(LIST_LOADING_INDICATOR_DELAY_MS - FrameMillis)

        uiState = DocumentsUiState.Success(documents = ListDocuments)
        repeat(FramesToSettle) {
            composeRule.mainClock.advanceTimeByFrame()
            spinners().assertCountEquals(0)
        }
        composeRule.onNodeWithTag(DocumentListTestTags.List).assertExists()
    }

    private fun setScene() {
        composeRule.setContent { ListScene() }
    }

    @Composable
    private fun ListScene() {
        ScannerAppTheme {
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

    private fun spinners() =
        composeRule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))

    private fun binding() = DocumentsScreenBinding(
        topLevelMode = DocumentsTopLevelMode.Home,
        forceDocumentList = true,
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

    private companion object {
        const val FrameMillis = 16L
        const val FramesToSettle = 30
        val SceneWidth: Dp = 360.dp
        val SceneHeight: Dp = 640.dp

        val ListDocuments: List<DocumentUiModel> = (1..2).map { index ->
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
                folderId = null,
                isFavorite = true
            )
        }
    }
}
