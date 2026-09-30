package com.rafaelpaula.beamdocs.navigation

import android.os.Build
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
import com.rafaelpaula.beamdocs.core.ui.theme.BottomShellSurfaceDark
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
 * The fixed bottom shell (2026-09-24, corrected after device QA): every destination ends above the
 * tabs, the tabs sit on the page background under one hairline while a layer is on screen, Scan
 * floats above them over the list, selection swaps layers without moving the slot or the list, and
 * the snackbar clears whatever is actually shown.
 */
@RunWith(AndroidJUnit4::class)
class BottomShellSlotInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = ShellScene()

    private fun string(id: Int): String = composeRule.activity.getString(id)

    private fun shellBounds(): DpRect = composeRule.onNodeWithTag(BottomShellTag).getUnclippedBoundsInRoot()

    private fun listBounds(): DpRect = composeRule.onNodeWithTag(ListTag).getUnclippedBoundsInRoot()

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

    @Test
    fun lastRowAtTheEndOfTheListScrollsFullyClearOfScan() {
        composeRule.setContent { ShellOverList(scene) }
        composeRule.onNodeWithTag(ListTag).performScrollToIndex(RowCount - 1)
        composeRule.waitForIdle()

        val lastRow = composeRule.onNodeWithTag(rowTag(RowCount - 1)).getUnclippedBoundsInRoot()
        // The list adds only its own end padding; the tab height is never added a second time.
        assertEquals(
            (shellBounds().top - BeamUi.topLevelBottomShellListPadding).value,
            lastRow.bottom.value,
            Tolerance.value
        )
        assertTrue(
            "last row ${lastRow.bottom} must end at least 24 dp above Scan ${scanBounds().top}",
            lastRow.bottom <= scanBounds().top - BeamUi.space24 + Tolerance
        )
    }

    @Test
    fun swipeBesideScanScrollsTheList() {
        lateinit var listState: LazyListState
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
    fun scanFloatsOverTheListAndTheTabsSitOnTheBackground() {
        composeRule.setContent { ShellOverList(scene) }
        composeRule.waitForIdle()

        val shell = shellBounds()
        val scan = scanBounds()
        val startTab = composeRule.onNodeWithText(string(CoreUiR.string.bottom_nav_home))
            .getUnclippedBoundsInRoot()
        val pixels = composeRule.onRoot().captureToImage().toPixelMap()
        with(composeRule.density) {
            val x = (shell.left + 4.dp).roundToPx()
            assertTrue("sample must be left of Scan", x < scan.left.roundToPx())
            assertTrue("Scan must float above the tabs", scan.bottom <= shell.top)
            val besideScan = pixels[x, ((scan.top + scan.bottom) / 2).roundToPx()]
            val besideTabs = pixels[x, ((startTab.top + startTab.bottom) / 2).roundToPx()]
            val windowEdge = pixels[x, pixels.height - 2]
            // The hairline is thinner than a pixel, so it is antialiased: look for the darkest row.
            val lineRed = (0..3).minOf { pixels[x, shell.top.roundToPx() + it].red }
            assertColorNear("the list beside Scan", RowColor, besideScan)
            assertColorNear("beside the tabs", scene.background, besideTabs)
            assertColorNear("at the window edge", scene.background, windowEdge)
            assertTrue(
                "no hairline on top of the tabs: darkest red $lineRed vs background ${scene.background.red}",
                scene.background.red - lineRed > 0.03f
            )
        }
    }

    @Test
    fun darkShellAndNavigationInsetUseGraphiteWithoutTopLineThroughSelectionSwap() {
        val originalContrastEnforcement = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            composeRule.activity.window.isNavigationBarContrastEnforced
        } else null
        scene.themeMode = ThemeMode.DARK
        composeRule.setContent { ShellOverList(scene) }
        val shellBefore = shellBounds()
        val listBefore = listBounds()

        fun assertGraphite() {
            val shell = shellBounds()
            val pixels = composeRule.onRoot().captureToImage().toPixelMap()
            with(composeRule.density) {
                val x = (shell.left + 4.dp).roundToPx()
                val top = shell.top.roundToPx()
                (0..3).forEach { dy ->
                    assertColorNear("dark shell top row $dy", BottomShellSurfaceDark, pixels[x, top + dy])
                }
                assertColorNear("dark shell beside tabs", BottomShellSurfaceDark, pixels[x, (shell.bottom - 12.dp).roundToPx()])
                assertColorNear("dark navigation inset", BottomShellSurfaceDark, pixels[x, pixels.height - 2])
            }
        }

        composeRule.waitForIdle()
        assertGraphite()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            assertEquals(false, composeRule.activity.window.isNavigationBarContrastEnforced)
        }
        composeRule.runOnIdle { scene.selection.value = selectionChrome(mutableIntStateOf(0)) }
        composeRule.waitForIdle()
        assertEquals(shellBefore, shellBounds())
        assertEquals(listBefore, listBounds())
        assertGraphite()

        composeRule.runOnIdle { scene.normalShellVisible.value = false; scene.selection.value = null }
        composeRule.waitForIdle()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            assertEquals(originalContrastEnforcement, composeRule.activity.window.isNavigationBarContrastEnforced)
        }
        val pixels = composeRule.onRoot().captureToImage().toPixelMap()
        with(composeRule.density) {
            val x = (shellBefore.left + 4.dp).roundToPx()
            assertColorNear("hidden dark shell", scene.background, pixels[x, shellBefore.top.roundToPx() + 2])
        }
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

