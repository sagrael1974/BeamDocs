package com.rafaelpaula.beamdocs.documents.ui.list

import android.graphics.Bitmap
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchUiState
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DOCUMENT_CARD_TRAY_TAG
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderSummary
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * S3-B2b, B2 (i) and the E2 deliverables. B2 (i): the render probe's fixture (six synthetic documents,
 * twice, one day heading) over the production `Wszystkie` root in a 412x892 dp box (no status or shell
 * bar, light, PL), with a `FontScale` override: rows fully visible. E2: realistic synthetic content at
 * the window width (411.43 dp), light PL, at the emulator's font scale: `Wszystkie` and Start's
 * `Ostatnio dodane`. PNGs go to `s3b2b/e2/` in the test app's external files directory.
 */
@RunWith(AndroidJUnit4::class)
class DocumentCardBRowsInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private var scene: StartReturnScene? = null

    @After
    fun tearDown() {
        scene?.tearDown()
    }

    @Test
    fun theProbeFixtureShowsSevenRowsAt100() {
        assertEquals("rows at 100%", 7, rowsVisible(fontScale = 1f))
    }

    @Test
    fun theProbeFixtureShowsThreeRowsAt200() {
        assertEquals("rows at 200%", 3, rowsVisible(fontScale = 2f))
    }

    private fun rowsVisible(fontScale: Float): Int {
        val entries = DocumentCardBFixtures.entries(context)
        val items = (entries + entries).mapIndexed { index, entry -> item(index + 1L, entry) }
        host(items, reminders = reminders(entries)) { content ->
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(fontScale)) {
                DeviceConfigurationOverride(DeviceConfigurationOverride.Locales(LocaleList("pl-PL"))) {
                    ScannerAppTheme {
                        Box(modifier = Modifier.wrapContentSize(Alignment.TopStart, unbounded = true)) {
                            Box(modifier = Modifier.size(width = 412.dp, height = 892.dp)) { content() }
                        }
                    }
                }
            }
        }
        val viewportBottom = 892.dp.value * composeRule.density.density
        val cards = composeRule.onAllNodes(
            hasClickAction() and hasAnyDescendant(hasTestTag(DOCUMENT_CARD_TRAY_TAG)),
            useUnmergedTree = true
        ).fetchSemanticsNodes().map { it.boundsInRoot }
        val visible = cards.count { it.top >= 0f && it.bottom <= viewportBottom + 0.5f }
        File(out, "rows_fs${Math.round(fontScale * 100)}.txt")
            .writeText("fontScale=$fontScale cardsComposed=${cards.size} fullyVisible=$visible\n")
        return visible
    }

    @Test
    fun e2Captures() {
        val entries = DocumentCardBFixtures.entries(context)
        host(entries.mapIndexed { i, e -> item(i + 1L, e) }, reminders = reminders(entries)) { content ->
            DeviceConfigurationOverride(DeviceConfigurationOverride.Locales(LocaleList("pl-PL"))) {
                ScannerAppTheme { Box(modifier = Modifier.fillMaxSize()) { content() } }
            }
        }
        write("wszystkie_light_pl")
    }

    @Test
    fun e2StartCapture() {
        val entries = DocumentCardBFixtures.entries(context)
        val state = DocumentsUiState.Success(
            documents = entries.take(3).map { it.doc },
            homeViewCounts = HomeViewCounts(all = entries.size),
            reminderSummary = ReminderSummary(count = 2, mostUrgent = entries[2].reminder!!)
        )
        composeRule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.Locales(LocaleList("pl-PL"))) {
                ScannerAppTheme {
                    Box(modifier = Modifier.fillMaxSize()) {
                        BeamScreenTheme(BeamScreen.Start) {
                            val binding = startBinding()
                            DocumentsScreen(
                                binding = binding,
                                page = DocumentsPresentedPage(uiState = state, filters = binding.filters),
                                selectedIds = emptySet(),
                                overlays = DocumentsOverlayState(isScanning = false, isSaving = false),
                                onSearchOverlayChanged = {}
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        Thread.sleep(1200)
        composeRule.waitForIdle()
        write("start_light_pl")
    }

    private fun startBinding() = DocumentsScreenBinding(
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

    private fun host(
        items: List<DocumentItem>,
        reminders: List<DocumentReminder>,
        frame: @androidx.compose.runtime.Composable (@androidx.compose.runtime.Composable () -> Unit) -> Unit
    ) {
        val s = StartReturnScene(composeRule).also { scene = it }
        val folders = listOf(
            FolderItem(7L, "Mieszkanie", 1L),
            FolderItem(8L, "Rachunki", 2L)
        )
        s.start(
            items = items,
            folders = FakeFoldersRepository(MutableStateFlow(folders)),
            reminders = reminders
        ) {
            frame {
                BeamScreenTheme(BeamScreen.Folders) {
                    s.ProductionBindingRoute(
                        entry = DocumentsRouteEntry(DocumentsTopLevelMode.Folders),
                        isCurrentBackStackEntry = true
                    )
                }
            }
        }
        s.settle()
        composeRule.waitForIdle()
        Thread.sleep(800)
        composeRule.waitForIdle()
    }

    private fun item(id: Long, entry: DocumentCardBFixtures.Entry) = DocumentItem(
        id = id,
        fileName = entry.doc.fileName,
        thumbnailUri = null,
        createdAt = DocumentCardBFixtures.BASE_MILLIS - id * 60_000L,
        pageCount = entry.doc.pageCount,
        folderId = if (entry.doc.folderName == null) null else 7L,
        isFavorite = entry.doc.isFavorite,
        ocrStatus = OcrStatus.DONE
    )

    private fun reminders(entries: List<DocumentCardBFixtures.Entry>): List<DocumentReminder> =
        entries.mapNotNull { e ->
            e.reminder?.let {
                DocumentReminder(
                    reminderId = it.reminderId,
                    documentId = it.documentId,
                    title = it.title,
                    dueDate = it.dueDateIso,
                    reminderOption = DocumentReminderOption.NONE,
                    source = DocumentReminderSource.MANUAL,
                    createdAt = 1L,
                    updatedAt = 1L
                )
            }
        }

    private val out: File by lazy {
        File(context.getExternalFilesDir(null), "s3b2b/e2").apply { mkdirs() }
    }

    private fun write(name: String) {
        val bitmap: Bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        FileOutputStream(File(out, "api${Build.VERSION.SDK_INT}_${name}_fs" +
            "${Math.round(composeRule.activity.resources.configuration.fontScale * 100)}.png")).use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
