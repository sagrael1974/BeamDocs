package com.rafaelpaula.beamdocs.documents.ui.list.home

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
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
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardMetrics
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.documentRowTextStart
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Saved documents are rows on the page background (fixed shell stage 5, variant B): the rows of one
 * group touch, and the only thing between them is a hairline that starts at the text column and
 * leaves the thumbnail column clear. Checked in both themes, since the line colour differs.
 */
@RunWith(AndroidJUnit4::class)
class DocumentRowSeparatorInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun rowsOfOneGroupTouchAndAHairlineStartsAtTheTextColumnInLightTheme() {
        assertRowsAndSeparator(ThemeMode.LIGHT)
    }

    @Test
    fun rowsOfOneGroupTouchAndAHairlineStartsAtTheTextColumnInDarkTheme() {
        assertRowsAndSeparator(ThemeMode.DARK)
    }

    private fun assertRowsAndSeparator(theme: ThemeMode) {
        composeRule.setContent { StartScene(theme) }
        val density = composeRule.density.density
        val rows = composeRule.onAllNodesWithTag(DocumentListTestTags.HomeRecentCard)
            .fetchSemanticsNodes()
            .map { it.boundsInRoot }
            .sortedBy { it.top }
        assertTrue("expected at least two rows, got ${rows.size}", rows.size >= 2)

        val first = rows[0]
        val second = rows[1]
        // Rows touch: no card gap. The previous card rhythm left 12 dp here.
        assertTrue(
            "rows are ${(second.top - first.bottom) / density} dp apart",
            abs(second.top - first.bottom) <= 1f
        )

        val image = composeRule.onRoot().captureToImage().asAndroidBitmap()
        val textStart = second.left + documentRowTextStart(DocumentCardMetrics().stableThumbnailSize).value * density
        // The hairline is the top of the second row, 0.5 dp: sample a few pixel rows from its top.
        val bandTop = second.top.toInt()
        val lineX = (textStart + 24.dp.value * density).toInt()
        val clearX = (second.left + BeamUi.space12.value * density + 8.dp.value * density).toInt()
        // The row's own start padding, left of the thumbnail: page background at the line's height.
        val background = image.getPixel((second.left + 4 * density).toInt(), bandTop + 1)
        val lineContrast = maxDistance(image, lineX, bandTop, background)
        val clearContrast = maxDistance(image, clearX, bandTop, background)
        assertTrue("no separator at the text column (contrast $lineContrast)", lineContrast >= 12)
        assertTrue("a separator reaches the thumbnail column (contrast $clearContrast)", clearContrast < 6)
    }

    /** The largest channel distance from [background] in the three pixel rows from [top]. */
    private fun maxDistance(image: Bitmap, x: Int, top: Int, background: Int): Int =
        (top - 1..top + 2).filter { it in 0 until image.height }.maxOf { y ->
            val pixel = image.getPixel(x, y)
            maxOf(
                abs(android.graphics.Color.red(pixel) - android.graphics.Color.red(background)),
                abs(android.graphics.Color.green(pixel) - android.graphics.Color.green(background)),
                abs(android.graphics.Color.blue(pixel) - android.graphics.Color.blue(background))
            )
        }

    @Composable
    private fun StartScene(theme: ThemeMode) {
        ScannerAppTheme(themeMode = theme) {
            Box(modifier = Modifier.size(width = 360.dp, height = 640.dp)) {
                DocumentsScreen(
                    binding = binding(),
                    uiState = DocumentsUiState.Success(
                        documents = Documents,
                        homeViewCounts = HomeViewCounts(all = Documents.size)
                    ),
                    selectedIds = emptySet(),
                    overlays = DocumentsOverlayState(isScanning = false, isSaving = false)
                )
            }
        }
    }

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

    private companion object {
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
                extractedText = null
            )
        }
    }
}
