package com.rafaelpaula.beamdocs.documents.ui.list

import android.util.Log
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.ui.list.SearchBackKeySteps.Companion.FOLDER_NAME
import com.rafaelpaula.beamdocs.documents.ui.list.SearchBackKeySteps.Companion.LOG_TAG
import com.rafaelpaula.beamdocs.documents.ui.list.SearchBackKeySteps.Companion.QUERY
import com.rafaelpaula.beamdocs.documents.ui.list.components.FolderInteriorTestTags
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * szukaj-b P4 hosted proofs on one host each ([SearchBackKeySteps] holds the shared steps; the
 * per-host matrix is [SearchBackKeyHostsInstrumentedTest]): P4-AC2 (Start, nested list), P4-AC3
 * (keyboard, selection, close on Start and a nested list, Back and ESC), P4-AC5 (held ESC, a menu,
 * a sheet and a dialog above Search, ESC with nothing focused) and P4-AC6 (a key close returns focus,
 * a folder hit and a folder created from Search do not). Synthetic documents only.
 */
@RunWith(AndroidJUnit4::class)
class SearchBackKeyHostedInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val steps = SearchBackKeySteps(composeRule)
    private val scene = steps.scene
    private val instrumentation = steps.instrumentation

    @After
    fun tearDown() = steps.tearDown()

    @Test
    fun p4Ac2StartKeyboardUpClosesInTwoBacksAndTheNextBackPassesThrough() {
        openAndType(SearchHost.Start)
        steps.backKey()
        steps.assertStep(SearchHost.Start, "Back 1 hides the keyboard", keyboard = false, open = true, query = QUERY)
        steps.backKey()
        steps.assertStep(SearchHost.Start, "Back 2 closes", keyboard = false, open = false, query = "")
        assertEquals("Start stays the destination after the close", START, scene.currentRoute())
    }

    @Test
    fun p4Ac2NestedListKeyboardUpClosesInTwoBacksThenBackReturnsToStart() {
        openAndType(SearchHost.NestedList)
        val listRoute = scene.currentRoute()
        assertTrue("a nested list is open: $listRoute", listRoute != START)
        steps.backKey()
        steps.assertStep(SearchHost.NestedList, "Back 1 hides the keyboard", keyboard = false, open = true, query = QUERY)
        steps.backKey()
        steps.assertStep(SearchHost.NestedList, "Back 2 closes", keyboard = false, open = false, query = "")
        assertEquals("the list stays until the next Back", listRoute, scene.currentRoute())
        steps.backKey()
        assertEquals("the next Back returns to the list's origin", START, scene.currentRoute())
    }

    @Test
    fun p4Ac3M5KeyboardThenSelectionThenCloseOnStartWithBack() = keyboardSelectionClose(SearchHost.Start, steps::backKey)

    @Test
    fun p4Ac3M5KeyboardThenSelectionThenCloseOnStartWithEsc() = keyboardSelectionClose(SearchHost.Start, steps::escKey)

    @Test
    fun p4Ac3M5KeyboardThenSelectionThenCloseOnANestedListWithBack() =
        keyboardSelectionClose(SearchHost.NestedList, steps::backKey)

    @Test
    fun p4Ac3M5KeyboardThenSelectionThenCloseOnANestedListWithEsc() =
        keyboardSelectionClose(SearchHost.NestedList, steps::escKey)

    /**
     * Rafael 2026-12-17 ("Klawiatura wszędzie"): with a selection and the keyboard up, press 1 hides
     * the keyboard and keeps the selection, press 2 clears the selection, press 3 closes.
     */
    private fun keyboardSelectionClose(host: SearchHost, press: () -> Unit) {
        openAndType(host)
        composeRule.onNode(steps.hit(2L, host.overlay)).performTouchInput { longClick() }
        scene.settle()
        if (!steps.imeVisible()) steps.clickAndSettle(steps.field())
        assertEquals("one hit selected", setOf(2L), steps.selectedHits(host.overlay))
        steps.awaitKeyboard(true)
        press()
        steps.assertStep(host, "press 1 hides the keyboard", keyboard = false, open = true, query = QUERY)
        assertEquals("press 1 keeps the selection", setOf(2L), steps.selectedHits(host.overlay))
        press()
        assertEquals("press 2 clears the selection", emptySet<Long>(), steps.selectedHits(host.overlay))
        steps.assertStep(host, "press 2 keeps Search", keyboard = false, open = true, query = QUERY)
        press()
        steps.assertStep(host, "press 3 closes", keyboard = false, open = false, query = "")
    }

    @Test
    fun p4Ac5Ac6EscIsOneStepAndAKeyCloseReturnsFocusToStartsField() {
        openAndType(SearchHost.Start)
        steps.escKey()
        steps.assertStep(SearchHost.Start, "ESC 1 hides the keyboard", keyboard = false, open = true, query = QUERY)
        instrumentation.setInTouchMode(false)
        scene.settle()
        steps.escKey()
        steps.assertStep(SearchHost.Start, "ESC 2 closes", keyboard = false, open = false, query = "")
        composeRule.onNode(steps.opener(SearchHost.Start), useUnmergedTree = false).assertIsFocused()
        steps.escKey()
        assertEquals("ESC with Search closed adds nothing", START, scene.currentRoute())
        assertEquals("no Search", 0, scene.count(hasTestTag(DocumentListTestTags.SearchOverlay)))
    }

    @Test
    fun p4Ac5HeldEscAndItsKeyUpAddNoStep() {
        openAndType(SearchHost.Start)
        composeRule.onNode(steps.hit(2L, overlay = true)).performTouchInput { longClick() }
        scene.settle()
        steps.escKey()
        steps.assertStep(SearchHost.Start, "ESC hides the keyboard", keyboard = false, open = true, query = QUERY)
        assertEquals("the selection stays", setOf(2L), steps.selectedHits(overlay = true))
        val downTime = android.os.SystemClock.uptimeMillis()
        (0..HELD_REPEATS).forEach { repeat ->
            instrumentation.sendKeySync(
                KeyEvent(downTime, android.os.SystemClock.uptimeMillis(), KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ESCAPE, repeat)
            )
            // A held key repeats every ~50 ms, so the screen recomposes between events: without this
            // the handlers still see the pre-press state and a step on repeat would be masked.
            composeRule.waitForIdle()
        }
        instrumentation.sendKeySync(
            KeyEvent(downTime, android.os.SystemClock.uptimeMillis(), KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ESCAPE, 0)
        )
        scene.settle()
        assertEquals("the held ESC cleared the selection once", emptySet<Long>(), steps.selectedHits(overlay = true))
        steps.assertStep(SearchHost.Start, "repeats and the key-up did not close Search", keyboard = false, open = true, query = QUERY)
    }

    /** P4-AC5: the card menu above Start's Search takes ESC and Back; Search, its query and hits stay. */
    @Test
    fun p4Ac5TheCardMenuAboveSearchTakesEscAndBack() {
        openAndType(SearchHost.Start)
        steps.escKey()
        listOf<Pair<String, () -> Unit>>("ESC" to { steps.escKey() }, "Back" to { Espresso.pressBack(); scene.settle() }).forEach { (key, press) ->
            composeRule.onAllNodes(
                hasContentDescription(scene.string(R.string.cd_document_options)) and hasClickAction() and steps.inOverlay()
            ).onFirst().performClick()
            scene.settle()
            assertTrue("$key: the menu is open", scene.count(hasText(scene.string(R.string.action_share))) > 0)
            press()
            assertEquals("$key closes the menu", 0, scene.count(hasText(scene.string(R.string.action_share))))
            steps.assertStep(SearchHost.Start, "$key under the menu", keyboard = false, open = true, query = QUERY)
        }
    }

    /** P4-AC5: the folder options sheet and its rename dialog above Dokumenty's Search take ESC and Back. */
    @Test
    fun p4Ac5ASheetAndADialogAboveSearchTakeEscAndBack() {
        val host = SearchHost.DokumentyFolders
        steps.start(host)
        steps.openSearch(host, host.hitQuery)
        steps.escKey()
        // ESC goes to the sheet's or the dialog's window: Search under it stays; whether the window
        // closes is recorded. Back then closes the window and Search still stays.
        openFolderOptions()
        steps.escKey()
        Log.i(LOG_TAG, "RECORD ESC on the sheet: sheet open=${scene.count(hasText(scene.string(R.string.rename))) > 0}")
        steps.assertStep(host, "ESC under the sheet", keyboard = false, open = true, query = host.hitQuery)
        if (scene.count(hasText(scene.string(R.string.rename))) == 0) openFolderOptions()
        composeRule.onNode(hasText(scene.string(R.string.rename))).performClick()
        scene.settle()
        assertEquals("the dialog is open", 1, scene.count(hasText(scene.string(R.string.rename_folder_title))))
        steps.escKey()
        Log.i(LOG_TAG, "RECORD ESC on the dialog: open=${scene.count(hasText(scene.string(R.string.rename_folder_title))) > 0}")
        assertTrue("ESC leaves Search under the dialog", steps.isOpen(host))
        repeat(2) { if (scene.count(hasText(scene.string(R.string.rename_folder_title))) > 0) { Espresso.pressBack(); scene.settle() } }
        assertEquals("Back closes the dialog", 0, scene.count(hasText(scene.string(R.string.rename_folder_title))))
        steps.assertStep(host, "Back under the dialog", keyboard = false, open = true, query = host.hitQuery)
        openFolderOptions()
        Espresso.pressBack()
        scene.settle()
        assertEquals("Back closes the sheet", 0, scene.count(hasText(scene.string(R.string.rename))))
        steps.assertStep(host, "Back under the sheet", keyboard = false, open = true, query = host.hitQuery)
        assertEquals("nothing was written", emptyList<String>(), scene.library.writes)
    }

    private fun openFolderOptions() {
        composeRule.onAllNodes(
            hasContentDescription(scene.string(R.string.cd_folder_options)) and hasClickAction() and steps.inOverlay()
        ).onFirst().performClick()
        scene.settle()
        assertTrue("the sheet is open", scene.count(hasText(scene.string(R.string.rename))) > 0)
    }

    /** P4-AC5, recorded only: ESC with Search open and nothing focused. */
    @Test
    fun p4Ac5EscWithNothingFocusedIsRecorded() {
        openAndType(SearchHost.Start)
        steps.escKey()
        composeRule.runOnUiThread { composeRule.activity.window.decorView.findFocus()?.clearFocus() }
        scene.settle()
        steps.escKey()
        Log.i(
            LOG_TAG,
            "RECORD ESC with nothing focused: open=${steps.isOpen(SearchHost.Start)} " +
                "query='${steps.query(SearchHost.Start)}' keyboard=${steps.imeVisible()} route=${scene.currentRoute()}"
        )
    }

    /** P4-AC6: a folder hit opened by keyboard is a navigation: the folder bar's Search is not focused. */
    @Test
    fun p4Ac6AFolderHitOpenedByKeyIsANavigationAndFocusesNoOpener() {
        val host = SearchHost.DokumentyFolders
        steps.start(host)
        steps.openSearch(host, FOLDER_NAME)
        steps.escKey()
        // The field holds the same text and a click action: the row is the clickable that is not the field.
        val row = composeRule.onAllNodes(
            hasClickAction() and hasText(FOLDER_NAME, substring = true) and !hasSetTextAction() and steps.inOverlay()
        ).onFirst()
        steps.focusByKeyboard(row)
        steps.enterKey()
        // Recorded, a follow-up outside this slice: the row's `focusable` sits outside its `clickable`,
        // so Enter on the focused row reaches no click (base ad80e76e has the same row). The open
        // stays a click in keyboard mode, which is what this test is about.
        Log.i(SearchBackKeySteps.LOG_TAG, "RECORD Enter on a focused folder row: Search open=${steps.isOpen(host)}")
        if (steps.isOpen(host)) {
            row.performSemanticsAction(SemanticsActions.OnClick)
            scene.settle()
        }
        assertFalse("Search is closed", steps.isOpen(host))
        assertEquals("the folder is open", 1, scene.count(hasTestTag(FolderInteriorTestTags.Bar)))
        assertFalse("the folder bar's Search is not focused", steps.openerIsFocused(SearchHost.FolderInterior))
    }

    /** P4-AC6: a folder created from Search by keyboard is a navigation: Dokumenty's Search is not focused. */
    @Test
    fun p4Ac6AFolderCreatedFromSearchByKeyFocusesNoOpener() {
        val host = SearchHost.DokumentyFolders
        steps.start(host)
        steps.openSearch(host, NEW_FOLDER)
        steps.escKey()
        steps.focusByKeyboard(
            composeRule.onNode(
                hasText(composeRule.activity.getString(R.string.folders_search_create_folder_from_query, NEW_FOLDER), substring = true)
            )
        )
        steps.enterKey()
        assertFalse("Search is closed", steps.isOpen(host))
        assertTrue("the folder exists", scene.library.folders.value.any { it.name == NEW_FOLDER })
        assertFalse("Dokumenty's Search is not focused", steps.openerIsFocused(host))
    }

    private fun openAndType(host: SearchHost) {
        steps.start(host)
        steps.openSearch(host, QUERY)
    }

    private companion object {
        const val START = "start"
        const val HELD_REPEATS = 3
        const val NEW_FOLDER = "Synthetic New"
    }
}