/** Mutable inputs of the scene, set before or during a test. */
private class ShellScene {
    var themeMode: ThemeMode = ThemeMode.LIGHT
    val selection: MutableState<DocumentSelectionChrome?> = mutableStateOf(null)
    val normalShellVisible: MutableState<Boolean> = mutableStateOf(true)
    val anchor = BottomShellSnackbarAnchor()
    var onScan: () -> Unit = {}
    var onTab: () -> Unit = {}
    var listState: @Composable () -> LazyListState = { rememberLazyListState() }
    var background: Color = Color.Unspecified
    var line: Color = Color.Unspecified
    var navigationBarPx: Int = 0
}

private const val RowCount = 40
private const val ListTag = "list_over_shell"
private val Tolerance = 1.dp
private val RowColor = Color(0xFF7A1FA2)

private fun rowTag(index: Int) = "row_$index"

/** The shell's real structure: tabs as the bottom bar, Scan as the floating action, content above. */
@Composable
private fun ShellOverList(scene: ShellScene) {
    ScannerAppTheme(themeMode = scene.themeMode) {
        val background = MaterialTheme.colorScheme.background
        val line = BeamColors.current.bottomNavBorder
        val navigationBarPx = WindowInsets.navigationBars.getBottom(LocalDensity.current)
        SideEffect {
            scene.background = background
            scene.line = line
            scene.navigationBarPx = navigationBarPx
        }
        val actions = BottomNavActions(
            onDestinationClick = { scene.onTab() },
            onScanClick = { scene.onScan() },
            onImportPdfClick = {}
        )
        Scaffold(
            bottomBar = {
                BottomShellSlot(
                    selectedDestination = BottomDestination.Start,
                    selectionChrome = scene.selection.value,
                    normalShellVisible = scene.normalShellVisible.value,
                    enabled = true,
                    onDestinationClick = actions.onDestinationClick,
                    snackbarAnchor = scene.anchor
                )
            },
            floatingActionButton = {
                ShellScanFloatingAction(
                    visible = scene.normalShellVisible.value && scene.selection.value == null,
                    enabled = true,
                    actions = actions,
                    snackbarAnchor = scene.anchor
                )
            },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = background
        ) { shellPadding ->
            TopLevelDestination(shellPadding) {
                ListRows(listState = scene.listState())
            }
        }
    }
}

@Composable
private fun ListRows(listState: LazyListState) {
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag(ListTag),
        contentPadding = PaddingValues(bottom = BeamUi.topLevelBottomShellListPadding)
    ) {
        items(RowCount) { index ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(BeamUi.documentCardOuterMinHeight)
                    .background(RowColor)
                    .testTag(rowTag(index))
            )
        }
    }
}
