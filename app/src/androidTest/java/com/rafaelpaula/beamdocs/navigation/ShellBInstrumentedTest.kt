package com.rafaelpaula.beamdocs.navigation

import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import com.rafaelpaula.beamdocs.core.ui.theme.AppFontFamily
import androidx.compose.ui.test.onAllNodesWithText
import androidx.core.view.WindowCompat
import androidx.test.espresso.Espresso
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSelectionChrome
import com.rafaelpaula.beamdocs.documents.ui.contract.SelectionBarPillTag
import java.util.Locale
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R as CoreUiR
import kotlin.math.abs
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * AC5/AC6 of slice 2.3a: the shell renders Redesign B on every tab - over Start in B and over a
 * Quiet Professional destination such as Folders - against literals of the `redesignB` group
 * (`docs/design.md`): band, pill, indicator, tab content, Scan and the shell snackbar, light and
 * dark. The destination under it keeps its own design, and entering or leaving the shell's theme
 * writes nothing to the window. Detail's dock and the rail keep their Quiet Professional literals
 * (`DetailBottomSlotInstrumentedTest`, `NavigationRailInstrumentedTest`).
 *
 * AC4 of slice 2.3b: the selection bar in the slot renders B too - its pill in
 * `bottom-nav-container`, icons and labels in `selection-bar-content`, no fill behind an action at
 * rest - and its More sheet the dialogs' container (white / `surface-raised`), `on-surface` title in the B
 * `title-medium` type (16/22, weight 700, letter spacing 0) and `error` Delete.
 */
