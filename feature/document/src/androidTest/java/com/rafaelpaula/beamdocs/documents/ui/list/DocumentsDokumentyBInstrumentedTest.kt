package com.rafaelpaula.beamdocs.documents.ui.list

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.ui.contract.folders.folderVisualsOf
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.abs
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The Dokumenty tab in Redesign B, today's layout (S3-B1, AC2, AC4, AC5): the production
 * `DocumentsRoute` binding of the Dokumenty entry inside its `BeamScreenTheme(BeamScreen.Folders)`
 * under a root theme in the Quiet Professional default, over the in-memory fakes. Emulator
 * `BeamDocs_D1` only, synthetic documents and folders. Every expected colour is a hex literal from
 * `docs/design.md` (`redesignB`, the page under Search included), never read from the
 * registry or a palette.
 *
 * Points, light and dark: the page background below the content in each state (both segments, the
 * folder hub, a folder's documents, loading, the empty states, the filtered-empty state and the
 * error state); the fill of a selected row; the on-surface ink of a document title; a
 * folder tile's name in its folder tone (the one value read from `BeamFolderTone`); the tonal pill
 * of the filtered-empty state ("show all"); the error state's
 * retry button; and the Search overlay over Dokumenty, which renders Redesign B since `szukaj-b-screen`. The overlay's
 * visibility report (`onSearchOverlayChanged`) is not wired by this scene: the app's Dokumenty
 * destination wires it (`DocumentListDestinations.kt`, szukaj-b P1) and Start's report test covers the
 * host file `DocumentsSearchOverlayHost.kt`.
 */
