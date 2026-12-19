package com.rafaelpaula.beamdocs.documents.ui.list

import android.view.KeyEvent
import androidx.activity.ComponentActivity
import android.util.Log
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.ui.list.SearchBackKeySteps.Companion.NO_HIT_QUERY
import com.rafaelpaula.beamdocs.documents.ui.list.components.FolderInteriorTestTags
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubTestTags
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * szukaj-b P4 on every host ([SearchHost]: Start, Dokumenty Wszystkie and Foldery, a nested list,
 * a folder interior), over the shared [SearchBackKeySteps] with the device's real soft keyboard:
 * P4-AC2 (blank / hits / no hits, Back and ESC), P4-AC4 (the next Back after the close, return from
 * Detail, a recreation), P4-AC5 (ESC from a focused result row), P4-AC6 (a key close focuses the
 * opener ten times in a row, the arrow pressed with Enter too) and two quick Backs with the keyboard
 * up. Synthetic documents only.
 */
@RunWith(Parameterized::class)
internal class SearchBackKeyHostsInstrumentedTest(private val host: SearchHost) {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val steps = SearchBackKeySteps(composeRule)
    private val scene = steps.scene

    @After
    fun tearDown() = steps.tearDown()

    /** P4-AC2: keyboard up = two presses, hidden = one; after each press keyboard, query and Search. */
    @Test
    fun p4Ac2KeyboardUpTakesTwoPressesForBlankHitsAndNoHitsWithBackAndEsc() {
        steps.start(host)
        listOf("", host.hitQuery, NO_HIT_QUERY).forEach { query ->
            listOf<Pair<String, () -> Unit>>("Back" to { steps.backKey() }, "ESC" to { steps.escKey() }).forEach { (key, press) ->
                steps.openSearch(host, query)
                press()
                steps.assertStep(host, "'$query' $key 1 hides the keyboard", keyboard = false, open = true, query = query)
                press()
                steps.assertStep(host, "'$query' $key 2 closes", keyboard = false, open = false, query = "")
            }
        }
    }

    /** P4-AC4: after the close the next Back does what it does without Search. */
    @Test
    fun p4Ac4TheNextBackAfterTheCloseIsTodays() {
        steps.start(host)
        val route = scene.currentRoute()
        steps.openSearch(host, host.hitQuery)
        steps.backKey()
        steps.backKey()
        steps.assertStep(host, "closed", keyboard = false, open = false, query = "")
        assertEquals("the close stays on the screen", route, scene.currentRoute())
        when (host) {
            SearchHost.Start, SearchHost.DokumentyAll, SearchHost.DokumentyFolders -> assertFalse(
                "a root passes the next Back on (Start leaves the app, Dokumenty goes to Start in the shell)",
                composeRule.activity.onBackPressedDispatcher.hasEnabledCallbacks()
            )
            SearchHost.NestedList -> {
                steps.backKey()
                assertEquals("the nested list returns to its origin", DocumentsHostedRouteScene.START, scene.currentRoute())
            }
            SearchHost.FolderInterior -> {
                steps.backKey()
                assertEquals("the folder returns to the hub", 0, scene.count(hasTestTag(FolderInteriorTestTags.Bar)))
                assertEquals("the hub is shown", 1, scene.count(hasTestTag(FolderHubTestTags.Grid)))
            }
        }
    }

    /** P4-AC4: back from Detail, Search shows its query and hits with the keyboard hidden; one Back closes. */
    @Test
    fun p4Ac4AReturnFromDetailKeepsSearchAndOneBackClosesIt() {
        assumeTrue("a host whose Search hits are document cards", host in DOCUMENT_HIT_HOSTS)
        steps.start(host)
        steps.openSearch(host, host.hitQuery)
        steps.clickAndSettle(hitRow())
        assertEquals("Detail is open", DocumentsHostedRouteScene.DETAIL, scene.currentRoute())
        Log.i(SearchBackKeySteps.LOG_TAG, "RECORD $host on Detail: keyboard=${steps.imeVisible()}")
        steps.backKey()
        Log.i(SearchBackKeySteps.LOG_TAG, "RECORD $host back from Detail: keyboard=${steps.imeVisible()} open=${steps.isOpen(host)}")
        steps.assertStep(host, "back from Detail", keyboard = false, open = true, query = host.hitQuery)
        assertTrue("the hits are shown", scene.count(steps.hit(2L, host.overlay)) > 0)
        steps.backKey()
        steps.assertStep(host, "one Back closes", keyboard = false, open = false, query = "")
    }

    /** P4-AC4: a recreation (as on rotation) keeps Search and its query; Back then follows the table. */
    @Test
    fun p4Ac4ARecreationKeepsSearchAndBackFollowsTheTable() {
        val restoration = StateRestorationTester(composeRule)
        steps.start(host, restoration)
        steps.openSearch(host, host.hitQuery)
        restoration.emulateSavedInstanceStateRestore()
        scene.settle()
        steps.assertStep(host, "recreated", keyboard = steps.imeVisible(), open = true, query = host.hitQuery)
        if (steps.imeVisible()) {
            steps.backKey()
            steps.assertStep(host, "Back hides the keyboard", keyboard = false, open = true, query = host.hitQuery)
        }
        steps.backKey()
        steps.assertStep(host, "Back closes", keyboard = false, open = false, query = "")
    }

