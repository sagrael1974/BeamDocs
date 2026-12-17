package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.TopActionPill
import com.rafaelpaula.beamdocs.core.ui.components.TopActionPillAction
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.list.components.FolderInteriorTopBar
import com.rafaelpaula.beamdocs.documents.ui.list.components.SearchFocusReturn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * postscan-b P1: `TopActionPill` moved to `:core:ui`. Recording callbacks prove that each action of the
 * Dokumenty root header and of the folder-interior bar keeps its content description, its 48 dp round
 * bounds and its single click callback, and that a disabled action sends none.
 */
@RunWith(AndroidJUnit4::class)
class HeaderActionCallbacksInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val events = mutableListOf<String>()

    private fun text(id: Int) = composeRule.activity.getString(id)

    @Composable
    private fun RootHeaderActions() {
        TopActionPill(
            actions = listOf(
                TopActionPillAction(BeamIcons.Search, SEARCH, onClick = { events += "search" }),
                TopActionPillAction(BeamIcons.Sort, SORT, onClick = { events += "sort" }),
                TopActionPillAction(BeamIcons.Tune, FILTER, showActiveDot = true, stateDescription = "on", onClick = { events += "filter" }),
                TopActionPillAction(BeamIcons.Close, OFF, enabled = false, onClick = { events += "off" })
            )
        )
    }

    @Test
    fun theRootHeaderActionsSendOneEventEachAndADisabledOneSendsNone() {
        composeRule.setContent { ScannerAppTheme { RootHeaderActions() } }
        val density = composeRule.density
        listOf(SEARCH to "search", SORT to "sort", FILTER to "filter").forEach { (description, event) ->
            val node = composeRule.onNodeWithContentDescription(description)
            node.assertIsEnabled()
            val bounds = node.fetchSemanticsNode().boundsInRoot
            assertEquals("$description width", with(density) { 48.dp.toPx() }, bounds.width, 1f)
            assertEquals("$description height", with(density) { 48.dp.toPx() }, bounds.height, 1f)
            events.clear()
            node.performClick()
            composeRule.waitForIdle()
            assertEquals("$description: exactly one matching event", listOf(event), events)
        }
        val off = composeRule.onNodeWithContentDescription(OFF)
        off.assertIsNotEnabled()
        events.clear()
        off.performClick()
        composeRule.waitForIdle()
        assertTrue("disabled action sent $events", events.isEmpty())
    }

    @Composable
    private fun InteriorBar(selectionCount: Int, search: Boolean = true) {
        ScannerAppTheme {
            FolderInteriorTopBar(
                folderName = "Folder",
                heroOnScreen = true,
                selectionCount = selectionCount,
                actions = DocumentsListActions(
                    overflowVisible = true,
                    importAction = DocumentsImportAction(enabled = true, onClick = { events += "import" }),
                    onSortClick = { events += "sort" }
                ),
                onNavigateBack = { events += "back" },
                onSearchClick = if (search) ({ events += "search" }) else null,
                onClearSelection = { events += "clear" },
                searchFocusReturn = SearchFocusReturn()
            )
        }
    }

    @Test
    fun theFolderInteriorBarActionsSendOneEventEach() {
        composeRule.setContent { InteriorBar(selectionCount = 0) }
        val density = composeRule.density
        listOf(R.string.back, R.string.search_documents_pro, R.string.post_scan_more_actions).forEach { id ->
            val node = composeRule.onNodeWithContentDescription(text(id))
            node.assertIsEnabled()
            val bounds = node.fetchSemanticsNode().boundsInRoot
            assertEquals("${text(id)} width", with(density) { 48.dp.toPx() }, bounds.width, 1f)
            assertEquals("${text(id)} height", with(density) { 48.dp.toPx() }, bounds.height, 1f)
        }
        events.clear()
        composeRule.onNodeWithContentDescription(text(R.string.back)).performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("back"), events)
        events.clear()
        composeRule.onNodeWithContentDescription(text(R.string.search_documents_pro)).performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("search"), events)
        events.clear()
        composeRule.onNodeWithContentDescription(text(R.string.post_scan_more_actions)).performClick()
        composeRule.waitForIdle()
        composeRule.onNode(isPopup()).assertExists()
        assertTrue("More actions only opens the menu, sent $events", events.isEmpty())
    }

    @Test
    fun duringSelectionBackBecomesClearAndSearchAndOverflowSendNothing() {
        composeRule.setContent { InteriorBar(selectionCount = 2) }
        events.clear()
        composeRule.onNodeWithContentDescription(text(R.string.cd_clear_selection)).performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("clear"), events)
        events.clear()
        listOf(R.string.search_documents_pro, R.string.post_scan_more_actions).forEach { id ->
            val node = composeRule.onNodeWithContentDescription(text(id))
            node.assertIsNotEnabled()
            node.performClick()
            composeRule.waitForIdle()
        }
        assertTrue("disabled Search/overflow sent $events", events.isEmpty())
    }

    private companion object {
        const val SEARCH = "Search"
        const val SORT = "Sort"
        const val FILTER = "Filter"
        const val OFF = "Off"
    }
}
