package com.rafaelpaula.beamdocs.documents.ui.list.home

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import android.content.res.Configuration
import java.util.Locale
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListDateContext
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListGrouping
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListItem
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListRelativeDay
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
import com.rafaelpaula.beamdocs.documents.ui.list.buildDocumentListItems
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchUiState
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderStatus
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderSummary
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * AC8 of step 2 slice 2.2: the production Start (`DocumentsScreen` inside `BeamScreenTheme(Start)`)
 * at the 412 x 892 dp board size and a fixed density of 2.0, light and dark, on the board's synthetic
 * set. It writes `start-light.png` and `start-dark.png` to the app's external files under
 * `ac8-start/` for the side-by-side comparison with the boards `B-Start` and
 * `B-Start-Ciemny-Granat`. The shell (navigation pill, Scan) is outside Start and not drawn.
 * Emulator `BeamDocs_D1` only; the images stay out of the repository.
 */
@RunWith(AndroidJUnit4::class)
class HomeStartBoardCaptureInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var mode by androidx.compose.runtime.mutableStateOf(ThemeMode.LIGHT)

    @Test
    fun captureStartOnTheBoardSetInBothModes() {
        val output = File(composeRule.activity.getExternalFilesDir(null), "ac8-start").apply { deleteRecursively(); mkdirs() }
        composeRule.setContent { Scene() }
        listOf(ThemeMode.LIGHT to "start-light.png", ThemeMode.DARK to "start-dark.png").forEach { (chosen, name) ->
            composeRule.runOnIdle { mode = chosen }
            composeRule.waitForIdle()
            val image = composeRule.onNodeWithTag(SceneTag).captureToImage().asAndroidBitmap()
            File(output, name).outputStream().use { assertTrue(image.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        }
    }

    @Composable
    private fun Scene() {
        // The boards are Polish: the capture renders in Polish whatever the emulator language is.
        val base = composeRule.activity
        val polish = base.createConfigurationContext(
            Configuration(base.resources.configuration).apply { setLocale(Locale.forLanguageTag("pl")) }
        )
        CompositionLocalProvider(
            LocalDensity provides Density(2f, 1f),
            LocalContext provides polish,
            LocalConfiguration provides polish.resources.configuration
        ) {
            ScannerAppTheme(themeMode = mode) {
                Box(modifier = Modifier.size(width = 412.dp, height = 892.dp).testTag(SceneTag)) {
                    BeamScreenTheme(BeamScreen.Start) {
                        DocumentsScreen(
                            binding = binding(),
                            uiState = state(),
                            selectedIds = emptySet(),
                            overlays = DocumentsOverlayState(isScanning = false, isSaving = false)
                        )
                    }
                }
            }
        }
    }

    private fun state(): DocumentsUiState.Success {
        val context = DocumentListDateContext(today = Today, zoneId = ZoneOffset.UTC)
        return DocumentsUiState.Success(
            documents = Rows,
            listItems = buildDocumentListItems(Rows, DocumentListGrouping.DateAdded, context),
            homeViewCounts = HomeViewCounts(all = 64, unfiled = 7),
            reminderSummary = ReminderSummary(count = 2, mostUrgent = Reminder),
            allReminders = listOf(Reminder),
            homeLatestScan = HomeLatestScan(
                document = doc(70L, "Umowa najmu – mieszkanie", "Dom", 4, Today),
                day = DocumentListItem.DateAddedHeader(Today, DocumentListRelativeDay.Today)
            )
        )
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
        const val SceneTag = "ac8_start_scene"
        val Today: LocalDate = LocalDate.of(2026, 11, 30)

        fun doc(id: Long, name: String, folder: String, pages: Int, day: LocalDate) = DocumentUiModel(
            id = id,
            fileName = "$name.pdf",
            displayName = name,
            createdAtMillis = day.atTime(9, 12).toInstant(ZoneOffset.UTC).toEpochMilli(),
            formattedDate = "",
            pageCount = pages,
            thumbnailUri = null,
            fileUri = "",
            formattedSize = "",
            ocrStatus = OcrStatus.DONE,
            extractedText = null,
            folderId = id,
            folderName = folder
        )

        val Rows = listOf(
            doc(71L, "Faktura 11/2026 – prąd", "Finanse", 2, Today),
            doc(72L, "Polisa OC – samochód", "Auto", 6, Today.minusDays(1)),
            doc(73L, "Zaświadczenie lekarskie", "Zdrowie", 1, LocalDate.of(2026, 11, 12))
        )

        val Reminder = DocumentReminderUiModel(
            reminderId = "synthetic-reminder",
            documentId = 71L,
            title = "Synthetic reminder",
            documentName = "Faktura 11/2026 – prąd",
            dueDateIso = "2026-12-03",
            formattedDueDate = "3 Dec 2026",
            compactDueDate = "03.12",
            status = ReminderStatus.UPCOMING
        )
    }
}
