package com.rafaelpaula.beamdocs.navigation

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSelectionChrome
import com.rafaelpaula.beamdocs.core.ui.R as CoreUiR
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The fixed bottom shell in Redesign B (slice 2.3a): every destination ends above the slot, the
 * band is `bottom-shell-surface` without a line while a layer is on screen, Scan stands beside the
 * pill (A) or floats above it over the list (B/C) and the list ends clear of it, hiding Scan,
 * search or selection never moves the bar, the slot or the list, and the snackbar clears whatever
 * is actually shown.
 */
@RunWith(AndroidJUnit4::class)
class BottomShellSlotInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = ShellScene()

    private fun string(id: Int): String = composeRule.activity.getString(id)

    private fun shellBounds(): DpRect = composeRule.onNodeWithTag(BottomShellTag).getUnclippedBoundsInRoot()

    private fun listBounds(): DpRect = composeRule.onNodeWithTag(ShellListTag).getUnclippedBoundsInRoot()

    private fun scanBounds(): DpRect = composeRule
        .onNodeWithContentDescription(string(CoreUiR.string.cd_scan_fab))
        .getUnclippedBoundsInRoot()

    @Test
    fun listViewportEndsAboveTheTabs() {
        composeRule.setContent { ShellOverList(scene) }

        val shell = shellBounds()
        val list = listBounds()
        assertTrue("list bottom ${list.bottom} runs under shell top ${shell.top}", list.bottom <= shell.top + Tolerance)
    }

    private fun pillBounds(): DpRect = composeRule.onNodeWithTag(ShellNavPillTag).getUnclippedBoundsInRoot()

    @Test
    fun withScanBesideThePillTheLastRowEndsAGapAboveTheSlot() {
        composeRule.setContent { ShellOverList(scene) }
        composeRule.onNodeWithTag(ShellListTag).performScrollToIndex(ShellRowCount - 1)
        composeRule.waitForIdle()

        assertEquals(ShellBarVariant.ScanBeside, scene.anchor.barLayout?.variant)
        val lastRow = composeRule.onNodeWithTag(shellRowTag(ShellRowCount - 1)).getUnclippedBoundsInRoot()
        // The list adds only its own end gap; the slot height is never added a second time.
        assertEquals((shellBounds().top - BeamUi.shellListEndGap).value, lastRow.bottom.value, Tolerance.value)
        assertTrue("last row ${lastRow.bottom} over the pill ${pillBounds().top}", lastRow.bottom <= pillBounds().top)
        val scan = scanBounds()
        assertTrue("Scan $scan stands in the slot beside the pill", scan.top >= shellBounds().top - Tolerance)
    }

    @Test
    fun withScanAboveThePillTheLastRowScrollsFullyClearOfScan() {
        scene.config.value = ShellConfig(fontScale = 2f)
        composeRule.setContent { ShellOverList(scene) }
        composeRule.onNodeWithTag(ShellListTag).performScrollToIndex(ShellRowCount - 1)
        composeRule.waitForIdle()

        assertTrue(scene.anchor.barLayout?.scanBeside == false)
        val scan = scanBounds()
        val lastRow = composeRule.onNodeWithTag(shellRowTag(ShellRowCount - 1)).getUnclippedBoundsInRoot()
        assertEquals(
            "Scan stands 12 dp above the pill",
            BeamUi.shellFabAboveBar.value,
            (pillBounds().top - scan.bottom).value,
            Tolerance.value
        )
        assertTrue(
            "last row ${lastRow.bottom} must end at least 16 dp above Scan ${scan.top}",
            lastRow.bottom <= scan.top - BeamUi.shellListEndGap + Tolerance
        )
    }

    @Test
    fun swipeBesideScanScrollsTheList() {
        lateinit var listState: LazyListState
        scene.config.value = ShellConfig(fontScale = 2f)
        scene.listState = { rememberLazyListState().also { listState = it } }
        composeRule.setContent { ShellOverList(scene) }
        val scan = scanBounds()
        val shell = shellBounds()

        composeRule.onRoot().performTouchInput {
            val start = Offset((shell.left + 24.dp).toPx(), ((scan.top + scan.bottom) / 2).toPx())
            swipe(start = start, end = Offset(start.x, start.y - 400.dp.toPx()), durationMillis = 250)
        }
        composeRule.waitForIdle()

        assertTrue(
            "a swipe beside Scan did not reach the list",
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0
        )
    }

    @Test
    fun hidingScanSearchOrSelectionKeepsTheBarTheSlotAndTheListEnd() {
        composeRule.setContent { ShellOverList(scene) }
        composeRule.waitForIdle()
        val pill = pillBounds()
        val shell = shellBounds()
        val list = listBounds()
        val layout = scene.anchor.barLayout

        listOf<() -> Unit>(
            { scene.scanShown.value = false },
            { scene.selected.value = BottomDestination.Settings },
            { scene.selection.value = selectionChrome(mutableIntStateOf(0)) },
            { scene.selection.value = null; scene.normalShellVisible.value = false }
        ).forEach { change ->
            composeRule.runOnIdle(change)
            composeRule.waitForIdle()
            assertEquals(shell, shellBounds())
            assertEquals(list, listBounds())
            assertEquals(layout, scene.anchor.barLayout)
        }
        composeRule.runOnIdle { scene.normalShellVisible.value = true }
        composeRule.waitForIdle()
        assertEquals(pill, pillBounds())
    }

    /** szukaj-b P1-AC3: Search opening and closing over Dokumenty leaves the slot and the list in place. */
    @Test
    fun searchOverDokumentyKeepsTheSlotAndTheListEnd() {
        scene.selected.value = BottomDestination.Folders
        composeRule.setContent { ShellOverList(scene) }
        composeRule.waitForIdle()
        val pill = pillBounds()
        val shell = shellBounds()
        val list = listBounds()

        listOf(false, true).forEach { shellVisible ->
            composeRule.runOnIdle { scene.normalShellVisible.value = shellVisible }
            composeRule.waitForIdle()
            assertEquals("slot, tabs shown $shellVisible", shell, shellBounds())
            assertEquals("list, tabs shown $shellVisible", list, listBounds())
        }
        assertEquals(pill, pillBounds())
    }

    @Test
    fun selectionSwapKeepsTheSlotAndTheViewportStill() {
        composeRule.setContent { ShellOverList(scene) }
        val shellBefore = shellBounds()
        val listBefore = listBounds()

        composeRule.runOnIdle { scene.selection.value = selectionChrome(mutableIntStateOf(0)) }
        composeRule.waitForIdle()
        assertEquals(shellBefore, shellBounds())
        assertEquals(listBefore, listBounds())

        composeRule.runOnIdle { scene.selection.value = null }
        composeRule.waitForIdle()
        assertEquals(shellBefore, shellBounds())
        assertEquals(listBefore, listBounds())
    }

    @Test
    fun lightBandAndNavigationInsetUseTheShellSurfaceWithoutTopLineThroughSelectionSwap() {
        assertBand(ThemeMode.LIGHT, BandLight)
    }

    @Test
    fun darkBandAndNavigationInsetUseTheShellSurfaceWithoutTopLineThroughSelectionSwap() {
        val originalContrastEnforcement = composeRule.activity.window.isNavigationBarContrastEnforced
        assertBand(ThemeMode.DARK, BandDark)
        composeRule.runOnIdle { scene.normalShellVisible.value = false; scene.selection.value = null }
        composeRule.waitForIdle()
        assertEquals(originalContrastEnforcement, composeRule.activity.window.isNavigationBarContrastEnforced)
    }

    private fun assertBand(mode: ThemeMode, band: Color) {
        scene.themeMode = mode
        composeRule.setContent { ShellOverList(scene) }
        composeRule.waitForIdle()
        val shellBefore = shellBounds()
        val listBefore = listBounds()

        fun assertSurface() {
            val shell = shellBounds()
            val pixels = composeRule.onRoot().captureToImage().toPixelMap()
            with(composeRule.density) {
                val x = (shell.left + 4.dp).roundToPx()
                val top = shell.top.roundToPx()
                (0..3).forEach { dy -> assertColorNear("$mode band top row $dy", band, pixels[x, top + dy]) }
                assertColorNear("$mode band beside the bar", band, pixels[x, (shell.bottom - 40.dp).roundToPx()])
                assertColorNear("$mode navigation inset", band, pixels[x, pixels.height - 2])
            }
        }

        assertSurface()
        if (mode == ThemeMode.DARK) assertEquals(false, composeRule.activity.window.isNavigationBarContrastEnforced)
        composeRule.runOnIdle { scene.selection.value = selectionChrome(mutableIntStateOf(0)) }
        composeRule.waitForIdle()
        assertEquals(shellBefore, shellBounds())
        assertEquals(listBefore, listBounds())
        assertSurface()
    }

    @Test
    fun slotWithoutALiveLayerKeepsItsHeightAndPaintsNothing() {
        composeRule.setContent { ShellOverList(scene) }
        val shellBefore = shellBounds()

        // Full-screen search: the normal shell and Scan step aside and no selection is active.
        composeRule.runOnIdle { scene.normalShellVisible.value = false }
        composeRule.waitForIdle()

        assertEquals("the list must not jump when search hides the shell", shellBefore, shellBounds())
        assertEquals(0, composeRule.accessibleTabCount())
        composeRule.assertNoAccessibleNode(string(CoreUiR.string.cd_scan_fab))
        val pixels = composeRule.onRoot().captureToImage().toPixelMap()
        with(composeRule.density) {
            val x = (shellBefore.left + 4.dp).roundToPx()
            (0..3).forEach { dy ->
                assertColorNear("an empty slot draws no hairline", scene.background, pixels[x, shellBefore.top.roundToPx() + dy])
            }
        }
        assertEquals(0, scene.anchor.clearancePx)
        assertEquals(0, scene.anchor.scanActionPx)
    }

    @Test
    fun visibleNavigationExposesFourTabsOneSelectedAndScanAsAButton() {
        composeRule.setContent { ShellOverList(scene) }

        assertEquals(4, composeRule.accessibleTabCount())
        assertEquals(1, composeRule.accessibleTabCount(selectedOnly = true))
        composeRule.onNodeWithContentDescription(string(CoreUiR.string.cd_scan_fab))
            .assertHasButtonRole()
    }

    @Test
    fun hiddenNavigationTakesNoTouchFocusOrAccessibility() {
        val scans = mutableIntStateOf(0)
        val tabs = mutableIntStateOf(0)
        scene.onScan = { scans.intValue += 1 }
        scene.onTab = { tabs.intValue += 1 }
        composeRule.setContent { ShellOverList(scene) }
        val scan = scanBounds()
        val shell = shellBounds()

        composeRule.runOnIdle { scene.selection.value = selectionChrome(mutableIntStateOf(0)) }
        composeRule.waitForIdle()

        assertEquals(0, composeRule.accessibleTabCount())
        composeRule.assertNoAccessibleNode(string(CoreUiR.string.cd_scan_fab))
        composeRule.onRoot().performTouchInput {
            click(Offset(((scan.left + scan.right) / 2).toPx(), ((scan.top + scan.bottom) / 2).toPx()))
            click(Offset((shell.left + 4.dp).toPx(), (shell.bottom - 4.dp).toPx()))
        }
        composeRule.waitForIdle()
        assertEquals(0, scans.intValue)
        assertEquals(0, tabs.intValue)
    }

    @Test
    fun activeSelectionBarStillTakesItsOwnTouches() {
        val moves = mutableIntStateOf(0)
        scene.selection.value = selectionChrome(moves)
        composeRule.setContent { ShellOverList(scene) }

        composeRule.onNodeWithContentDescription(string(CoreUiR.string.bulk_action_move)).performClick()

        assertEquals(1, moves.intValue)
    }

    @Test
    fun snackbarAnchorFollowsScanThenTheSelectionBarThenNothing() {
        composeRule.setContent { ShellOverList(scene) }
        composeRule.waitForIdle()
        val shell = shellBounds()
        val scan = scanBounds()
        with(composeRule.density) {
            assertNear("Scan height", (scan.bottom - scan.top).roundToPx(), scene.anchor.scanActionPx)
            assertNear(
                "slot height without the inset",
                (shell.bottom - shell.top).roundToPx() - scene.navigationBarPx,
                scene.anchor.slotHeightPx
            )
        }

        composeRule.runOnIdle { scene.selection.value = selectionChrome(mutableIntStateOf(0)) }
        composeRule.waitForIdle()
        assertEquals("Scan is gone in selection", 0, scene.anchor.scanActionPx)
        assertTrue(
            "selection bar clearance ${scene.anchor.clearancePx}",
            scene.anchor.clearancePx in 1..scene.anchor.slotHeightPx
        )

        composeRule.runOnIdle {
            scene.selection.value = null
            scene.normalShellVisible.value = false
        }
        composeRule.waitForIdle()
        assertEquals(0, scene.anchor.clearancePx)
        assertEquals(0, scene.anchor.scanActionPx)
    }

    private fun selectionChrome(moves: MutableIntState) = DocumentSelectionChrome(
        selectedCount = 1,
        onClear = {},
        onMove = { moves.intValue += 1 },
        onShare = {},
        onDelete = {}
    )

    private fun assertNear(what: String, expected: Int, actual: Int) {
        assertTrue("$what: expected ~$expected, was $actual", abs(expected - actual) <= 2)
    }

    private fun assertColorNear(what: String, expected: Color, actual: Color) {
        val channels = listOf(
            expected.red to actual.red,
            expected.green to actual.green,
            expected.blue to actual.blue
        )
        assertTrue("$what: expected $expected, was $actual", channels.all { (e, a) -> abs(e - a) <= 0.03f })
    }
}

private val Tolerance = 1.dp
private val BandLight = Color(0xFFF2F5FC)
private val BandDark = Color(0xFF0C0F17)
