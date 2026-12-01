package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * `Usuń` moved from the bar into the More sheet. The sheet is local UI state of a bar that stays
 * composed outside selection mode, so these check what only a real composition shows: the sheet
 * closes before delete runs, Back, the drag-down gesture and a tap outside each close only the
 * sheet, a second tap on Delete while the sheet leaves runs nothing more, and a new selection
 * starts closed. Since slice 2.3b the bar and its sheet render in `BeamScreen.Shell`, as the
 * shell's slot wraps them.
 */
@RunWith(AndroidJUnit4::class)
class BulkActionBarMoreSheetInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val moves = mutableIntStateOf(0)
    private val shares = mutableIntStateOf(0)
    private val deletes = mutableIntStateOf(0)
    private val clears = mutableIntStateOf(0)
    private val selectionActive: MutableState<Boolean> = mutableStateOf(true)

    private fun string(id: Int): String = composeRule.activity.getString(id)

    private fun setBar() {
        composeRule.setContent {
            ScannerAppTheme(themeMode = ThemeMode.LIGHT) {
                // Stands in for the route, whose Back clears the selection.
                BackHandler(enabled = selectionActive.value) { clears.intValue += 1 }
                BeamScreenTheme(BeamScreen.Shell) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        BulkActionBar(
                            onMoveClick = { moves.intValue += 1 },
                            onShareClick = { shares.intValue += 1 },
                            onDeleteClick = { deletes.intValue += 1 },
                            enabled = selectionActive.value,
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
            }
        }
    }

    private fun openMore() {
        composeRule.onNodeWithContentDescription(string(R.string.cd_bulk_more)).performClick()
        composeRule.waitForIdle()
    }

    private fun assertSheetClosed() {
        composeRule.onAllNodesWithText(string(R.string.bulk_selection_caption)).assertCountEquals(0)
        composeRule.onAllNodesWithText(string(R.string.bulk_action_delete)).assertCountEquals(0)
    }

    @Test
    fun barActionsRunDirectlyAndDeleteIsNotOnTheBar() {
        setBar()

        assertSheetClosed()
        composeRule.onNodeWithContentDescription(string(R.string.cd_bulk_share)).performClick()
        composeRule.onNodeWithContentDescription(string(R.string.bulk_action_move)).performClick()

        assertEquals(1, shares.intValue)
        assertEquals(1, moves.intValue)
        assertEquals(0, deletes.intValue)
    }

    @Test
    fun deleteInTheSheetClosesItAndRunsDeleteOnce() {
        setBar()
        openMore()
        composeRule.onNodeWithText(string(R.string.bulk_selection_caption)).assertExists()

        composeRule.onNodeWithText(string(R.string.bulk_action_delete)).performClick()
        composeRule.waitForIdle()

        assertSheetClosed()
        assertEquals(1, deletes.intValue)
        assertEquals(0, clears.intValue)
    }

    @Test
    fun backClosesOnlyTheSheetAndKeepsTheSelection() {
        setBar()
        openMore()

        Espresso.pressBack()
        composeRule.waitForIdle()

        assertSheetClosed()
        assertEquals(0, clears.intValue)
        assertEquals(0, deletes.intValue)
        composeRule.onNodeWithContentDescription(string(R.string.cd_bulk_more)).assertExists()
    }

    @Test
    fun draggingTheSheetDownClosesOnlyTheSheet() {
        setBar()
        openMore()

        composeRule.onNodeWithText(string(R.string.bulk_selection_caption)).performTouchInput {
            swipe(start = center, end = Offset(center.x, center.y + 3000f), durationMillis = 200)
        }
        composeRule.waitForIdle()

        assertSheetClosed()
        assertEquals(0, clears.intValue)
        assertEquals(0, deletes.intValue)
        composeRule.onNodeWithContentDescription(string(R.string.cd_bulk_more)).assertExists()
    }

    @Test
    fun aTapOutsideTheSheetClosesOnlyTheSheet() {
        setBar()
        openMore()

        // The sheet's window spans the screen; its top is the scrim above the sheet.
        composeRule.onNode(isRoot() and hasAnyDescendant(hasText(string(R.string.bulk_selection_caption))))
            .performTouchInput { click(Offset(centerX, height * 0.1f)) }
        composeRule.waitForIdle()

        assertSheetClosed()
        assertEquals(0, clears.intValue)
        assertEquals(0, deletes.intValue)
        assertEquals(0, moves.intValue)
        assertEquals(0, shares.intValue)
        composeRule.onNodeWithContentDescription(string(R.string.cd_bulk_more)).assertExists()
    }

    @Test
    fun aSecondTapOnDeleteWhileTheSheetLeavesRunsDeleteOnce() {
        setBar()
        openMore()

        composeRule.onNodeWithText(string(R.string.bulk_action_delete)).performTouchInput {
            click()
            advanceEventTime(40)
            click()
        }
        composeRule.waitForIdle()

        assertSheetClosed()
        assertEquals(1, deletes.intValue)
        assertEquals(0, clears.intValue)
    }

    @Test
    fun leavingSelectionDropsTheSheetAndANewSelectionStartsClosed() {
        setBar()
        openMore()

        composeRule.runOnIdle { selectionActive.value = false }
        composeRule.waitForIdle()
        assertSheetClosed()

        composeRule.runOnIdle { selectionActive.value = true }
        composeRule.waitForIdle()
        assertSheetClosed()
        assertEquals(0, deletes.intValue)
    }
}
