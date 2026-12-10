package com.rafaelpaula.beamdocs.documents.ui.list

import android.graphics.Bitmap
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.then
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubTestTags
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.transform
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * B17 captures of the `Foldery` hub for the board comparison against sheet R8 b (`captureToImage`
 * of the hosted route, never a device screenshot): the 13 folders of R8 with its names, counts and
 * pins and 7 unfiled documents, ids chosen so the tones follow the sheet. Light and dark at Polish
 * 100 %, German 100 %, Polish 150 % and 200 %, German 200 %; empty, loading (light and dark) and
 * filtered states and the 600 / 840 dp widths at Polish 100 %. PNGs go to `s3b3b/captures/` in
 * the test app's external files directory; the host pulls them. Asserts only that the subject is
 * on screen. Synthetic names only.
 */
@RunWith(AndroidJUnit4::class)
class FolderHubCaptureInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = DocumentsHostedRouteScene(composeRule)
    private val out: File by lazy {
        File(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null), "s3b3b/captures")
            .apply { mkdirs() }
    }
    private var mode by mutableStateOf(ThemeMode.LIGHT)
    private var localeTag by mutableStateOf("pl-PL")
    private var fontScale by mutableFloatStateOf(1f)

    /** 0 = the device width; otherwise the width in dp the window is drawn at (density scaled). */
    private var widthDp by mutableIntStateOf(0)

    @After
    fun tearDown() = scene.tearDown()

    @Test
    fun r8HubMatrixAndWidths() {
        start(R8_FOLDERS, r8Documents())
        CELLS.forEach { capture("hub", it, hasTestTag(FolderHubTestTags.tile(1L))) }
        listOf(600, 840).forEach { width ->
            widthDp = width
            capture("hub-${width}dp", Cell(ThemeMode.LIGHT, "pl-PL", 1f), hasTestTag(FolderHubTestTags.tile(1L)))
        }
    }

    @Test
    fun emptyHubWithUnfiledDocuments() {
        start(emptyList(), unfiled())
        listOf(CELLS[0], CELLS[1]).forEach { capture("empty", it, hasTestTag(FolderHubTestTags.Empty)) }
    }

    @Test
    fun loadingHub() {
        val hold = MutableStateFlow(0)
        start(R8_FOLDERS, r8Documents()) { library ->
            library.documents.librarySource = hold.transform<Int, List<DocumentItem>> { if (it < 0) throw IOException() }
        }
        listOf(CELLS[0], CELLS[1]).forEach { capture("loading", it, hasTestTag(FolderHubTestTags.Skeleton)) }
    }

    @Test
    fun filteredHubPinnedOnly() {
        start(R8_FOLDERS, r8Documents())
        composeRule.onNodeWithTag(DocumentListTestTags.SegmentFolders).performClick()
        scene.settle()
        // The host forces pl-PL, so the labels are looked up in Polish, not in the device locale.
        composeRule.onNode(
            androidx.compose.ui.test.hasContentDescription(polish(com.rafaelpaula.beamdocs.core.ui.R.string.folder_filter_sort), substring = true)
        ).performClick()
        scene.settle()
        val pinnedOnly = com.rafaelpaula.beamdocs.core.ui.R.string.folder_show_filter_pinned_only
        composeRule.onNode(
            androidx.compose.ui.test.hasText(polish(pinnedOnly)) or androidx.compose.ui.test.hasText(scene.string(pinnedOnly)),
            useUnmergedTree = true
        ).performClick()
        scene.settle()
        scene.dismissSheet()
        capture("filtered-pinned", CELLS[0], hasTestTag(FolderHubTestTags.Status))
    }

    private fun polish(id: Int): String = composeRule.activity.createConfigurationContext(
        android.content.res.Configuration(composeRule.activity.resources.configuration).apply { setLocale(java.util.Locale.forLanguageTag("pl-PL")) }
    ).resources.getString(id)

    private fun start(folders: List<FolderItem>, documents: List<DocumentItem>, prepare: (FolderLibraryFake) -> Unit = {}) {
        scene.start(folders = folders, documents = documents, prepare = prepare) { content ->
            val metrics = composeRule.activity.resources.displayMetrics
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.FontScale(fontScale) then
                    DeviceConfigurationOverride.Locales(LocaleList(localeTag))
            ) {
                // Inside the override: it provides its own density from the configuration, so a
                // width set outside it was dropped and the 600 / 840 dp cells drew at 411 dp.
                val base = LocalDensity.current
                val density = if (widthDp == 0) base else Density(metrics.widthPixels.toFloat() / widthDp, base.fontScale)
                CompositionLocalProvider(LocalDensity provides density) {
                    ScannerAppTheme(themeMode = mode) { content() }
                }
            }
        }
        if (folders.isNotEmpty() || documents.isNotEmpty()) {
            composeRule.onNodeWithTag(DocumentListTestTags.SegmentFolders).performClick()
            scene.settle()
        }
    }

    private fun capture(surface: String, cell: Cell, subject: SemanticsMatcher) {
        composeRule.runOnIdle {
            mode = cell.mode
            localeTag = cell.locale
            fontScale = cell.scale
        }
        scene.settle()
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.waitForIdle()
        check(scene.count(subject) > 0) { "capture subject of '$surface' is not on screen in ${cell.label}" }
        val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        FileOutputStream(File(out, "api${Build.VERSION.SDK_INT}_${surface}__${cell.label}.png")).use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private class Cell(val mode: ThemeMode, val locale: String, val scale: Float) {
        val label: String get() = "${mode.name.lowercase()}_${locale}_${(scale * 100).toInt()}"
    }

    private companion object {
        val CELLS = listOf(
            Cell(ThemeMode.LIGHT, "pl-PL", 1f),
            Cell(ThemeMode.DARK, "pl-PL", 1f),
            Cell(ThemeMode.LIGHT, "de-DE", 1f),
            Cell(ThemeMode.LIGHT, "pl-PL", 1.5f),
            Cell(ThemeMode.LIGHT, "pl-PL", 2f),
            Cell(ThemeMode.LIGHT, "de-DE", 2f)
        )

        /** Sheet R8: id (tone = (id - 1) mod 6), name, document count, pinned; in the sheet's name order. */
        val R8 = listOf(
            R8Folder(1L, "Dom", 18, true), R8Folder(2L, "Finanse", 23, true), R8Folder(3L, "Auto", 9),
            R8Folder(7L, "Dokumenty podatkowe za rok 2025!", 32), R8Folder(13L, "Faktury", 14),
            R8Folder(6L, "Gwarancje", 4), R8Folder(8L, "Podatki", 3), R8Folder(5L, "Praca", 11),
            R8Folder(11L, "Różne", 2), R8Folder(4L, "Ubezpieczenia", 7), R8Folder(9L, "Umowy", 5),
            R8Folder(12L, "Wakacje 2025", 8), R8Folder(10L, "Zdrowie", 6)
        )
        val R8_FOLDERS = R8.map { FolderItem(it.id, it.name, it.id, isPinned = it.pinned) }

        /**
         * The documents of each folder, newest in the sheet's first folder: the hub's default sort
         * (newest document first) then draws the sheet's name order.
         */
        fun r8Documents(): List<DocumentItem> {
            var nextId = 1L
            val filed = R8.flatMapIndexed { rank, folder ->
                (0 until folder.count).map { k ->
                    viewModelTestDocument(id = nextId++, thumbnailRef = null, folderId = folder.id)
                        .copy(createdAt = 1_000_000L - rank * 1_000L - k)
                }
            }
            return filed + unfiled(startId = nextId)
        }

        fun unfiled(startId: Long = 1L): List<DocumentItem> =
            (startId until startId + 7).map { viewModelTestDocument(id = it, thumbnailRef = null).copy(createdAt = 10L + it) }
    }

    private data class R8Folder(val id: Long, val name: String, val count: Int, val pinned: Boolean = false)
}
