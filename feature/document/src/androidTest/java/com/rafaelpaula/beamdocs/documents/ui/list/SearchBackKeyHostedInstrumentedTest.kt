package com.rafaelpaula.beamdocs.documents.ui.list

import android.util.Log
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.ui.R
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * szukaj-b P4 smoke proof, hosted over the production route pieces and [DocumentsViewModel]
 * ([DocumentsHostedRouteScene]) with the device's REAL soft keyboard: Back is a key event through
 * the IME (Espresso), ESC a hardware key event. After every press the keyboard (window insets), the
 * query and Search are asserted. P4-AC2 (Start, nested list), P4-AC3 (keyboard, selection, close on
 * Start and a nested list, Back and ESC), one P4-AC5 ESC
 * case and one P4-AC6 focus return. The full matrix is part B's. Synthetic documents only.
 */
@RunWith(AndroidJUnit4::class)
class SearchBackKeyHostedInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = DocumentsHostedRouteScene(composeRule)
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @After
    fun tearDown() {
        instrumentation.setInTouchMode(true)
        scene.tearDown()
    }

    @Test
    fun p4Ac2StartKeyboardUpClosesInTwoBacksAndTheNextBackPassesThrough() {
        openStartSearchAndType()
        backKey()
        assertStep("Start Back 1 hides the keyboard", keyboard = false, open = true, query = QUERY)
        backKey()
        assertStep("Start Back 2 closes", keyboard = false, open = false, query = "")
        assertEquals("Start stays the destination after the close", START, scene.currentRoute())
    }

    @Test
    fun p4Ac2NestedListKeyboardUpClosesInTwoBacksThenBackReturnsToStart() {
        val listRoute = openNestedSearchAndType()
        backKey()
        assertStep("nested Back 1 hides the keyboard", keyboard = false, open = true, query = QUERY, nested = true)
        backKey()
        assertStep("nested Back 2 closes", keyboard = false, open = false, query = "", nested = true)
        assertEquals("the list stays until the next Back", listRoute, scene.currentRoute())
        backKey()
        assertEquals("the next Back returns to the list's origin", START, scene.currentRoute())
    }

    @Test
    fun p4Ac3M5KeyboardThenSelectionThenCloseOnStartWithBack() {
        openStartSearchAndType()
        keyboardSelectionClose(nested = false, press = ::backKey)
    }

    @Test
    fun p4Ac3M5KeyboardThenSelectionThenCloseOnStartWithEsc() {
        openStartSearchAndType()
        keyboardSelectionClose(nested = false, press = ::escKey)
    }

    @Test
    fun p4Ac3M5KeyboardThenSelectionThenCloseOnANestedListWithBack() {
        openNestedSearchAndType()
        keyboardSelectionClose(nested = true, press = ::backKey)
    }

    @Test
    fun p4Ac3M5KeyboardThenSelectionThenCloseOnANestedListWithEsc() {
        openNestedSearchAndType()
        keyboardSelectionClose(nested = true, press = ::escKey)
    }

    /**
     * Rafael 2026-12-17 ("Klawiatura wszędzie"): with a selection and the keyboard up, press 1 hides
     * the keyboard and keeps the selection, press 2 clears the selection, press 3 closes.
     */
    private fun keyboardSelectionClose(nested: Boolean, press: () -> Unit) {
        composeRule.onNode(hit(2L, nested)).performTouchInput { longClick() }
        scene.settle()
        if (!imeVisible()) {
            field().performClick()
            scene.settle()
        }
        assertEquals("one hit selected", setOf(2L), selectedHits(nested))
        awaitKeyboard(true)
        press()
        assertStep("press 1 hides the keyboard", keyboard = false, open = true, query = QUERY, nested = nested)
        assertEquals("press 1 keeps the selection", setOf(2L), selectedHits(nested))
        press()
        assertEquals("press 2 clears the selection", emptySet<Long>(), selectedHits(nested))
        assertStep("press 2 keeps Search", keyboard = false, open = true, query = QUERY, nested = nested)
        press()
        assertStep("press 3 closes", keyboard = false, open = false, query = "", nested = nested)
    }

    @Test
    fun p4Ac5Ac6EscIsOneStepAndAKeyCloseReturnsFocusToStartsField() {
        openStartSearchAndType()
        escKey()
        assertStep("ESC 1 hides the keyboard", keyboard = false, open = true, query = QUERY)
        instrumentation.setInTouchMode(false)
        scene.settle()
        escKey()
        assertStep("ESC 2 closes", keyboard = false, open = false, query = "")
        composeRule.onNode(startField(), useUnmergedTree = false).assertIsFocused()
        escKey()
        assertEquals("ESC with Search closed adds nothing", START, scene.currentRoute())
        assertEquals("no Search", 0, scene.count(hasTestTag(DocumentListTestTags.SearchOverlay)))
    }

    @Test
    fun p4Ac5HeldEscAndItsKeyUpAddNoStep() {
        openStartSearchAndType()
        composeRule.onNode(hit(2L, nested = false)).performTouchInput { longClick() }
        scene.settle()
        escKey()
        assertStep("ESC hides the keyboard", keyboard = false, open = true, query = QUERY)
        assertEquals("the selection stays", setOf(2L), selectedHits(nested = false))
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
        assertEquals("the held ESC cleared the selection once", emptySet<Long>(), selectedHits(nested = false))
        assertStep("repeats and the key-up did not close Search", keyboard = false, open = true, query = QUERY)
    }

    private fun openStartSearchAndType() {
        scene.start(folders = emptyList(), documents = DOCUMENTS, startOnHome = true)
        composeRule.onNode(startField(), useUnmergedTree = true).performClick()
        scene.settle()
        field().performTextInput(QUERY)
        scene.settle()
        awaitKeyboard(true)
    }

    private fun openNestedSearchAndType(): String? {
        scene.start(folders = emptyList(), documents = DOCUMENTS, startOnHome = true)
        scene.openList(DocumentListFilter.ALL)
        val listRoute = scene.currentRoute()
        assertTrue("a nested list is open: $listRoute", listRoute != START)
        composeRule.onNode(
            hasContentDescription(scene.string(R.string.search_documents_pro)) and
                hasAnyAncestor(hasTestTag(DocumentListTestTags.TopBar))
        ).performClick()
        scene.settle()
        field().performTextInput(QUERY)
        scene.settle()
        awaitKeyboard(true)
        return listRoute
    }

    private fun startField(): SemanticsMatcher =
        hasTestTag(DocumentListTestTags.HomeSearchField) and hasAnyAncestor(hasTestTag(DocumentListTestTags.TopBar))

    private fun field() =
        composeRule.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag(DocumentListTestTags.SearchField)))

    private fun backKey() {
        Espresso.pressBackUnconditionally()
        scene.settle()
    }

    private fun escKey() {
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_ESCAPE)
        scene.settle()
    }

    private fun assertStep(step: String, keyboard: Boolean, open: Boolean, query: String, nested: Boolean = false) {
        if (!keyboard) awaitKeyboard(false)
        val fieldCount = scene.count(hasSetTextAction() and hasAnyAncestor(hasTestTag(DocumentListTestTags.SearchField)))
        val searchOpen = if (nested) fieldCount > 0 else scene.count(hasTestTag(DocumentListTestTags.SearchOverlay)) > 0
        val seen = "keyboard=${imeVisible()} open=$searchOpen query='${scene.viewModel.searchQuery.value}'"
        Log.i(LOG_TAG, "$step: $seen")
        assertEquals("$step: keyboard ($seen)", keyboard, imeVisible())
        assertEquals("$step: Search open ($seen)", open, searchOpen)
        assertEquals("$step: query ($seen)", query, scene.viewModel.searchQuery.value)
        if (open) assertEquals("$step: the field keeps the query", 1, scene.count(hasSetTextAction() and hasText(query)))
    }

    private fun awaitKeyboard(visible: Boolean) {
        val reached = runCatching { composeRule.waitUntil(KEYBOARD_TIMEOUT_MILLIS) { imeVisible() == visible } }.isSuccess
        assertTrue("the soft keyboard never became visible=$visible; the window needs focus", reached)
    }

    private fun imeVisible(): Boolean {
        var visible = false
        composeRule.activityRule.scenario.onActivity { activity ->
            visible = ViewCompat.getRootWindowInsets(activity.window.decorView)
                ?.isVisible(WindowInsetsCompat.Type.ime()) == true
        }
        return visible
    }

    private fun inOverlay(): SemanticsMatcher = hasAnyAncestor(hasTestTag(DocumentListTestTags.SearchOverlay))

    private fun hit(id: Long, nested: Boolean): SemanticsMatcher =
        if (nested) {
            hasTestTag(DocumentListTestTags.card(id))
        } else {
            inOverlay() and (hasTestTag(DocumentListTestTags.card(id)) or
                (hasTestTag(DocumentListTestTags.HomeRecentCard) and hasAnyDescendant(hasText("Document $id", substring = true))))
        }

    private fun selectedHits(nested: Boolean): Set<Long> = IDS.filter { id ->
        scene.count(isSelected() and (hit(id, nested) or hasAnyAncestor(hit(id, nested)))) > 0
    }.toSet()

    private companion object {
        const val QUERY = "Document"
        const val START = "start"
        const val LOG_TAG = "SearchBackKeyHosted"
        const val KEYBOARD_TIMEOUT_MILLIS = 5_000L
        const val HELD_REPEATS = 3
        val IDS = setOf(1L, 2L, 3L)

        /** Newest first, as the recent query returns them; synthetic, without thumbnails. */
        val DOCUMENTS = listOf(3L, 2L, 1L).map { id -> viewModelTestDocument(id = id, thumbnailRef = null) }
    }
}
