package com.rafaelpaula.beamdocs.navigation

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSelectionChrome
import com.rafaelpaula.beamdocs.core.ui.R as CoreUiR
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Lists scroll under the floating bottom shell, so the slot must only take the touches its live
 * controls own. The hidden selection bar lies across the gap between Scan and the tabs; its
 * disabled buttons still won the hit test while it was placed, and a swipe that started there
 * never reached the list.
 */
@RunWith(AndroidJUnit4::class)
class BottomShellSlotInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun string(id: Int): String = composeRule.activity.getString(id)

    @Test
    fun swipeFromTheGapBesideScanScrollsTheListUnderTheShell() {
        lateinit var listState: LazyListState
        composeRule.setContent {
            listState = rememberLazyListState()
            ShellOverList(listState = listState, selectionChrome = null)
        }

        val shell = composeRule.onNodeWithTag("bottom_shell").getUnclippedBoundsInRoot()
        val scan = composeRule
            .onNodeWithContentDescription(string(CoreUiR.string.cd_scan_fab))
            .getUnclippedBoundsInRoot()
        // Left of Scan and inside the 12 dp gap above the tabs: no visible control is there.
        val touchX = shell.left + 32.dp
        val touchY = scan.bottom + 6.dp
        assertTrue("touch point must be left of Scan", touchX < scan.left)
        assertTrue("touch point must be inside the slot", touchY < shell.bottom)

        composeRule.onRoot().performTouchInput {
            val start = Offset(touchX.toPx(), touchY.toPx())
            swipe(start = start, end = Offset(start.x, start.y - 400.dp.toPx()), durationMillis = 250)
        }
        composeRule.waitForIdle()

        assertTrue(
            "the list under the shell did not scroll",
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0
        )
    }

    @Test
    fun activeSelectionBarStillTakesItsOwnTouches() {
        val moves = mutableIntStateOf(0)
        composeRule.setContent {
            ShellOverList(
                listState = rememberLazyListState(),
                selectionChrome = selectionChrome(moves)
            )
        }

        composeRule.onNodeWithText(string(CoreUiR.string.bulk_action_move)).performClick()

        assertEquals(1, moves.intValue)
    }

    private fun selectionChrome(moves: MutableIntState) = DocumentSelectionChrome(
        selectedCount = 1,
        onClear = {},
        onMove = { moves.intValue += 1 },
        onShare = {},
        onDelete = {}
    )
}

@Composable
private fun ShellOverList(
    listState: LazyListState,
    selectionChrome: DocumentSelectionChrome?
) {
    ScannerAppTheme(themeMode = ThemeMode.LIGHT) {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                items(80) { index ->
                    Text(
                        text = "Row $index",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    )
                }
            }
            BottomShellSlot(
                selectedDestination = BottomDestination.Start,
                selectionChrome = selectionChrome,
                normalShellVisible = true,
                gating = BottomNavGating(),
                actions = BottomNavActions(
                    onDestinationClick = {},
                    onScanClick = {},
                    onImportPdfClick = {}
                ),
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}
