package com.rafaelpaula.beamdocs.documents.ui.list

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.list.components.DocumentsList
import com.rafaelpaula.beamdocs.documents.ui.list.folders.DocumentSearchStatus
import com.rafaelpaula.beamdocs.documents.ui.list.folders.content.searchResultRows
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DOCUMENT_CARD_TRAY_TAG
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DOCUMENT_FOLDER_BADGE_TAG
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardMetrics
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.FolderTonePixels
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.documentRowTextStart
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderDocumentCard
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderScreenNavigation
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * S3-B3a1, A7: Quiet Professional is unchanged by the folder tone. Under the default design, on both
 * Search result paths (the document list and the folder hub's result rows) and on the due-date list row (`RemindersList`, hosted here under the default design: Terminy itself
 * has rendered Redesign B since `terminy-b`), a filed
 * document's row keeps the 80 dp square thumbnail slot (no tray), the neutral folder icon and the
 * folder name as plain text at the text column, and no badge. A Search list over a folder drill-down
 * (the scoped presentation) keeps the same label: the row style never reads `showsFolder`. The
 * pixel-identity half of A7 is `DocumentCardQuietProfessionalCaptureInstrumentedTest`, base to head.
 */
@RunWith(AndroidJUnit4::class)
class DocumentCardQuietProfessionalInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var iconTint = Color.Unspecified
    private var pageBackground = Color.Unspecified
    private val density: Float get() = composeRule.density.density
    private val Dp.px: Float get() = value * density

    @Test
    fun searchDocumentListRowsKeepTheFolderLabel() = assertRows(
        folderName = FIRST_FOLDER,
        margin = 16.dp
    ) { entries -> SearchList(entries, FILTERS) }

    @Test
    fun searchDocumentListOverAFolderDrillDownKeepsTheFolderLabel() = assertRows(
        folderName = FIRST_FOLDER,
        margin = 16.dp
    ) { entries -> SearchList(entries, FILTERS.copy(currentFilter = FolderFilter.Folder(7L, FIRST_FOLDER))) }

    @Test
    fun searchFolderHubRowsKeepTheFolderLabel() = assertRows(folderName = FIRST_FOLDER, margin = 16.dp) { entries ->
        val docs = entries.map { it.doc }
        LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp)) {
            searchResultRows(
                folderItems = emptyList(),
                documentItems = items(docs),
                query = "a",
                documentSearchStatus = DocumentSearchStatus.Completed,
                remindersByDocumentId = entries.mapNotNull { e -> e.reminder?.let { e.doc.id to it } }.toMap(),
                selectedFolderIds = emptySet(),
                isSelectionMode = false,
                openSwipeFolderId = null,
                onSwipeFolderChange = {},
                onFolderClick = {},
                onFolderOptionsClick = {},
                onFolderSelectionChange = {},
                onDocumentPressStart = {},
                onDocumentAction = {},
                thumbnails = ThumbnailCallbacks(),
                highlightedFolderId = null,
                createFolderName = null,
                onCreateFolderFromSearch = {},
                showGlobalEmpty = false
            )
        }
    }

    @Test
    fun remindersListRowsKeepTheFolderLabelInQuietProfessional() = assertRows(folderName = DUE_FOLDER, margin = 0.dp) { entries ->
        val navigation = ReminderScreenNavigation(onOpenDocument = { _, _ -> }, onEditReminder = { _, _ -> }, onBrowseDocuments = {})
        Column {
            entries.filter { it.reminder != null }.forEachIndexed { index, entry ->
                ReminderDocumentCard(
                    document = entry.doc,
                    reminder = entry.reminder!!,
                    navigation = navigation,
                    thumbnails = ThumbnailCallbacks(),
                    onDeleteRequested = {},
                    showSeparatorAbove = index > 0
                )
            }
        }
    }

    @Composable
    private fun SearchList(entries: List<DocumentCardBFixtures.Entry>, filters: DocumentsFilterBinding) {
        val docs = entries.map { it.doc }
        DocumentsList(
            data = DocumentListData(docs, items(docs)),
            selectedIds = emptySet(),
            filters = filters,
            layout = DocumentsListLayout(rememberLazyListState(), isSearchMode = false, horizontalContentPadding = 16.dp, bottomContentPadding = 0.dp),
            callbacks = DocumentsListCallbacks(
                onAction = {},
                onDocumentPressStart = {},
                thumbnails = ThumbnailCallbacks(),
                onDocumentMenuExpandedChange = {}
            ),
            remindersByDocumentId = entries.mapNotNull { e -> e.reminder?.let { e.doc.id to it } }.toMap()
        )
    }

    private fun assertRows(
        folderName: String,
        margin: Dp,
        content: @Composable (List<DocumentCardBFixtures.Entry>) -> Unit
    ) {
        val entries = DocumentCardBFixtures.entries(InstrumentationRegistry.getInstrumentation().targetContext)
        composeRule.setContent {
            ScannerAppTheme {
                val tint = MaterialTheme.colorScheme.onSurfaceVariant
                val bg = BeamColors.current.bg
                SideEffect {
                    iconTint = tint
                    pageBackground = bg
                }
                Box(
                    modifier = Modifier
                        .size(width = 360.dp, height = 800.dp)
                        .background(BeamColors.current.bg)
                        .testTag(REGION)
                ) { content(entries) }
            }
        }
        composeRule.waitForIdle()
        Thread.sleep(900)
        composeRule.waitForIdle()

        assertEquals("badges under Quiet Professional", 0, count(DOCUMENT_FOLDER_BADGE_TAG))
        assertEquals("trays under Quiet Professional", 0, count(DOCUMENT_CARD_TRAY_TAG))

        val region = composeRule.onNodeWithTag(REGION).fetchSemanticsNode().boundsInRoot
        val label = composeRule.onAllNodes(hasText(folderName) and hasAnyAncestor(hasTestTag(REGION)), useUnmergedTree = true)
            .fetchSemanticsNodes()
        assertTrue("'$folderName' is not plain text in a row", label.isNotEmpty())
        val text = label.first().boundsInRoot
        // The text column starts after the 80 dp square slot and its 12 dp gap, as today.
        val thumbnail = DocumentCardMetrics().stableThumbnailSize
        assertEquals("today's square thumbnail", 80f, thumbnail.value)
        val iconStart = region.left + margin.px + documentRowTextStart(thumbnail).px
        // The 16 dp folder icon and its 4 dp gap stand before the folder name.
        assertNear(
            "folder name after the icon",
            iconStart + BeamUi.documentChipIcon.px + BeamUi.space4.px,
            text.left,
            1.5f * density
        )
        val image = composeRule.onNodeWithTag(REGION).captureToImage().asAndroidBitmap()
        assertFolderIcon(image, Rect(iconStart, text.center.y - 8.dp.px, iconStart + BeamUi.documentChipIcon.px, text.center.y + 8.dp.px))
    }

    /** The neutral folder icon: some pixels of its 16 dp slot carry the icon's tint, unlike the page. */
    private fun assertFolderIcon(image: Bitmap, slot: Rect) {
        assertFalse("the tint equals the page", FolderTonePixels.close(iconTint, pageBackground, 24))
        assertTrue(
            "no folder icon in the tint ${FolderTonePixels.hex(iconTint)} at $slot",
            FolderTonePixels.anyPixel(image, slot, iconTint, tolerance = 24)
        )
    }

    private fun count(tag: String): Int =
        composeRule.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().size

    private fun items(docs: List<DocumentUiModel>) = buildDocumentListItems(
        docs,
        DocumentListGrouping.DateAdded,
        DocumentListDateContext(LocalDate.of(2026, 12, 8), ZoneOffset.UTC)
    )

    private fun assertNear(label: String, expected: Float, actual: Float, tolerancePx: Float) =
        assertTrue("$label: $actual px, expected $expected (+-$tolerancePx)", abs(actual - expected) <= tolerancePx)

    private companion object {
        const val REGION = "qp-region"

        /** The folder of the fixture's newest document, first in both Search paths. */
        const val FIRST_FOLDER = "Mieszkanie"

        /** The folder of the fixture's first document with a due date, first in the due-date list. */
        const val DUE_FOLDER = "Rachunki"
        val FILTERS = DocumentsFilterBinding(
            searchQuery = "a",
            documentListFilter = null,
            currentFilter = FolderFilter.All,
            categoryFilter = null,
            quickFilter = null,
            sortOrder = SortOrder.DATE_DESC
        )
    }
}
