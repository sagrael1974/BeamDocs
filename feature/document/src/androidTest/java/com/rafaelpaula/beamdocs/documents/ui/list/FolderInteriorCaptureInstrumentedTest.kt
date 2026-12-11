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
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.then
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.ui.list.components.FolderInteriorTestTags
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubTestTags
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import java.io.File
import java.io.FileOutputStream
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * C9 captures of the folder interior (S3-B3c) for the comparison against sheet R2 a
 * (`captureToImage` of the hosted route, never a device screenshot): folder `Dom` with 18 documents
 * and the sheet's first four cards, the 32-character name, nested `Bez folderu`, an empty folder,
 * the bar after the hero scrolled off, inline Search, the list after a filtering query, selection and
 * the bar with its overflow menu open (the menu window itself is not drawn by `captureToImage`). Light
 * and dark at Polish 100 %, German 100 %, Polish 150 % and 200 %, German 200 %, and 360 dp at
 * 200 %. PNGs go to `s3b3c/captures/` in the test app's external files directory; the host pulls
 * them. Asserts only that the subject is on screen. Synthetic names only.
 */
@RunWith(AndroidJUnit4::class)
class FolderInteriorCaptureInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = DocumentsHostedRouteScene(composeRule)
    private val out: File by lazy {
        File(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null), "s3b3c/captures")
            .apply { mkdirs() }
    }
    private val inBar = hasAnyAncestor(hasTestTag(FolderInteriorTestTags.Bar))
    private var mode by mutableStateOf(ThemeMode.LIGHT)
    private var localeTag by mutableStateOf("pl-PL")
    private var fontScale by mutableFloatStateOf(1f)

    /** 0 = the device width; otherwise the width in dp the window is drawn at (density scaled). */
    private var widthDp by mutableIntStateOf(0)

    @After
    fun tearDown() = scene.tearDown()

    @Test
    fun filledFolderMatrix() {
        openFolder(DOM)
        CELLS.forEach { capture("filled", it, hasTestTag(FolderInteriorTestTags.Hero)) }
        NARROW.forEach { capture("filled-360dp", it, hasTestTag(FolderInteriorTestTags.Hero), width = 360) }
    }

    @Test
    fun longNameMatrix() {
        openFolder(LONG)
        CELLS.forEach { capture("long-name", it, hasTestTag(FolderInteriorTestTags.Hero)) }
        NARROW.forEach { capture("long-name-360dp", it, hasTestTag(FolderInteriorTestTags.Hero), width = 360) }
    }

    @Test
    fun nestedUnfiledAndEmptyFolder() {
        start()
        composeRule.onNodeWithTag(FolderHubTestTags.Unfiled).performClick()
        scene.settle()
        THEMES.forEach { capture("bez-folderu", it, hasTestTag(FolderInteriorTestTags.Hero)) }
        scene.back()
        composeRule.onNodeWithTag(FolderHubTestTags.tile(EMPTY)).performClick()
        scene.settle()
        (THEMES + CELLS.drop(2)).forEach { capture("empty", it, hasTestTag(FolderInteriorTestTags.EmptyFolder)) }
    }

    /**
     * Queue item (xxi): the bar and body of an empty folder and of an empty nested `Bez folderu`
     * (light and dark, Polish and German, 100 % and 200 %), before and after the slice.
     */
    @Test
    fun emptyFolderAndEmptyNestedBezFolderu() {
        start(documents().filter { it.folderId != null })
        composeRule.onNodeWithTag(FolderHubTestTags.tile(EMPTY)).performClick()
        scene.settle()
        EMPTY_LISTS.forEach { capture("efl-empty-folder", it, hasTestTag(FolderInteriorTestTags.EmptyFolder)) }
        scene.back()
        composeRule.runOnUiThread { scene.nav.navigate("list/${DocumentListFilter.UNASSIGNED.routeKey}") }
        scene.settle()
        EMPTY_LISTS.forEach { capture("efl-empty-bez-folderu", it, hasTestTag(FolderInteriorTestTags.Hero)) }
    }

    @Test
    fun barAfterTheHeroScrolledOff() {
        openFolder(DOM)
        composeRule.onNodeWithTag(DocumentListTestTags.List).performScrollToIndex(6)
        scene.settle()
        THEMES.forEach { capture("scrolled", it, hasTestTag(FolderInteriorTestTags.BarTitle)) }
        NARROW.forEach { capture("scrolled-360dp", it, hasTestTag(FolderInteriorTestTags.BarTitle), width = 360) }
    }

    @Test
    fun inlineSearchSelectionAndOverflow() {
        openFolder(DOM)
        composeRule.onNode(hasContentDescription(polish(R.string.search_documents_pro)) and inBar).performClick()
        scene.settle()
        composeRule.onNode(hasSetTextAction()).performTextInput("Umowa")
        scene.settle()
        THEMES.forEach { capture("search", it, hasSetTextAction()) }
        repeat(3) { if (scene.count(hasTestTag(FolderInteriorTestTags.Bar)) == 0) scene.back() }
        // C7 as measured: after a filtering query the list comes back at its first row.
        capture("after-search", THEMES[0], hasTestTag(FolderInteriorTestTags.Bar))
        composeRule.onNodeWithTag(DocumentListTestTags.List).performScrollToIndex(0)
        scene.settle()

        composeRule.onNodeWithTag(DocumentListTestTags.card(18L)).performTouchInput { longClick() }
        scene.settle()
        THEMES.forEach { capture("selection", it, hasTestTag(FolderInteriorTestTags.BarTitle)) }
        composeRule.onNode(hasContentDescription(polish(R.string.cd_clear_selection)) and inBar).performClick()
        scene.settle()

        composeRule.onNode(hasContentDescription(polish(R.string.post_scan_more_actions)) and inBar).performClick()
        scene.settle()
        // The menu is its own popup window, which captureToImage does not draw: the capture shows the
        // bar with the menu open, the subject check proves the menu is open.
        THEMES.forEach { capture("overflow", it, hasText(polish(R.string.import_pdf)) or hasText(scene.string(R.string.import_pdf))) }
    }

    private fun polish(id: Int): String = composeRule.activity.createConfigurationContext(
        android.content.res.Configuration(composeRule.activity.resources.configuration).apply { setLocale(java.util.Locale.forLanguageTag("pl-PL")) }
    ).resources.getString(id)

    private fun openFolder(id: Long) {
        start()
        composeRule.onNodeWithTag(FolderHubTestTags.tile(id)).performClick()
        scene.settle()
    }

    private fun start(documents: List<DocumentItem> = documents()) {
        scene.start(folders = FOLDERS, documents = documents) { content ->
            val metrics = composeRule.activity.resources.displayMetrics
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.FontScale(fontScale) then
                    DeviceConfigurationOverride.Locales(LocaleList(localeTag))
            ) {
                val base = LocalDensity.current
                val density = if (widthDp == 0) base else Density(metrics.widthPixels.toFloat() / widthDp, base.fontScale)
                CompositionLocalProvider(LocalDensity provides density) {
                    ScannerAppTheme(themeMode = mode) { content() }
                }
            }
        }
        composeRule.onNodeWithTag(DocumentListTestTags.SegmentFolders).performClick()
        scene.settle()
    }

    private fun capture(surface: String, cell: Cell, subject: SemanticsMatcher, width: Int = 0) {
        composeRule.runOnIdle {
            mode = cell.mode
            localeTag = cell.locale
            fontScale = cell.scale
            widthDp = width
        }
        scene.settle()
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.waitForIdle()
        check(scene.count(subject) > 0) { "capture subject of '$surface' is not on screen in ${cell.label}" }
        // The first root is the activity window; an open menu is a later root of its own.
        save("${surface}__${cell.label}", composeRule.onAllNodes(isRoot())[0].captureToImage())
    }

    private fun save(name: String, image: androidx.compose.ui.graphics.ImageBitmap) {
        FileOutputStream(File(out, "api${Build.VERSION.SDK_INT}_$name.png")).use {
            image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private class Cell(val mode: ThemeMode, val locale: String, val scale: Float) {
        val label: String get() = "${mode.name.lowercase()}_${locale}_${(scale * 100).toInt()}"
    }

    private companion object {
        const val DOM = 1L
        const val EMPTY = 3L
        const val LONG = 7L

        val CELLS = listOf(
            Cell(ThemeMode.LIGHT, "pl-PL", 1f),
            Cell(ThemeMode.DARK, "pl-PL", 1f),
            Cell(ThemeMode.LIGHT, "de-DE", 1f),
            Cell(ThemeMode.LIGHT, "pl-PL", 1.5f),
            Cell(ThemeMode.LIGHT, "pl-PL", 2f),
            Cell(ThemeMode.LIGHT, "de-DE", 2f)
        )
        val THEMES = CELLS.take(2)
        val EMPTY_LISTS = listOf(ThemeMode.LIGHT, ThemeMode.DARK).flatMap { mode ->
            listOf("pl-PL", "de-DE").flatMap { locale -> listOf(1f, 2f).map { Cell(mode, locale, it) } }
        }
        val NARROW = listOf(
            Cell(ThemeMode.LIGHT, "pl-PL", 2f),
            Cell(ThemeMode.LIGHT, "de-DE", 2f),
            Cell(ThemeMode.DARK, "pl-PL", 2f)
        )

        /** Ids chosen so the tones follow the sheets: tone = (id - 1) mod 6, as in [FolderHubCaptureInstrumentedTest]. */
        val FOLDERS = listOf(
            FolderItem(DOM, "Dom", 1L, isPinned = true),
            FolderItem(EMPTY, "Auto", 2L),
            FolderItem(LONG, "Dokumenty podatkowe za rok 2025!", 3L)
        )

        /** Sheet R2's first four cards (newest first) plus 14 more in `Dom`; 32 in the long-named folder; 7 unfiled. */
        fun documents(): List<DocumentItem> {
            val sheet = listOf(
                "Umowa najmu – mieszkanie" to 5,
                "Rachunek za wodę – październik" to 4,
                "Protokół zdawczo-odbiorczy" to 3,
                "Ubezpieczenie mieszkania" to 5
            )
            val dom = (1L..18L).map { id ->
                val named = sheet.getOrNull((18 - id).toInt())
                viewModelTestDocument(id = id, thumbnailRef = null, folderId = DOM).copy(
                    fileName = named?.let { "${it.first}.pdf" } ?: "Dokument $id.pdf",
                    pageCount = named?.second ?: 2,
                    createdAt = 1_000_000L + id
                )
            }
            val long = (19L..50L).map { viewModelTestDocument(id = it, thumbnailRef = null, folderId = LONG).copy(createdAt = 500_000L + it) }
            val unfiled = (51L..57L).map { viewModelTestDocument(id = it, thumbnailRef = null).copy(createdAt = 10L + it) }
            return dom + long + unfiled
        }
    }
}