@RunWith(AndroidJUnit4::class)
class DocumentsDokumentyBInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = StartReturnScene(composeRule)
    private var mode by mutableStateOf(ThemeMode.LIGHT)
    private var alphaInk = Color.Unspecified
    private val density: Float get() = composeRule.density.density

    @After
    fun tearDown() = scene.tearDown()

    @Test
    fun theAllSegmentIsRedesignBInBothModes() {
        show()
        MODES.forEach { (chosen, dark) ->
            update { mode = chosen }
            val b = if (dark) B_DARK else B_LIGHT
            assertPage("$chosen all segment page", b)
            val root = composeRule.onRoot()
            assertTrue("$chosen document title in on-surface", contains(root, b.onSurface))
            val selectedFill = lerp(b.surface, b.selectedContainer, 0.5f)
            val before = count(root, selectedFill, tolerance = 2)

            composeRule.onNodeWithTag(DocumentListTestTags.card(6L)).performTouchInput { longClick() }
            scene.settle()
            val after = count(root, selectedFill, tolerance = 2)
            assertTrue("$chosen selected row fill ${hex(selectedFill.toArgb())}: $before -> $after pixels", after > before + 2_000)
            // A tap on the selected row clears the selection (the last one leaves selection mode).
            composeRule.onNodeWithTag(DocumentListTestTags.card(6L)).performClick()
            scene.settle()
        }
    }

    @Test
    fun theHubAndAFolderDrillDownAreRedesignBInBothModes() {
        show()
        composeRule.onNodeWithTag(DocumentListTestTags.SegmentFolders).performClick()
        scene.settle()
        MODES.forEach { (chosen, dark) ->
            update { mode = chosen }
            val b = if (dark) B_DARK else B_LIGHT
            assertPage("$chosen hub page", b)
            val folder = composeRule.onAllNodesWithText(FOLDER_ALPHA).onFirst()
            // A tile writes its name in its own folder colour since the folder tiles in B (S3-B3).
            assertTrue("$chosen folder name in the tile's ink", contains(folder, alphaInk))
        }
        composeRule.onAllNodesWithText(FOLDER_ALPHA).onFirst().performClick()
        scene.settle()
        MODES.forEach { (chosen, dark) ->
            update { mode = chosen }
            val b = if (dark) B_DARK else B_LIGHT
            assertPage("$chosen drill-down page", b)
            assertTrue("$chosen drill-down row title", contains(composeRule.onNodeWithTag(DocumentListTestTags.card(2L)), b.onSurface))
        }
    }

    @Test
    fun noDocumentsAndNoFoldersAreRedesignB() {
        show(items = emptyList(), folders = emptyList())
        MODES.forEach { (chosen, dark) ->
            update { mode = chosen }
            val b = if (dark) B_DARK else B_LIGHT
            assertPage("$chosen no documents", b)
            composeRule.onNodeWithTag(DocumentListTestTags.SegmentFolders).performClick()
            scene.settle()
            assertPage("$chosen no folders", b)
            composeRule.onNodeWithTag(DocumentListTestTags.SegmentAll).performClick()
            scene.settle()
        }
    }

    @Test
    fun aFilteredEmptyResultOffersItsWayOutAsATonalPill() {
        show(items = seed().map { it.copy(isFavorite = false) })
        composeRule.onNodeWithTag(DocumentListTestTags.chip(DocumentsChip.Important.name)).performClick()
        scene.settle()
        MODES.forEach { (chosen, dark) ->
            update { mode = chosen }
            val b = if (dark) B_DARK else B_LIGHT
            composeRule.onNodeWithTag(DocumentListTestTags.FilterEmpty).assertExists()
            assertPage("$chosen filtered-empty page", b)
            val pill = composeRule.onNodeWithText(string(R.string.documents_filter_show_all))
            assertTrue("$chosen show all fill", contains(pill, b.primaryContainer))
            assertTrue("$chosen show all in ${hex(b.onPrimaryContainer.toArgb())}", contains(pill, b.onPrimaryContainer))
        }
    }

    @Test
    fun theLoadingStateIsRedesignB() {
        show(librarySource = flow { awaitCancellation() })
        MODES.forEach { (chosen, dark) ->
            update { mode = chosen }
            assertPage("$chosen loading page", if (dark) B_DARK else B_LIGHT)
        }
    }

    @Test
    fun theErrorStateIsRedesignB() {
        val failing = MutableStateFlow<List<DocumentItem>?>(seed())
        show(librarySource = failing.map { it ?: throw IOException("synthetic read failure") })
        failing.value = null
        scene.settle()
        MODES.forEach { (chosen, dark) ->
            update { mode = chosen }
            val b = if (dark) B_DARK else B_LIGHT
            val retry = composeRule.onNodeWithText(string(R.string.retry))
            assertPage("$chosen error page", b)
            val bounds = retry.fetchSemanticsNode().boundsInRoot
            assertPixel("$chosen retry button", b.primary, capture(), bounds.left + 6.dp.px, bounds.center.y)
        }
    }

    @Test
    fun searchOverDokumentyRendersRedesignB() {
        show(folderSearch = true)
        composeRule.onNodeWithTag(DocumentListTestTags.SegmentFolders).performClick()
        scene.settle()
        MODES.forEach { (chosen, dark) ->
            update { mode = chosen }
            composeRule.onNodeWithContentDescription(string(R.string.folder_search_placeholder)).performClick()
            scene.settle()
            composeRule.onNodeWithTag(DocumentListTestTags.SearchOverlay).assertExists()
            composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
            scene.settle()
            val overlay = composeRule.onNodeWithTag(DocumentListTestTags.SearchOverlay).fetchSemanticsNode().boundsInRoot
            // Search renders Redesign B since `szukaj-b-screen` (2026-12-17).
            val expected = if (dark) B_PAGE_DARK else B_PAGE_LIGHT
            assertPixel("$chosen overlay background", expected, capture(), overlay.center.x, overlay.bottom - 24.dp.px)
            composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
            scene.settle()
            assertEquals(
                "$chosen overlay closed",
                0,
                composeRule.onAllNodesWithTag(DocumentListTestTags.SearchOverlay).fetchSemanticsNodes().size
            )
        }
    }

    private fun show(
        items: List<DocumentItem> = seed(),
        folders: List<FolderItem> = FOLDERS_SEED,
        folderSearch: Boolean = false,
        librarySource: Flow<List<DocumentItem>>? = null
    ) {
        scene.start(
            items = items,
            folders = FakeFoldersRepository(MutableStateFlow(folders)),
            folderSearch = folderSearch
        ) {
            ScannerAppTheme(themeMode = mode) {
                Box(modifier = Modifier.size(width = 360.dp, height = SCENE_HEIGHT)) {
                    BeamScreenTheme(BeamScreen.Folders) {
                        alphaInk = folderVisualsOf(FOLDER_ALPHA_ID, FOLDER_ALPHA).tone.content
                        scene.ProductionBindingRoute(
                            entry = DocumentsRouteEntry(DocumentsTopLevelMode.Folders),
                            isCurrentBackStackEntry = true
                        )
                    }
                }
            }
        }
        librarySource?.let { scene.repository.librarySource = it }
        scene.settle()
    }

    private fun update(block: () -> Unit) {
        composeRule.runOnIdle(block)
        scene.settle()
    }

    /** The page below the content: the left margin 24 dp above the bottom edge is the page background. */
    private fun assertPage(label: String, b: Roles) {
        val image = capture()
        assertPixel(label, b.background, image, 2.dp.px, (SCENE_HEIGHT - 24.dp).px)
    }

    private fun capture(): Bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()

    private fun contains(node: SemanticsNodeInteraction, color: Color, tolerance: Int = 0): Boolean {
        val image = node.captureToImage().asAndroidBitmap()
        val wanted = color.toArgb()
        for (y in 0 until image.height) for (x in 0 until image.width) if (distance(image.getPixel(x, y), wanted) <= tolerance) return true
        return false
    }

    private fun count(node: SemanticsNodeInteraction, color: Color, tolerance: Int): Int {
        val image = node.captureToImage().asAndroidBitmap()
        val wanted = color.toArgb()
        var found = 0
        for (y in 0 until image.height) for (x in 0 until image.width) if (distance(image.getPixel(x, y), wanted) <= tolerance) found++
        return found
    }

    private fun distance(actual: Int, want: Int): Int =
        listOf(16, 8, 0).maxOf { shift -> abs((actual shr shift and 0xFF) - (want shr shift and 0xFF)) }

    private fun assertPixel(label: String, expected: Color, image: Bitmap, x: Float, y: Float, tolerance: Int = 0) {
        val actual = image.getPixel(x.toInt(), y.toInt())
        assertTrue("$label: ${hex(actual)}, expected ${hex(expected.toArgb())}", distance(actual, expected.toArgb()) <= tolerance)
    }

    private fun hex(argb: Int): String = "#%06X".format(argb and 0xFFFFFF)

    private fun string(id: Int): String = composeRule.activity.getString(id)

    private val Dp.px: Float get() = value * density

    private class Roles(
        val background: Color,
        val surface: Color,
        val selectedContainer: Color,
        val onSurface: Color,
        val primary: Color,
        val primaryContainer: Color,
        val onPrimaryContainer: Color
    )

    private companion object {
        val MODES = listOf(ThemeMode.LIGHT to false, ThemeMode.DARK to true)
        const val FOLDER_ALPHA = "Synthetic Alpha"
        const val FOLDER_ALPHA_ID = 7L
        val SCENE_HEIGHT = 760.dp
        val DAY: LocalDate = LocalDate.of(2026, 9, 15)
        val FOLDERS_SEED = listOf(FolderItem(FOLDER_ALPHA_ID, FOLDER_ALPHA, 1L), FolderItem(8L, "Synthetic Beta", 2L))

        val B_LIGHT = Roles(
            background = Color(0xFFF2F5FC), surface = Color(0xFFFFFFFF), selectedContainer = Color(0xFFD6E2FF),
            onSurface = Color(0xFF0B1530), primary = Color(0xFF1D4ED8),
            primaryContainer = Color(0xFFD6E2FF), onPrimaryContainer = Color(0xFF0F2B80)
        )
        val B_DARK = Roles(
            background = Color(0xFF0C0F17), surface = Color(0xFF151924), selectedContainer = Color(0xFF1E2C57),
            onSurface = Color(0xFFE8EBF2), primary = Color(0xFF3D6BF0),
            primaryContainer = Color(0xFF1E2C57), onPrimaryContainer = Color(0xFFC9D6F2)
        )

        /** Redesign B `background` (light and dark) in `docs/design.md`, the page under Search. */
        val B_PAGE_LIGHT = Color(0xFFF2F5FC)
        val B_PAGE_DARK = Color(0xFF0C0F17)


        /** 1 and 3 unfiled, 1 and 2 important; 2, 4 and 5 in Alpha. */
        fun seed(): List<DocumentItem> = listOf(
            document(1L, isFavorite = true),
            document(2L, folderId = 7L, isFavorite = true),
            document(3L),
            document(4L, folderId = 7L),
            document(5L, folderId = 7L),
            document(6L, folderId = 8L)
        )

        fun document(id: Long, folderId: Long? = null, isFavorite: Boolean = false): DocumentItem =
            viewModelTestDocument(id = id, thumbnailRef = null, folderId = folderId, isFavorite = isFavorite)
                .copy(createdAt = DAY.atTime(8, 0).toInstant(ZoneOffset.UTC).toEpochMilli() + id)
    }
}
