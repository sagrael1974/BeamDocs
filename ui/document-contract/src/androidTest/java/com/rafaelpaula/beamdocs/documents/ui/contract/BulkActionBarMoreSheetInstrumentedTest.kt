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
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * `Usuń` moved from the bar into the More sheet. The sheet is local UI state of a bar that stays
 * composed outside selection mode, so these check what only a real composition shows: the sheet
 * closes before delete runs, Back closes only the sheet, and a new selection starts closed.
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
