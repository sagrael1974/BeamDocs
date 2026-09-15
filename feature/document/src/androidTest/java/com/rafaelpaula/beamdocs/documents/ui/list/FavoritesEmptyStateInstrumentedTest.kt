package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.ComponentActivity
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.ui.list.content.FavoritesRootContent
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The empty Favorites block is centered on the screen, not on the width of its own text. It used to
 * measure to content width inside a Start-aligned column, so `CenterHorizontally` only centered it
 * within that narrow band and the block sat against the left edge.
 */
@RunWith(AndroidJUnit4::class)
class FavoritesEmptyStateInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun emptyFavoritesBlockIsHorizontallyCentered() {
        composeRule.setContent { FavoritesScene() }

        val title = composeRule
            .onNodeWithText(composeRule.activity.getString(R.string.favorites_empty_title))
            .getUnclippedBoundsInRoot()
        val root = composeRule.onRoot().getUnclippedBoundsInRoot()

        val titleCenter = title.left + (title.right - title.left) / 2
        val rootCenter = root.left + (root.right - root.left) / 2
        val drift = abs((titleCenter - rootCenter).value)
        assertTrue(
            "empty state center is $titleCenter, screen center is $rootCenter",
            drift <= CenterToleranceDp
        )
    }

    @Composable
    private fun FavoritesScene() {
        ScannerAppTheme {
            FavoritesRootContent(
                data = DocumentListData.Empty,
                selectedIds = emptySet(),
                search = InlineSearchBinding(
                    query = "",
                    state = InlineSearchState(),
                    onOpen = {},
                    onQueryChange = {},
                    onFocusChanged = {},
                    onClose = {}
                ),
                filters = DocumentsFilterBinding(
                    searchQuery = "",
                    documentListFilter = null,
                    currentFilter = FolderFilter.All,
                    categoryFilter = null,
                    quickFilter = null,
                    sortOrder = SortOrder.DATE_DESC
                ),
                layout = DocumentsListLayout(
                    listState = rememberLazyListState(),
                    horizontalContentPadding = BeamUi.space16,
                    bottomContentPadding = BeamUi.space24
                ),
                callbacks = DocumentsListCallbacks(
                    onAction = {},
                    onDocumentPressStart = {},
                    thumbnails = ThumbnailCallbacks(),
                    onDocumentMenuExpandedChange = {}
                ),
                remindersByDocumentId = emptyMap(),
                showEmptyState = true
            )
        }
    }

    private companion object {
        /** Text centering rounds to whole pixels; anything beyond this is a layout defect. */
        const val CenterToleranceDp = 2f
    }
}
