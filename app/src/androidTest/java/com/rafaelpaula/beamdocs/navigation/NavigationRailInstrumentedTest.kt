package com.rafaelpaula.beamdocs.navigation

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R as CoreUiR
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSelectionChrome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The navigation rail of a wide window of compact height (plan section 16): the content ends
 * beside the rail, the rail holds Scan and the four tabs - all of them on a phone's landscape
 * height even at 200 % text - and selection swaps its layers without moving the rail or the
 * content. The window here is the test phone's width at a landscape phone's height.
 */
@RunWith(AndroidJUnit4::class)
class NavigationRailInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = RailScene()

    private fun string(id: Int): String = composeRule.activity.getString(id)

    private fun railBounds(): DpRect = composeRule.onNodeWithTag(NavigationRailTag).getUnclippedBoundsInRoot()

    private fun contentBounds(): DpRect = composeRule.onNodeWithTag(ContentTag).getUnclippedBoundsInRoot()

    /**
     * The tab label on screen. At very large text the rail also keeps its stacked column, unplaced
     * and hidden, only to measure it, so a label can exist twice; only one is reachable.
     */
    private fun tabBounds(label: Int): DpRect {
        val node = composeRule.onAllNodesWithText(string(label), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .single { it.isAccessible() }
        return with(composeRule.density) {
            val bounds = node.boundsInRoot
            DpRect(bounds.left.toDp(), bounds.top.toDp(), bounds.right.toDp(), bounds.bottom.toDp())
        }
    }

    @Test
    fun theContentStartsBesideTheRail() {
        composeRule.setContent { RailOverContent(scene) }

        val rail = railBounds()
        val content = contentBounds()
        assertTrue("content ${content.left} starts under the rail ending at ${rail.right}", content.left >= rail.right - Tolerance)
        assertTrue("the rail ${rail.right - rail.left} is narrower than its minimum", rail.right - rail.left >= BeamUi.navigationRailMinWidth)
        composeRule.onNodeWithTag(BottomShellTag).assertDoesNotExist()
    }

    @Test
    fun theRailHasFourTabsOneSelectedAndScanAsAButton() {
        composeRule.setContent { RailOverContent(scene) }

        assertEquals(4, composeRule.accessibleTabCount())
        assertEquals(1, composeRule.accessibleTabCount(selectedOnly = true))
        composeRule.onNodeWithContentDescription(string(CoreUiR.string.cd_scan_fab)).assertHasButtonRole()
        val scan = composeRule.onNodeWithContentDescription(string(CoreUiR.string.cd_scan_fab)).getUnclippedBoundsInRoot()
        val start = tabBounds(CoreUiR.string.bottom_nav_home)
        assertTrue("Scan $scan is not above the first tab", scan.bottom <= start.top)
        // At the standard text size a landscape phone holds the column: every label is centred
        // under its icon, on Scan's axis, not moved beside it. The rail's own bounds include the
        // start inset, so its centre is not the column's.
        val axis = (scan.left + scan.right) / 2
        listOf(start, tabBounds(CoreUiR.string.settings)).forEach { label ->
            assertEquals("label $label is off Scan's axis", axis.value, ((label.left + label.right) / 2).value, 2f)
        }
    }

    @Test
    fun selectionSwapsTheLayersWithoutMovingTheRailOrTheContent() {
        composeRule.setContent { RailOverContent(scene) }
        val railBefore = railBounds()
        val contentBefore = contentBounds()

        composeRule.runOnIdle { scene.selection.value = selectionChrome() }
        composeRule.waitForIdle()

        assertEquals(railBefore, railBounds())
        assertEquals(contentBefore, contentBounds())
        assertEquals(0, composeRule.accessibleTabCount())
        composeRule.assertNoAccessibleNode(string(CoreUiR.string.cd_scan_fab))
        composeRule.onNodeWithContentDescription(string(CoreUiR.string.cd_bulk_share)).assertHasButtonRole()
    }

    /** Slice 2.3b moved the bottom selection bar into Redesign B; the rail's actions keep the root look. */
    @Test
    fun theRailSelectionActionsKeepTheQuietProfessionalInkAndIcon() {
        scene.selection.value = selectionChrome()
        composeRule.setContent { RailOverContent(scene) }
        composeRule.waitForIdle()
        val action = composeRule.onNodeWithContentDescription(string(CoreUiR.string.cd_bulk_share)).getUnclippedBoundsInRoot()
        val label = composeRule.onNodeWithText(string(CoreUiR.string.bulk_action_share), useUnmergedTree = true)
        val layout = label.fetchSemanticsNode().textLayout()
        assertEquals("rail label ink", androidx.compose.ui.graphics.Color(0xFF17202B), layout.layoutInput.style.color)
        val labelBounds = label.getUnclippedBoundsInRoot()
        // Stacked: 4 dp, the icon, 4 dp, the label, 4 dp.
        val icon = (action.bottom - action.top) - (labelBounds.bottom - labelBounds.top) - 12.dp
        assertTrue("rail icon $icon, expected 24 dp", kotlin.math.abs(icon.value - 24f) <= Tolerance.value)
    }

    @Test
    fun theHiddenTabsTakeNoTouchDuringSelection() {
        var tabTaps = 0
        scene.onTab = { tabTaps += 1 }
        composeRule.setContent { RailOverContent(scene) }
        val start = tabBounds(CoreUiR.string.bottom_nav_home)

        composeRule.runOnIdle { scene.selection.value = selectionChrome() }
        composeRule.waitForIdle()
        composeRule.onRoot().performTouchInput {
            click(Offset(((start.left + start.right) / 2).toPx(), ((start.top + start.bottom) / 2).toPx()))
        }
        composeRule.waitForIdle()

        assertEquals(0, tabTaps)
    }

    @Test
    fun aHiddenScanKeepsTheTabsWhereTheyWere() {
        composeRule.setContent { RailOverContent(scene) }
        val settingsBefore = tabBounds(CoreUiR.string.settings)

        composeRule.runOnIdle { scene.scanVisible.value = false }
        composeRule.waitForIdle()

        assertEquals(settingsBefore, tabBounds(CoreUiR.string.settings))
        composeRule.assertNoAccessibleNode(string(CoreUiR.string.cd_scan_fab))
        assertEquals(4, composeRule.accessibleTabCount())
    }

    @Test
    fun everyTabFitsTheLandscapeHeightAtTheLargestText() {
        scene.fontScale = 2f
        composeRule.setContent { RailOverContent(scene) }

        val rail = railBounds()
        listOf(
            CoreUiR.string.bottom_nav_home,
            CoreUiR.string.documents_header,
            CoreUiR.string.reminders_screen_title,
            CoreUiR.string.settings
        ).forEach { label ->
            val tab = tabBounds(label)
            assertTrue("${string(label)} ends at ${tab.bottom}, below the rail ending at ${rail.bottom}", tab.bottom <= rail.bottom)
            assertTrue("${string(label)} is clipped at the rail's end ${rail.right}", tab.right <= rail.right + Tolerance)
        }
        assertEquals(4, composeRule.accessibleTabCount())
    }

    @Test
    fun theSnackbarAnchorClearsTheRail() {
        composeRule.setContent { RailOverContent(scene) }

        val rail = railBounds()
        val railPx = with(composeRule.density) { rail.right.roundToPx() }
        assertTrue("anchor ${scene.anchor.railWidthPx} px, rail ends at $railPx px", kotlin.math.abs(scene.anchor.railWidthPx - railPx) <= 1)
    }

    private fun selectionChrome() = DocumentSelectionChrome(
        selectedCount = 1,
        onClear = {},
        onMove = {},
        onShare = {},
        onDelete = {}
    )
}

