package com.rafaelpaula.beamdocs.documents.ui.list

import android.graphics.Bitmap
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.then
import androidx.compose.ui.text.intl.LocaleList
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * S3-B3a1, A9: captures of the folder tone and badge on the production surfaces, taken by Compose
 * (`captureToImage` of the hosted route over synthetic documents, never a device screenshot): Start,
 * `Wszystkie`, a folder drill-down and the nested `Bez folderu` list, in the matrix light and dark at
 * Polish 100 %, German 100 %, Polish 150 %, Polish 200 % and German 200 %, at the window's own width.
 * The fixture is the six documents of render sheet R3 (folders Dom, Finanse, Praca, Auto, Zdrowie,
 * one unfiled; folder ids 1-5, so the tones follow the sheet). Font scale and locale are forced with
 * `DeviceConfigurationOverride`. The PNGs go to `s3b3a1/captures/` in the test app's external files
 * directory; the host pulls them. Asserts nothing beyond the subject being on screen.
 */
@RunWith(AndroidJUnit4::class)
class DocumentCardFolderSurfacesCaptureInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene by lazy { StartReturnScene(composeRule) }
    private lateinit var nav: NavHostController
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val out: File by lazy {
        File(context.getExternalFilesDir(null), "s3b3a1/captures").apply { mkdirs() }
    }

    private var mode by mutableStateOf(ThemeMode.LIGHT)
    private var localeTag by mutableStateOf("pl-PL")
    private var fontScale by mutableFloatStateOf(1f)

    @After
    fun tearDown() {
        scene.tearDown()
    }

    @Test
    fun startWszystkieDrillDownAndNestedUnfiled() {
        val items = r3Items()
        scene.start(
            items = items,
            folders = FakeFoldersRepository(MutableStateFlow(FOLDERS)),
            recent = StartReturnScene.RecentRead.Documents(items),
            reminders = listOf(reminder())
        ) { Host() }
        scene.settle()
        captureMatrix("start", hasTestTag(DocumentListTestTags.HomeRecentCard))

        open(DOCUMENTS)
        captureMatrix("wszystkie", hasTestTag(DocumentListTestTags.card(1L)))

        composeRule.runOnUiThread { scene.viewModel.onAction(DocumentsAction.SetFilter(FolderFilter.Folder(2L, "Finanse"))) }
        scene.settle()
        captureMatrix("drilldown-finanse", hasTestTag(DocumentListTestTags.card(2L)))

        open(UNFILED_LIST)
        captureMatrix("nested-bez-folderu", hasTestTag(DocumentListTestTags.card(6L)))
    }

    private fun open(route: String) {
        composeRule.runOnUiThread { nav.navigate(route) }
        composeRule.waitForIdle()
        scene.settle()
    }

    @Composable
    private fun Host() {
        DeviceConfigurationOverride(
            DeviceConfigurationOverride.FontScale(fontScale) then
                DeviceConfigurationOverride.Locales(LocaleList(localeTag))
        ) {
            ScannerAppTheme(themeMode = mode) {
                val navController = rememberNavController()
                nav = navController
                NavHost(navController = navController, startDestination = START) {
                    route(START, startEntry, BeamScreen.Start, navController)
                    route(DOCUMENTS, DocumentsRouteEntry(DocumentsTopLevelMode.Folders), BeamScreen.Folders, navController)
                    route(
                        UNFILED_LIST,
                        DocumentsRouteEntry(DocumentsTopLevelMode.Home, documentListFilter = DocumentListFilter.UNASSIGNED),
                        BeamScreen.DocumentList,
                        navController
                    )
                }
            }
        }
    }

    private fun NavGraphBuilder.route(name: String, entry: DocumentsRouteEntry, screen: BeamScreen, navController: NavHostController) {
        composable(name) { backStackEntry ->
            BeamScreenTheme(screen) { scene.NavHostRoute(entry, navController, backStackEntry) }
        }
    }

    /** Light and dark at Polish 100 %, then German 100 %, Polish 150 %, Polish 200 % and German 200 %. */
    private fun captureMatrix(surface: String, subject: SemanticsMatcher) {
        CELLS.forEach { cell ->
            composeRule.runOnIdle {
                mode = cell.mode
                localeTag = cell.locale
                fontScale = cell.scale
            }
            scene.settle()
            composeRule.mainClock.advanceTimeBy(500)
            // Real time for the page images to decode.
            Thread.sleep(700)
            composeRule.waitForIdle()
            if (scene.count(subject) == 0) {
                // At large text Start's recent cards start below the window: scroll the page to the
                // first one, as far as it takes and no further.
                composeRule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(subject)
                scene.settle()
                Thread.sleep(700)
                composeRule.waitForIdle()
            }
            check(scene.count(subject) > 0) { "capture subject of '$surface' is not on screen in ${cell.label}" }
            val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
            FileOutputStream(File(out, "api${Build.VERSION.SDK_INT}_${surface}__${cell.label}.png")).use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        }
    }

    private fun r3Items(): List<DocumentItem> = R3.mapIndexed { index, (title, folderId) ->
        val id = index + 1L
        DocumentItem(
            id = id,
            fileName = "$title.pdf",
            thumbnailUri = DocumentCardBFixtures.pageImage(context, index % 6),
            createdAt = DocumentCardBFixtures.BASE_MILLIS - id * 60_000L,
            pageCount = 2 + index % 4,
            folderId = folderId,
            ocrStatus = OcrStatus.DONE,
            isFavorite = index == 5
        )
    }

    /** As on sheet R3, only the water bill carries a due date. */
    private fun reminder() = DocumentReminder(
        reminderId = "synthetic-2",
        documentId = 2L,
        title = R3[1].first,
        dueDate = "2026-12-20",
        reminderOption = DocumentReminderOption.NONE,
        source = DocumentReminderSource.MANUAL,
        createdAt = 1L,
        updatedAt = 1L
    )

    private class Cell(val mode: ThemeMode, val locale: String, val scale: Float) {
        val label: String
            get() = "${mode.name.lowercase()}_${locale.substringBefore('-')}_fs${Math.round(scale * 100)}"
    }

    private companion object {
        const val START = "start"
        const val DOCUMENTS = "documents"
        const val UNFILED_LIST = "documents/unassigned"

        val FOLDERS = listOf(
            FolderItem(1L, "Dom", 1L),
            FolderItem(2L, "Finanse", 2L),
            FolderItem(3L, "Auto", 3L),
            FolderItem(4L, "Zdrowie", 4L),
            FolderItem(5L, "Praca", 5L)
        )

        /** Sheet R3: title and folder id (null = unfiled), newest first. */
        val R3: List<Pair<String, Long?>> = listOf(
            "Umowa najmu – mieszkanie" to 1L,
            "Rachunek za wodę – październik" to 2L,
            "Protokół zdawczo-odbiorczy" to 5L,
            "Ubezpieczenie mieszkania" to 3L,
            "Faktura 11/2026 – prąd" to 4L,
            "Akt notarialny" to null
        )

        val CELLS = listOf(
            Cell(ThemeMode.LIGHT, "pl-PL", 1f),
            Cell(ThemeMode.DARK, "pl-PL", 1f),
            Cell(ThemeMode.LIGHT, "de-DE", 1f),
            Cell(ThemeMode.LIGHT, "pl-PL", 1.5f),
            Cell(ThemeMode.LIGHT, "pl-PL", 2f),
            Cell(ThemeMode.LIGHT, "de-DE", 2f)
        )
    }
}
