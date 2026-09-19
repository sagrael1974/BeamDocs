package com.rafaelpaula.beamdocs.navigation

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.core.ui.R as CoreUiR
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Content under the floating bottom shell fades through the controls into the window edge.
 * The fade must retain content beside Scan, leave the last card of a list scrolled to its end
 * untouched, and never take the touch that starts a scroll.
 */
@RunWith(AndroidJUnit4::class)
class BottomShellEdgeFadeInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun string(id: Int): String = composeRule.activity.getString(id)

    @Test
    fun cardStaysVisibleBesideScanAndFadesAtTheWindowEdge() {
        var background = Color.Unspecified
        composeRule.setContent {
            ListUnderShell(listState = rememberLazyListState(), onBackground = { background = it })
        }
        composeRule.waitForIdle()

        val shell = composeRule.onNodeWithTag("bottom_shell").getUnclippedBoundsInRoot()
        val scan = composeRule
            .onNodeWithContentDescription(string(CoreUiR.string.cd_scan_fab))
            .getUnclippedBoundsInRoot()
        val pixels = composeRule.onRoot().captureToImage().toPixelMap()
        with(composeRule.density) {
            // Left of Scan the shell draws nothing, so only the card or the fade can be seen there.
            val x = (shell.left + 32.dp).roundToPx()
            val opaqueY = pixels.height - 2
            val besideScanY = ((scan.top + scan.bottom) / 2).roundToPx()
            val clearY = (shell.top - BeamUi.topLevelBottomShellFadeAbove).roundToPx() - 2
            assertTrue("sample must be left of Scan", x < scan.left.roundToPx())
            val besideScan = pixels[x, besideScanY]
            assertTrue("content beside Scan must not be an opaque background block",
                abs(besideScan.red - background.red) > ColorTolerance)
            assertTrue("content beside Scan must already be fading",
                abs(besideScan.red - CardColor.red) > ColorTolerance)
            // Outside the pill even when the test activity has no navigation-bar inset.
            assertColorNear("at the window edge", background, pixels[0, opaqueY])
            assertColorNear("above the fade", CardColor, pixels[x, clearY])
        }
    }

    @Test
    fun lastCardAtTheEndOfTheListKeepsItsColour() {
        composeRule.setContent {
            ListUnderShell(listState = rememberLazyListState(), onBackground = {})
        }
        composeRule.onNodeWithTag(ListTag).performScrollToIndex(RowCount - 1)
        composeRule.waitForIdle()

        val shell = composeRule.onNodeWithTag("bottom_shell").getUnclippedBoundsInRoot()
        val lastRow = composeRule.onNodeWithTag(rowTag(RowCount - 1)).getUnclippedBoundsInRoot()
        assertEquals(
            "the list must be scrolled to its end",
            (shell.top - BeamUi.topLevelBottomShellListPadding).value,
            lastRow.bottom.value,
            1f
        )
        val pixels = composeRule.onRoot().captureToImage().toPixelMap()
        with(composeRule.density) {
            val x = ((lastRow.left + lastRow.right) / 2).roundToPx()
            val bottomEdgeY = lastRow.bottom.roundToPx() - 1

            assertColorNear("the last card's bottom edge", CardColor, pixels[x, bottomEdgeY])
        }
    }

    @Test
    fun swipeStartingInTheFadeBandScrollsTheList() {
        lateinit var listState: LazyListState
        composeRule.setContent {
            listState = rememberLazyListState()
            ListUnderShell(listState = listState, onBackground = {})
        }

        val shell = composeRule.onNodeWithTag("bottom_shell").getUnclippedBoundsInRoot()
        val touchX = shell.left + 32.dp
        val touchY = shell.top - BeamUi.topLevelBottomShellFadeAbove / 2

        composeRule.onRoot().performTouchInput {
            val start = Offset(touchX.toPx(), touchY.toPx())
            swipe(start = start, end = Offset(start.x, start.y - 400.dp.toPx()), durationMillis = 250)
        }
        composeRule.waitForIdle()

        assertTrue(
            "a swipe starting in the fade did not scroll the list",
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0
        )
    }

    private fun assertColorNear(what: String, expected: Color, actual: Color) {
        val channels = listOf(
            expected.red to actual.red,
            expected.green to actual.green,
            expected.blue to actual.blue
        )
        assertTrue(
            "$what: expected $expected, was $actual",
            channels.all { (e, a) -> abs(e - a) <= ColorTolerance }
        )
    }

}

private const val RowCount = 40
private const val ListTag = "list_under_shell"
private const val ColorTolerance = 0.02f
private val CardColor = Color(0xFF7A1FA2)

private fun rowTag(index: Int) = "row_$index"

/** The shell's real structure: the slot as the Scaffold's bottom bar over a destination that scrolls under it. */
@Composable
private fun ListUnderShell(
    listState: LazyListState,
    onBackground: (Color) -> Unit
) {
    ScannerAppTheme(themeMode = ThemeMode.LIGHT) {
        val background = MaterialTheme.colorScheme.background
        SideEffect { onBackground(background) }
        Scaffold(
            bottomBar = {
                BottomShellSlot(
                    selectedDestination = BottomDestination.Start,
                    selectionChrome = null,
                    normalShellVisible = true,
                    gating = BottomNavGating(),
                    actions = BottomNavActions(
                        onDestinationClick = {},
                        onScanClick = {},
                        onImportPdfClick = {}
                    )
                )
            },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = background
        ) { shellPadding ->
            UnderBottomShellDestination(shellPadding) { bottomShellHeight ->
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag(ListTag),
                    contentPadding = PaddingValues(
                        bottom = BeamUi.topLevelContentBottomPadding(bottomShellHeight)
                    )
                ) {
                    items(RowCount) { index ->
                        // Rows touch, so every sample that lands on the list lands on a card.
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(BeamUi.documentCardOuterMinHeight)
                                .background(CardColor)
                                .testTag(rowTag(index))
                        )
                    }
                }
            }
        }
    }
}