/** Mutable inputs of the scene, set before or during a test. */
private class RailScene {
    val selection: MutableState<DocumentSelectionChrome?> = mutableStateOf(null)
    val scanVisible: MutableState<Boolean> = mutableStateOf(true)
    val anchor = BottomShellSnackbarAnchor()
    var onTab: () -> Unit = {}
    var fontScale: Float = 1f
}

private const val ContentTag = "content_beside_rail"
private val Tolerance = 1.dp

/** A landscape phone's height, 411 dp, at the test phone's width. */
private val WindowHeight = 411.dp

/** The shell's real structure in a wide window of compact height: the rail frame over content. */
@Composable
private fun RailOverContent(scene: RailScene) {
    val base = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(base.density, scene.fontScale)) {
        ScannerAppTheme(themeMode = ThemeMode.LIGHT) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(WindowHeight)
                    .background(MaterialTheme.colorScheme.background)
            ) {
                ShellRailFrame(
                    rail = {
                        ShellNavigationRail(
                            selectedDestination = BottomDestination.Start,
                            selectionChrome = scene.selection.value,
                            normalShellVisible = true,
                            enabled = true,
                            scan = RailScanState(
                                visible = scene.scanVisible.value && scene.selection.value == null,
                                enabled = true,
                                actions = BottomNavActions(
                                    onDestinationClick = {},
                                    onScanClick = {},
                                    onImportPdfClick = {}
                                ),
                                importMenuDismissKey = Unit
                            ),
                            onDestinationClick = { scene.onTab() }
                        )
                    },
                    snackbarAnchor = scene.anchor
                ) { railPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(railPadding)
                            .testTag(ContentTag)
                    )
                }
            }
        }
    }
}
