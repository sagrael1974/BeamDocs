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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.components.DocumentsList
import com.rafaelpaula.beamdocs.documents.ui.list.folders.DocumentSearchStatus
import com.rafaelpaula.beamdocs.documents.ui.list.folders.content.searchResultRows
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardPresentation
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderDocumentCard
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderScreenNavigation
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * S3-B2b, B5: the Quiet Professional rows on both Search paths (the document list and the folder
 * hub's result rows) and on the due-date list row (`RemindersList` under the default design; Terminy itself is Redesign B since
 * `terminy-b`), captured as the first rows of one fixed synthetic fixture under
 * the default design. Run at the base and at the final head: the PNGs in `b5/` of the test app's
 * external files directory must be pixel-identical. The test asserts nothing by itself; the host
 * compares the pulled files.
 */
@RunWith(AndroidJUnit4::class)
class DocumentCardQuietProfessionalCaptureInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val out: File by lazy {
        File(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null), "b5")
            .apply { mkdirs() }
    }

    @Test
    fun searchDocumentList() = capture("search-list") { entries ->
        val docs = entries.map { it.doc }
        DocumentsList(
            data = DocumentListData(docs, items(docs)),
            selectedIds = emptySet(),
            filters = FILTERS,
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

    /**
     * The one expected difference of B5 after the OCR status left the list rows (2026-12-08): the first
     * rows of the same fixture with one failed and one running OCR. Before the change the square thumbnail
     * carried the status icon; at the final head it must not.
     */
    @Test
    fun searchDocumentListWithOcrStates() = capture(
        "search-list-ocr",
        ocr = mapOf(1L to OcrStatus.FAILED, 2L to OcrStatus.PROCESSING)
    ) { entries ->
        val docs = entries.map { it.doc }
        DocumentsList(
            data = DocumentListData(docs, items(docs)),
            selectedIds = emptySet(),
            filters = FILTERS,
            layout = DocumentsListLayout(rememberLazyListState(), isSearchMode = false, horizontalContentPadding = 16.dp, bottomContentPadding = 0.dp),
            callbacks = DocumentsListCallbacks(
                onAction = {},
                onDocumentPressStart = {},
                thumbnails = ThumbnailCallbacks(),
                onDocumentMenuExpandedChange = {}
            ),
            remindersByDocumentId = emptyMap()
        )
    }

    @Test
    fun searchFolderHubRows() = capture("search-hub") { entries ->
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
    fun remindersListRows() = capture("reminders_list") { entries ->
        val navigation = ReminderScreenNavigation(
            onOpenDocument = { _, _ -> },
            onEditReminder = { _, _ -> },
            onBrowseDocuments = {}
        )
        val withDue = entries.filter { it.reminder != null }
        val third = entries[3].let { it.doc to withDue[0].reminder!!.copy(documentId = it.doc.id, reminderId = "r4") }
        val rows = withDue.map { it.doc to it.reminder!! } + third
        Column(modifier = Modifier.background(BeamColors.current.bg)) {
            rows.forEachIndexed { index, (doc, reminder) ->
                ReminderDocumentCard(
                    document = doc,
                    reminder = reminder,
                    navigation = navigation,
                    thumbnails = ThumbnailCallbacks(),
                    onDeleteRequested = {},
                    showSeparatorAbove = index > 0,
                    modifier = Modifier
                )
            }
        }
    }

    private fun items(docs: List<DocumentUiModel>) = buildDocumentListItems(
        docs,
        DocumentListGrouping.DateAdded,
        DocumentListDateContext(LocalDate.of(2026, 12, 8), ZoneOffset.UTC)
    )

    private fun capture(
        name: String,
        ocr: Map<Long, OcrStatus> = emptyMap(),
        content: @Composable (List<DocumentCardBFixtures.Entry>) -> Unit
    ) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val entries = DocumentCardBFixtures.entries(context, ocr)
        var mode by mutableStateOf(ThemeMode.LIGHT)
        composeRule.setContent {
            ScannerAppTheme(themeMode = mode) {
                Box(
                    modifier = Modifier
                        .size(width = 360.dp, height = 380.dp)
                        .background(BeamColors.current.bg)
                        .testTag(REGION)
                ) { content(entries) }
            }
        }
        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { target ->
            composeRule.runOnUiThread { mode = target }
            composeRule.waitForIdle()
            Thread.sleep(900)
            composeRule.waitForIdle()
            val bitmap = composeRule.onNodeWithTag(REGION).captureToImage().asAndroidBitmap()
            FileOutputStream(File(out, "${name}_${target.name.lowercase()}.png")).use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        }
    }

    private companion object {
        const val REGION = "b5-region"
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
