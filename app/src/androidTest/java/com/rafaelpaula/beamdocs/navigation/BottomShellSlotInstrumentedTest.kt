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
 * The fixed bottom shell (2026-09-24): every destination ends above the whole measured slot, the
 * slot is one opaque surface while a layer is on screen, selection swaps layers without moving the
 * slot or the list, and the snackbar clears the layer that is actually shown.
 */
@RunWith(AndroidJUnit4::class)
class BottomShellSlotInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = ShellScene()

    private fun string(id: Int): String = composeRule.activity.getString(id)

    private fun shellBounds(): DpRect = composeRule.onNodeWithTag(BottomShellTag).getUnclippedBoundsInRoot()

    private fun listBounds(): DpRect = composeRule.onNodeWithTag(ListTag).getUnclippedBoundsInRoot()

    @Test
    fun listViewportEndsAboveTheWholeShell() {
        composeRule.setContent { ShellOverList(scene) }

        val shell = shellBounds()
        val list = listBounds()
        assertTrue("list bottom ${list.bottom} runs under shell top ${shell.top}", list.bottom <= shell.top + Tolerance)
    }

    @Test
    fun lastRowAtTheEndOfTheListStopsOneGapAboveTheShell() {
        composeRule.setContent { ShellOverList(scene) }
        composeRule.onNodeWithTag(ListTag).performScrollToIndex(RowCount - 1)
        composeRule.waitForIdle()

        val lastRow = composeRule.onNodeWithTag(rowTag(RowCount - 1)).getUnclippedBoundsInRoot()
        // The list adds only its own end gap; the shell height is never added a second time.
        assertEquals(
            (shellBounds().top - BeamUi.topLevelBottomShellListPadding).value,
            lastRow.bottom.value,
            Tolerance.value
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
    fun opaqueBandStartsAtTheTabsWhileScanStandsOnTheBackground() {
        composeRule.setContent { ShellOverList(scene) }
        composeRule.waitForIdle()

        val shell = shellBounds()
        val scan = composeRule.onNodeWithContentDescription(string(CoreUiR.string.cd_scan_fab))
            .getUnclippedBoundsInRoot()
        val startTab = composeRule.onNodeWithText(string(CoreUiR.string.bottom_nav_home))
            .getUnclippedBoundsInRoot()
        val pixels = composeRule.onRoot().captureToImage().toPixelMap()
        with(composeRule.density) {
            val x = (shell.left + 4.dp).roundToPx()
            assertTrue("sample must be left of Scan", x < scan.left.roundToPx())
            val besideScan = pixels[x, ((scan.top + scan.bottom) / 2).roundToPx()]
            val besideTabs = pixels[x, ((startTab.top + startTab.bottom) / 2).roundToPx()]
            val windowEdge = pixels[x, pixels.height - 2]
            // The list ends above the slot, so beside Scan there is only the page background.
            assertColorNear("beside Scan", scene.background, besideScan)
            assertColorNear("beside the tabs", scene.surface, besideTabs)
            assertColorNear("at the window edge", scene.surface, windowEdge)
            assertTrue("the band must start below Scan", scan.bottom <= startTab.top)
        }
    }

    @Test
    fun slotWithoutALiveLayerKeepsItsHeightAndPaintsNothing() {
        composeRule.setContent { ShellOverList(scene) }
        val shellBefore = shellBounds()

        // Full-screen search: the normal shell steps aside and no selection is active.
        composeRule.runOnIdle { scene.normalShellVisible.value = false }
        composeRule.waitForIdle()

        assertEquals("the list must not jump when search hides the shell", shellBefore, shellBounds())
        assertEquals(0, composeRule.accessibleTabCount())
        val pixels = composeRule.onRoot().captureToImage().toPixelMap()
        with(composeRule.density) {
            val sample = pixels[(shellBefore.left + 24.dp).roundToPx(), pixels.height - 2]
            assertColorNear("an empty slot shows the background", scene.background, sample)
        }
        assertEquals(0, scene.anchor.clearancePx)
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
        val scan = composeRule.onNodeWithContentDescription(string(CoreUiR.string.cd_scan_fab))
            .getUnclippedBoundsInRoot()
        val shell = shellBounds()

        composeRule.runOnIdle { scene.selection.value = selectionChrome(mutableIntStateOf(0)) }
        composeRule.waitForIdle()

        assertEquals(0, composeRule.accessibleTabCount())
        composeRule.assertNoAccessibleNode(string(CoreUiR.string.cd_scan_fab))
        composeRule.onRoot().performTouchInput {
            click(Offset(((scan.left + scan.right) / 2).toPx(), ((scan.top + scan.bottom) / 2).toPx()))
            click(Offset((shell.left + 24.dp).toPx(), (shell.bottom - 16.dp).toPx()))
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
    fun snackbarClearsTheLayerOnScreenNotTheReserve() {
        composeRule.setContent { ShellOverList(scene) }
        composeRule.waitForIdle()
        val shell = shellBounds()
        val scan = composeRule.onNodeWithContentDescription(string(CoreUiR.string.cd_scan_fab))
            .getUnclippedBoundsInRoot()
        val navigationClearance = scene.anchor.clearancePx
        with(composeRule.density) {
            // The navigation layer starts one space8 above Scan and fills the slot down to the
            // navigation-bar inset, which the anchor leaves to the snackbar host.
            val expected = (shell.bottom - scan.top + BeamUi.space8).roundToPx() - scene.navigationBarPx
            assertTrue("clearance $navigationClearance, expected ~$expected", abs(navigationClearance - expected) <= 2)
        }

        composeRule.runOnIdle { scene.selection.value = selectionChrome(mutableIntStateOf(0)) }
        composeRule.waitForIdle()
        val selectionClearance = scene.anchor.clearancePx
        assertTrue("selection bar clearance $selectionClearance", selectionClearance in 1 until navigationClearance)

        composeRule.runOnIdle {
            scene.selection.value = null
            scene.normalShellVisible.value = false
        }
        composeRule.waitForIdle()
        assertEquals(0, scene.anchor.clearancePx)
    }

    private fun selectionChrome(moves: MutableIntState) = DocumentSelectionChrome(
        selectedCount = 1,
        onClear = {},
        onMove = { moves.intValue += 1 },
        onShare = {},
        onDelete = {}
    )

    private fun assertColorNear(what: String, expected: Color, actual: Color) {
        val channels = listOf(
            expected.red to actual.red,
            expected.green to actual.green,
            expected.blue to actual.blue
        )
        assertTrue("$what: expected $expected, was $actual", channels.all { (e, a) -> abs(e - a) <= 0.02f })
    }
}

/** Mutable inputs of the scene, set before or during a test. */
private class ShellScene {
    val selection: MutableState<DocumentSelectionChrome?> = mutableStateOf(null)
    val normalShellVisible: MutableState<Boolean> = mutableStateOf(true)
    val anchor = BottomShellSnackbarAnchor()
    var onScan: () -> Unit = {}
    var onTab: () -> Unit = {}
    var surface: Color = Color.Unspecified
    var background: Color = Color.Unspecified
    var navigationBarPx: Int = 0
}

private const val RowCount = 40
private const val ListTag = "list_over_shell"
private val Tolerance = 1.dp
private val RowColor = Color(0xFF7A1FA2)

private fun rowTag(index: Int) = "row_$index"

/** The shell's real structure: the slot as the Scaffold's bottom bar, the destination ending above it. */
@Composable
private fun ShellOverList(scene: ShellScene) {
    ScannerAppTheme(themeMode = ThemeMode.LIGHT) {
        val background = MaterialTheme.colorScheme.background
        val surface = BeamColors.current.surface
        val navigationBarPx = WindowInsets.navigationBars.getBottom(LocalDensity.current)
        SideEffect {
            scene.background = background
            scene.surface = surface
            scene.navigationBarPx = navigationBarPx
        }
        Scaffold(
            bottomBar = {
                BottomShellSlot(
                    selectedDestination = BottomDestination.Start,
                    selectionChrome = scene.selection.value,
                    normalShellVisible = scene.normalShellVisible.value,
                    gating = BottomNavGating(),
                    actions = BottomNavActions(
                        onDestinationClick = { scene.onTab() },
                        onScanClick = { scene.onScan() },
                        onImportPdfClick = {}
                    ),
                    snackbarAnchor = scene.anchor
                )
            },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = background
        ) { shellPadding ->
            TopLevelDestination(shellPadding) {
                ListRows(listState = rememberLazyListState())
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