    /** P4-AC5: ESC from a focused result row follows the table: Search closes, focus returns. */
    @Test
    fun p4Ac5EscFromAFocusedResultRowClosesSearch() {
        assumeTrue("a host whose Search hits are document cards", host in DOCUMENT_HIT_HOSTS)
        steps.start(host)
        steps.openSearch(host, host.hitQuery)
        steps.escKey()
        steps.focusByKeyboard(hitRow())
        steps.escKey()
        steps.assertStep(host, "ESC from a row closes", keyboard = false, open = false, query = "")
        assertTrue("the opener is focused", steps.openerIsFocused(host))
    }

    /** P4-AC6: ten key closes in a row each focus the opener, which may be composed only after the close. */
    @Test
    fun p4Ac6AKeyCloseFocusesTheOpenerTenTimesInARow() {
        steps.start(host)
        repeat(KEY_CLOSE_ROUNDS) { round ->
            steps.openSearch(host, host.hitQuery)
            steps.escKey()
            steps.instrumentation.setInTouchMode(false)
            scene.settle()
            steps.escKey()
            steps.assertStep(host, "round $round closed", keyboard = false, open = false, query = "")
            assertTrue("round $round: the opener is focused", steps.openerIsFocused(host))
        }
    }

    /** P4-AC6: the arrow pressed with Enter in keyboard mode is a key close: focus returns to the opener. */
    @Test
    fun p4Ac6TheArrowPressedWithEnterReturnsFocus() {
        steps.start(host)
        steps.openSearch(host, host.hitQuery)
        steps.escKey()
        steps.focusByKeyboard(
            composeRule.onAllNodes(hasContentDescription(scene.string(R.string.cd_search_close)) and hasClickAction()).onFirst()
        )
        steps.enterKey()
        steps.assertStep(host, "Enter on the arrow closes", keyboard = false, open = false, query = "")
        assertTrue("the opener is focused", steps.openerIsFocused(host))
    }

    /**
     * Two quick Backs to the app with the keyboard up, nothing settled in between: the first hides
     * the keyboard, the second closes, although the window's insets still show the keyboard.
     */
    @Test
    fun twoQuickBacksWithTheKeyboardUpCloseSearch() {
        steps.start(host)
        steps.openSearch(host, host.hitQuery)
        composeRule.runOnUiThread {
            repeat(2) { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        }
        scene.settle()
        steps.assertStep(host, "two quick Backs", keyboard = false, open = false, query = "")
    }

    /**
     * A hide the app's handler asked for counts only for that keyboard: after the field is tapped
     * and the keyboard is up again, the next Back hides it and Search stays; then Back closes.
     */
    @Test
    fun aHideRequestEndsWhenTheFieldBringsTheKeyboardBack() {
        steps.start(host)
        steps.openSearch(host, host.hitQuery)
        appBack()
        steps.assertStep(host, "Back hides", keyboard = false, open = true, query = host.hitQuery)
        steps.clickAndSettle(steps.field())
        steps.awaitKeyboard(true)
        appBack()
        steps.assertStep(host, "Back with the keyboard up again hides", keyboard = false, open = true, query = host.hitQuery)
        appBack()
        steps.assertStep(host, "then Back closes", keyboard = false, open = false, query = "")
    }

    /** The field tapped while the asked-for hide is still on its way: Back with the keyboard up still hides first. */
    @Test
    fun aHideCutShortByATapOnTheFieldLeavesNoStaleRequest() {
        steps.start(host)
        steps.openSearch(host, host.hitQuery)
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        steps.field().performClick()
        scene.settle()
        steps.awaitKeyboard(true)
        appBack()
        steps.assertStep(host, "Back with the keyboard up hides", keyboard = false, open = true, query = host.hitQuery)
        appBack()
        steps.assertStep(host, "then Back closes", keyboard = false, open = false, query = "")
    }

    /** Back hides, a pause, then one Back closes: the request ends with the hidden keyboard. */
    @Test
    fun aHideThenAPauseThenOneBackCloses() {
        steps.start(host)
        steps.openSearch(host, host.hitQuery)
        appBack()
        steps.assertStep(host, "Back hides", keyboard = false, open = true, query = host.hitQuery)
        android.os.SystemClock.sleep(PAUSE_MILLIS)
        appBack()
        steps.assertStep(host, "one Back closes", keyboard = false, open = false, query = "")
    }

    /** One Back handed to the app's dispatcher, the path on which the app's handler hides the keyboard itself. */
    private fun appBack() {
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        scene.settle()
    }

    /** Recorded only: two quick Back key events while the IME is up go to the IME window first. */
    @Test
    fun twoQuickBackKeysWithTheKeyboardUpAreRecorded() {
        steps.start(host)
        steps.openSearch(host, host.hitQuery)
        steps.instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        steps.instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        scene.settle()
        steps.awaitKeyboard(false)
        Log.i(SearchBackKeySteps.LOG_TAG, "RECORD $host two quick Back keys: open=${steps.isOpen(host)} query='${steps.query(host)}'")
    }

    private fun hitRow() = composeRule.onAllNodes(
        hasClickAction() and (steps.hit(2L, host.overlay) or hasAnyAncestor(steps.hit(2L, host.overlay)))
    ).onFirst()

    companion object {
        private const val KEY_CLOSE_ROUNDS = 10
        private const val PAUSE_MILLIS = 1_500L
        private val DOCUMENT_HIT_HOSTS = setOf(SearchHost.Start, SearchHost.NestedList, SearchHost.FolderInterior)

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun hosts(): List<SearchHost> = SearchHost.entries
    }
}