@RunWith(AndroidJUnit4::class)
class ShellBInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = ShellScene()

    private class Literals(
        val band: Color,
        val pill: Color,
        val indicator: Color,
        val inactive: Color,
        val fab: Color,
        val snackbar: Color,
        val message: Color,
        val action: Color,
        val qpPage: Color,
        val bPage: Color
    )

    private val light = Literals(
        band = Color(0xFFF2F5FC), pill = Color(0xFF0B1640), indicator = Color(0xFF4F8BFF),
        inactive = Color(0xFFA9B8E6), fab = Color(0xFF1D4ED8), snackbar = Color(0xFF0B1640),
        message = Color(0xFFFFFFFF), action = Color(0xFF4F8BFF), qpPage = Color(0xFFF5F7FA), bPage = Color(0xFFF2F5FC)
    )

    private val dark = Literals(
        band = Color(0xFF0C0F17), pill = Color(0xFF121726), indicator = Color(0xFF4A66AE),
        inactive = Color(0xFFA7AEC2), fab = Color(0xFF3D6BF0), snackbar = Color(0xFFE8EBF2),
        message = Color(0xFF0B1530), action = Color(0xFF1D4ED8), qpPage = Color(0xFF090D12), bPage = Color(0xFF0C0F17)
    )

    @Test
    fun lightShellIsRedesignBOverStart() = assertShell(ThemeMode.LIGHT, contentInB = true, light)

    @Test
    fun lightShellIsRedesignBOverAQuietProfessionalTab() = assertShell(ThemeMode.LIGHT, contentInB = false, light)

    @Test
    fun darkShellIsRedesignBOverStart() = assertShell(ThemeMode.DARK, contentInB = true, dark)

    @Test
    fun darkShellIsRedesignBOverAQuietProfessionalTab() = assertShell(ThemeMode.DARK, contentInB = false, dark)

    private class SelectionLiterals(val pill: Color, val ink: Color, val sheet: Color, val title: Color, val delete: Color)

    private val selectionLight = SelectionLiterals(
        pill = Color(0xFF0B1640), ink = Color(0xFFD6E2FF), sheet = Color(0xFFFFFFFF),
        title = Color(0xFF0B1530), delete = Color(0xFFB3261E)
    )

    private val selectionDark = SelectionLiterals(
        pill = Color(0xFF121726), ink = Color(0xFFC9D6F2), sheet = Color(0xFF1B2030),
        title = Color(0xFFE8EBF2), delete = Color(0xFFF2B8B5)
    )

    @Test
    fun lightSelectionBarIsRedesignBOverStart() = assertSelectionBar(ThemeMode.LIGHT, contentInB = true, selectionLight)

    @Test
    fun lightSelectionBarIsRedesignBOverAQuietProfessionalTab() =
        assertSelectionBar(ThemeMode.LIGHT, contentInB = false, selectionLight)

    @Test
    fun darkSelectionBarIsRedesignBOverStart() = assertSelectionBar(ThemeMode.DARK, contentInB = true, selectionDark)

    @Test
    fun darkSelectionBarIsRedesignBOverAQuietProfessionalTab() =
        assertSelectionBar(ThemeMode.DARK, contentInB = false, selectionDark)

    private fun assertSelectionBar(mode: ThemeMode, contentInB: Boolean, expected: SelectionLiterals) {
        scene.themeMode = mode
        scene.contentInB = contentInB
        scene.config.value = ShellConfig(locale = Locale.forLanguageTag("pl"))
        scene.selection.value = DocumentSelectionChrome(selectedCount = 1, onClear = {}, onMove = {}, onShare = {}, onDelete = {})
        composeRule.setContent { ShellOverList(scene) }
        composeRule.waitForIdle()
        val case = "$mode ${if (contentInB) "Start in B" else "Folders in QP"} selection"
        val pill = composeRule.onNodeWithTag(SelectionBarPillTag).getUnclippedBoundsInRoot()
        val pixels = composeRule.onRoot().captureToImage().toPixelMap()
        val context = configuredContext(composeRule.activity, scene.config.value)
        val actions = listOf(
            CoreUiR.string.cd_bulk_share to CoreUiR.string.bulk_action_share,
            CoreUiR.string.bulk_action_move to CoreUiR.string.bulk_action_move_short,
            CoreUiR.string.cd_bulk_more to CoreUiR.string.bulk_action_more
        ).map { (name, label) -> context.getString(name) to context.getString(label) }
        with(composeRule.density) {
            pixels.assertNear("$case pill", expected.pill, (pill.left + 4.dp).roundToPx(), ((pill.top + pill.bottom) / 2).roundToPx())
            actions.forEach { (name, label) ->
                val button = composeRule.onNodeWithContentDescription(name).getUnclippedBoundsInRoot()
                pixels.assertNear(
                    "$case no fill behind $label", expected.pill,
                    (button.left + 3.dp).roundToPx(), ((button.top + button.bottom) / 2).roundToPx()
                )
                val text = composeRule.onNodeWithText(label, useUnmergedTree = true).fetchSemanticsNode()
                assertEquals("$case $label ink", expected.ink, text.textLayout().layoutInput.style.color)
                val icon = pixels.farthestFrom(
                    expected.pill,
                    xs = ((button.left + button.right) / 2 - 12.dp).roundToPx()..((button.left + button.right) / 2 + 12.dp).roundToPx(),
                    ys = button.top.roundToPx() until text.boundsInRoot.top.toInt()
                )
                assertColorNear("$case $label icon ink", expected.ink, icon)
            }
        }
        composeRule.onNodeWithContentDescription(actions.last().first).performClick()
        composeRule.waitForIdle()
        // The sheet's window takes the activity's own context and language, as in the app.
        val title = composeRule.onNodeWithText(composeRule.activity.getString(CoreUiR.string.bulk_selection_caption), useUnmergedTree = true)
            .fetchSemanticsNode()
        val titleStyle = title.textLayout().layoutInput.style
        assertEquals("$case sheet title", expected.title, titleStyle.color)
        assertEquals("$case sheet title size", 16.sp, titleStyle.fontSize)
        assertEquals("$case sheet title line height", 22.sp, titleStyle.lineHeight)
        assertEquals("$case sheet title weight", FontWeight(700), titleStyle.fontWeight)
        assertEquals("$case sheet title letter spacing", 0.sp, titleStyle.letterSpacing)
        assertEquals("$case sheet title font family", AppFontFamily, titleStyle.fontFamily)
        val deleteLabel = composeRule.activity.getString(CoreUiR.string.bulk_action_delete)
        val delete = composeRule.onNodeWithText(deleteLabel, useUnmergedTree = true).fetchSemanticsNode()
        assertEquals("$case Delete", expected.delete, delete.textLayout().layoutInput.style.color)
        val row = composeRule.onNodeWithText(deleteLabel).captureToImage().toPixelMap()
        assertColorNear("$case sheet container", expected.sheet, row[2, 2])
        Espresso.pressBack()
        composeRule.waitForIdle()
        assertTrue("$case sheet closed", composeRule.onAllNodesWithText(deleteLabel).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun theShellThemeWritesNothingToTheWindow() {
        // The reference is read before the shell's theme first mounts, so a write on its first
        // composition shows too.
        scene.shellPresent.value = false
        composeRule.setContent { ShellOverList(scene) }
        composeRule.waitForIdle()
        val before = windowState()
        composeRule.runOnIdle { scene.shellPresent.value = true }
        composeRule.waitForIdle()
        assertEquals("with the shell", before, windowState())
        composeRule.runOnIdle { scene.shellPresent.value = false }
        composeRule.waitForIdle()
        assertEquals("without the shell again", before, windowState())
        composeRule.runOnIdle { scene.shellPresent.value = true }
        composeRule.waitForIdle()
        assertEquals("with the shell again", before, windowState())
    }

    private fun windowState(): Triple<Int, Boolean, Boolean> = composeRule.runOnIdle {
        val window = composeRule.activity.window
        @Suppress("DEPRECATION")
        val statusBar = window.statusBarColor
        val lightIcons = WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars
        val secure = window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0
        Triple(statusBar, lightIcons, secure)
    }

    private fun assertShell(mode: ThemeMode, contentInB: Boolean, expected: Literals) {
        scene.themeMode = mode
        scene.contentInB = contentInB
        scene.selected.value = if (contentInB) BottomDestination.Start else BottomDestination.Folders
        composeRule.setContent { ShellOverList(scene) }
        // At the end of the list its end padding shows the destination's own page.
        composeRule.onNodeWithTag(ShellListTag).performScrollToIndex(ShellRowCount - 1)
        composeRule.waitForIdle()
        val case = "$mode ${if (contentInB) "Start in B" else "Folders in QP"}"
        val shell = rect(composeRule.onNodeWithTag(BottomShellTag).getUnclippedBoundsInRoot())
        val pill = rect(composeRule.onNodeWithTag(ShellNavPillTag).getUnclippedBoundsInRoot())
        val indicator = rect(composeRule.onNodeWithTag(BottomNavIndicatorTag, useUnmergedTree = true).getUnclippedBoundsInRoot())
        val scan = rect(
            composeRule.onNodeWithContentDescription(composeRule.activity.getString(CoreUiR.string.cd_scan_fab))
                .getUnclippedBoundsInRoot()
        )
        val list = rect(composeRule.onNodeWithTag(ShellListTag).getUnclippedBoundsInRoot())
        val pixels = composeRule.onRoot().captureToImage().toPixelMap()
        with(composeRule.density) {
            val midPill = ((pill.top + pill.bottom) / 2).roundToPx()
            pixels.assertNear("$case band", expected.band, (shell.left + 4.dp).roundToPx(), midPill)
            pixels.assertNear("$case band top", expected.band, (shell.left + 4.dp).roundToPx(), shell.top.roundToPx() + 1)
            pixels.assertNear("$case pill", expected.pill, (pill.left + 4.dp).roundToPx(), midPill)
            pixels.assertNear(
                "$case indicator", expected.indicator,
                (indicator.left + 4.dp).roundToPx(), ((indicator.top + indicator.bottom) / 2).roundToPx()
            )
            pixels.assertNear("$case Scan", expected.fab, (scan.left + 8.dp).roundToPx(), ((scan.top + scan.bottom) / 2).roundToPx())
            pixels.assertNear(
                "$case page under the shell", if (contentInB) expected.bPage else expected.qpPage,
                list.right.roundToPx() - 2, (shell.top - 6.dp).roundToPx()
            )
        }
        val labels = composeRule.onAllNodesWithTag(ShellNavLabelTag, useUnmergedTree = true).fetchSemanticsNodes()
            .map { it.textLayout().layoutInput.style.color }
        assertEquals("$case one selected label", 1, labels.count { it == Color.White })
        assertEquals("$case inactive labels", 3, labels.count { it == expected.inactive })
        assertSnackbar(case, expected)
    }

    private fun assertSnackbar(case: String, expected: Literals) {
        val result = CompletableDeferred<SnackbarResult>()
        CoroutineScope(Dispatchers.Main).launch {
            result.complete(scene.snackbar.showSnackbar("Moved", actionLabel = "Show", duration = SnackbarDuration.Indefinite))
        }
        composeRule.waitForIdle()
        val message = composeRule.onNodeWithText("Moved", useUnmergedTree = true).fetchSemanticsNode()
        val action = composeRule.onNodeWithText("Show", useUnmergedTree = true).fetchSemanticsNode()
        assertEquals("$case snackbar message", expected.message, message.textLayout().layoutInput.style.color)
        assertEquals("$case snackbar action", expected.action, action.textLayout().layoutInput.style.color)
        val pixels = composeRule.onRoot().captureToImage().toPixelMap()
        with(composeRule.density) {
            val bounds = message.boundsInRoot
            pixels.assertNear("$case snackbar container", expected.snackbar, bounds.left.toInt() - 6.dp.roundToPx(), bounds.center.y.toInt())
            val pill = composeRule.onNodeWithTag(ShellNavPillTag).getUnclippedBoundsInRoot()
            assertTrue("$case snackbar above the pill", bounds.bottom.toDp() <= pill.top)
        }
        composeRule.onNodeWithText("Show").performClick()
        composeRule.waitForIdle()
        assertTrue("$case action works", result.isCompleted)
    }

    private fun rect(bounds: DpRect): DpRect = bounds

    private fun PixelMap.assertNear(what: String, expected: Color, x: Int, y: Int) {
        val actual = this[x, y]
        val channels = listOf(expected.red to actual.red, expected.green to actual.green, expected.blue to actual.blue)
        assertTrue("$what at ($x, $y): expected $expected, was $actual", channels.all { (e, a) -> abs(e - a) <= 0.03f })
    }

    private fun assertColorNear(what: String, expected: Color, actual: Color) {
        val channels = listOf(expected.red to actual.red, expected.green to actual.green, expected.blue to actual.blue)
        assertTrue("$what: expected $expected, was $actual", channels.all { (e, a) -> abs(e - a) <= 0.03f })
    }

    /** The pixel in the region that differs most from [background]: the fully covered glyph ink. */
    private fun PixelMap.farthestFrom(background: Color, xs: IntRange, ys: IntRange): Color {
        fun distance(c: Color) = abs(c.red - background.red) + abs(c.green - background.green) + abs(c.blue - background.blue)
        return xs.flatMap { x -> ys.map { y -> this[x, y] } }.maxBy { distance(it) }
    }
}
