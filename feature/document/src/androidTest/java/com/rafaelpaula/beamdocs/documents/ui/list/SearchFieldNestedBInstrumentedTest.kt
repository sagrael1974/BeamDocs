package com.rafaelpaula.beamdocs.documents.ui.list

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.list.components.SearchTopAppBar
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import kotlin.math.abs
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The nested search field in Redesign B (P2-AC2, F31): a folder's interior, opened through the production
 * Dokumenty route, and a nested document list's search bar (`BeamScreen.DocumentList`) draw the same 60 dp
 * pill as the overlay, light and dark: 1 dp outline at rest, 2 dp focused, a 48 dp arrow target 8 dp in;
 * on the nested list, with a query, also the 48 dp clear target 6 dp before the end and its visible circle.
 * Expected colours are written out from `docs/design.md` (`redesignB`). Synthetic names only.
 */
@RunWith(AndroidJUnit4::class)
class SearchFieldNestedBInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = StartReturnScene(composeRule)
    private var mode by mutableStateOf(ThemeMode.LIGHT)
    private var nestedQuery by mutableStateOf("")
    private lateinit var focusManager: FocusManager
    private val density: Float get() = composeRule.density.density

    @After
    fun tearDown() = scene.tearDown()

    @Test
    fun aFolderInteriorSearchIsTheBPillInBothModes() {
        scene.start(
            items = listOf(viewModelTestDocument(id = 2L, thumbnailRef = null, folderId = 7L)),
            folders = FakeFoldersRepository(MutableStateFlow(listOf(FolderItem(7L, FOLDER, 1L))))
        ) {
            focusManager = LocalFocusManager.current
            Themed(BeamScreen.Folders) {
                scene.ProductionBindingRoute(
                    entry = DocumentsRouteEntry(DocumentsTopLevelMode.Folders),
                    isCurrentBackStackEntry = true
                )
            }
        }
        scene.settle()
        composeRule.onNodeWithTag(DocumentListTestTags.SegmentFolders).performClick()
        scene.settle()
        composeRule.onAllNodesWithText(FOLDER).onFirst().performClick()
        scene.settle()
        composeRule.onNodeWithContentDescription(string(R.string.search_documents_pro)).performClick()
        scene.settle()
        // The folder's query runs through the route's view model; the X and its circle are asserted on the nested list.
        assertBPillInBothModes("folder interior", withClear = false)
    }

    @Test
    fun aNestedDocumentListSearchIsTheBPillInBothModes() {
        nestedQuery = "Synthetic"
        composeRule.setContent {
            focusManager = LocalFocusManager.current
            Themed(BeamScreen.DocumentList) {
                SearchTopAppBar(query = nestedQuery, onQueryChange = { nestedQuery = it }, placeholder = "Search",
                    openRequestVersion = 1, onFocusChanged = {}, onClose = {}
                )
            }
        }
        composeRule.waitForIdle()
        assertBPillInBothModes("nested list", withClear = true)
    }

    private fun assertBPillInBothModes(label: String, withClear: Boolean) {
        listOf(ThemeMode.LIGHT to B_LIGHT, ThemeMode.DARK to B_DARK).forEach { (chosen, b) ->
            update { mode = chosen }
            composeRule.runOnUiThread { focusManager.clearFocus() }
            composeRule.waitForIdle()
            assertField("$label $chosen at rest", b, outline = 1f, withClear)
            composeRule.onNodeWithTag(DocumentListTestTags.SearchField).performClick()
            composeRule.waitForIdle()
            assertField("$label $chosen focused", b, outline = 2f, withClear)
        }
    }

    private fun assertField(label: String, b: Roles, outline: Float, withClear: Boolean) {
        val field = bounds(DocumentListTestTags.SearchField)
        assertTrue("$label height ${field.height / density}", field.height >= 60.dp.px - 1)
        val arrow = composeRule.onNodeWithContentDescription(string(R.string.cd_search_close)).fetchSemanticsNode().boundsInRoot
        assertTrue("$label arrow target", arrow.width >= 48.dp.px - 1 && arrow.height >= 48.dp.px - 1)
        assertEquals("$label arrow inset", 8f, (arrow.left - field.left) / density, 0.6f)
        val image = capture()
        if (withClear) {
            val clear = composeRule.onNodeWithContentDescription(string(R.string.cd_search_clear)).fetchSemanticsNode().boundsInRoot
            assertTrue("$label clear target", clear.width >= 48.dp.px - 1 && clear.height >= 48.dp.px - 1)
            assertEquals("$label X inset", 6f, (field.right - clear.right) / density, 0.6f)
            assertPixel("$label clear circle", b.surfaceVariant, image, clear.center.x + 11.dp.px, clear.center.y)
        }
        // The outline at the pill's left end, on its centre line: the run of pixels that are not the field's surface.
        var x = field.left.toInt()
        while (x < field.center.x && distance(image.getPixel(x, field.center.y.toInt()), b.surface.toArgb()) > 16) x++
        val measured = (x - field.left) / density
        assertEquals("$label outline ${"%.2f".format(measured)} dp", outline, measured, 0.75f)
    }

    @Composable
    private fun Themed(screen: BeamScreen, content: @Composable () -> Unit) {
        ScannerAppTheme(themeMode = mode) {
            Box(modifier = Modifier.size(width = 360.dp, height = 760.dp)) {
                BeamScreenTheme(screen) { content() }
            }
        }
    }

    private fun update(block: () -> Unit) {
        composeRule.runOnIdle(block)
        composeRule.waitForIdle()
    }

    private fun bounds(tag: String): Rect = composeRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    private fun capture(): Bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()

    private fun distance(actual: Int, want: Int): Int =
        listOf(16, 8, 0).maxOf { shift -> abs((actual shr shift and 0xFF) - (want shr shift and 0xFF)) }

    private fun assertPixel(label: String, expected: Color, image: Bitmap, x: Float, y: Float) {
        val actual = image.getPixel(x.toInt(), y.toInt())
        assertTrue("$label: #%06X, expected #%06X".format(actual and 0xFFFFFF, expected.toArgb() and 0xFFFFFF),
            distance(actual, expected.toArgb()) <= 2)
    }

    private fun string(id: Int): String = composeRule.activity.getString(id)

    private val Dp.px: Float get() = value * density

    private class Roles(val surface: Color, val surfaceVariant: Color)

    private companion object {
        const val FOLDER = "Synthetic Alpha"

        /** `redesignB` surface and surface-variant, written out from `docs/design.md`. */
        val B_LIGHT = Roles(Color(0xFFFFFFFF), Color(0xFFE6EBF5))
        val B_DARK = Roles(Color(0xFF151924), Color(0xFF1B2030))
    }
}
