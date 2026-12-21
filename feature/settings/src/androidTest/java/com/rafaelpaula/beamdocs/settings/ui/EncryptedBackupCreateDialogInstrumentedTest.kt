package com.rafaelpaula.beamdocs.settings.ui

import android.annotation.SuppressLint
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BEAM_DIALOG_CONFIRM_SPINNER_TAG
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * B3 on the real create dialog (and the shared dialog as restore opens it), hosted with the state
 * the coordinator would give it: AC1 busy, the dialog half of AC3 (cancel wipes, no password in
 * saved state), AC4 the password rule as the dialog applies it, AC5 show / hide.
 *
 * Busy cases stop the test clock: the confirm's spinner animates forever.
 */
@RunWith(AndroidJUnit4::class)
class EncryptedBackupCreateDialogInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test
    fun whileCreatingTheDialogStaysBusyAndTakesNoSecondPassword() {
        val host = PasswordDialogHost(busyOnConfirm = true)
        composeRule.setContent { SettingsTestScene { host.Content() } }
        val disabledInk = ink()
        typeBoth(PASSWORD)
        confirm().assertIsEnabled()
        val enabledInk = ink()

        // The first confirm and a second one in the same frame, before anything recomposes.
        composeRule.mainClock.autoAdvance = false
        val click = confirm().fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        composeRule.runOnUiThread {
            click()
            click()
        }
        composeRule.mainClock.advanceTimeBy(FRAMES_MS)
        assertEquals("exactly one non-empty hand-over", listOf(PASSWORD), host.confirmed)

        composeRule.onNode(hasTestTag(BEAM_DIALOG_CONFIRM_SPINNER_TAG), useUnmergedTree = true).assertExists()
        confirm().assertIsNotEnabled()
        cancel().assertIsNotEnabled()
        composeRule.onNode(hasText(string(R.string.encrypted_backup_include_signature)) and isToggleable())
            .assertIsNotEnabled()
        val fields = composeRule.onAllNodes(IsTextField and InDialog).assertCountEquals(2)
        repeat(2) { index ->
            fields[index].assertIsNotEnabled()
            assertEquals("", fields[index].fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        }
        composeRule.onAllNodes(hasContentDescription(string(R.string.encrypted_backup_password_show)))
            .assertCountEquals(0)
        val busyInk = ink()
        assertEquals("busy keeps the enabled label colour", enabledInk, busyInk)
        assertNotEquals("the enabled label colour is not the disabled one", disabledInk, busyInk)

        confirm().performClick()
        pressBack()
        tapOutside()
        composeRule.mainClock.advanceTimeBy(FRAMES_MS)
        title().assertExists()
        assertEquals("Back and an outside tap do not dismiss", 0, host.dismissals)
        assertEquals("a click on the busy confirm hands nothing", listOf(PASSWORD), host.confirmed)

        composeRule.runOnUiThread { host.running = false; host.open = false }
        composeRule.mainClock.advanceTimeBy(FRAMES_MS)
        composeRule.mainClock.autoAdvance = true
    }

    /** Also the control for the busy case: Back and the outside tap used there do dismiss when idle. */
    @Test
    fun cancelBackAndOutsideTapBeforeConfirmWipeBothFieldsAndHandNothing() {
        val host = PasswordDialogHost()
        composeRule.setContent { SettingsTestScene { host.Content() } }
        val exits = listOf<() -> Unit>({ cancel().performClick() }, ::pressBack, ::tapOutside)
        exits.forEachIndexed { index, exit ->
            typeBoth(PASSWORD)
            exit()
            composeRule.waitForIdle()
            assertEquals("exit $index dismisses", index + 1, host.dismissals)
            composeRule.onAllNodesWithText(string(R.string.encrypted_backup_password_title)).assertCountEquals(0)
            composeRule.runOnIdle { host.open = true }
            val fields = composeRule.onAllNodes(IsTextField and InDialog).assertCountEquals(2)
            repeat(2) { assertEquals("", fields[it].fetchSemanticsNode().config[SemanticsProperties.EditableText].text) }
        }
        assertEquals(emptyList<String>(), host.confirmed)
    }

    @Test
    fun theConfirmFollowsThePasswordRule() {
        composeRule.setContent { SettingsTestScene { PasswordDialogHost().Content() } }
        val mismatch = string(R.string.encrypted_backup_password_mismatch)
        val fields = composeRule.onAllNodes(IsTextField and InDialog)

        fields[0].performTextInput("abcdefg")
        fields[1].performTextInput("abcdefg")
        confirm().assertIsNotEnabled()
        composeRule.onAllNodesWithText(mismatch).assertCountEquals(0)

        fields[0].performTextReplacement("abcdefgh")
        fields[1].performTextReplacement("abcdefgh")
        confirm().assertIsEnabled()
        composeRule.onAllNodesWithText(mismatch).assertCountEquals(0)

        fields[1].performTextReplacement("abcdefgX")
        confirm().assertIsNotEnabled()
        composeRule.onNode(hasText(mismatch)).assertIsDisplayed()
    }

    @Test
    fun eachFieldIsHiddenByDefaultCanBeShownAndIsHiddenAgainOnReopen() {
        val host = PasswordDialogHost()
        composeRule.setContent { SettingsTestScene { host.Content() } }
        val show = string(R.string.encrypted_backup_password_show)
        val hide = string(R.string.encrypted_backup_password_hide)
        val buttons = showButtons(show, 2)
        repeat(2) { buttons[it].assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).assertHasClickAction() }
        showButtons(hide, 0)

        val fields = composeRule.onAllNodes(IsTextField and InDialog)
        fields[0].performTextInput(FIRST)
        fields[1].performTextInput(SECOND)
        assertHidden(FIRST, SECOND)
        recordInputText(fields[0])

        showButtons(show, 2)[0].performClick()
        assertShown(FIRST)
        assertHidden(SECOND)
        showButtons(hide, 1)
        showButtons(show, 1)[0].performClick()
        showButtons(hide, 2)[0].performClick()
        assertShown(SECOND)
        assertHidden(FIRST)

        composeRule.runOnIdle { host.open = false }
        composeRule.runOnIdle { host.open = true }
        showButtons(show, 2)
        showButtons(hide, 0)
        composeRule.onAllNodes(IsTextField and InDialog)[0].performTextInput(FIRST)
        composeRule.onAllNodes(IsTextField and InDialog)[1].performTextInput(SECOND)
        assertHidden(FIRST, SECOND)
    }

    @Test
    fun theRestoreFieldHasTheSameControl() {
        composeRule.setContent { SettingsTestScene { PasswordDialogHost(restore = true).Content() } }
        val show = string(R.string.encrypted_backup_password_show)
        showButtons(show, 1)[0].assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        composeRule.onAllNodes(IsTextField and InDialog).assertCountEquals(1)[0].performTextInput(FIRST)
        assertHidden(FIRST)
        showButtons(show, 1)[0].performClick()
        assertShown(FIRST)
        showButtons(string(R.string.encrypted_backup_password_hide), 1)
    }

    /** The search is proven on a saveable control value of the same composition first. */
    @Test
    fun noTypedPasswordIsInTheSavedInstanceState() {
        val host = PasswordDialogHost()
        composeRule.setContent {
            SettingsTestScene {
                val control by rememberSaveable { mutableStateOf(SAVED_CONTROL) }
                Text(control.take(1))
                host.Content()
            }
        }
        typeBoth(PASSWORD)
        showButtons(string(R.string.encrypted_backup_password_show), 2)[0].performClick()
        composeRule.waitForIdle()

        val saved = Bundle()
        composeRule.runOnUiThread { instrumentation.callActivityOnSaveInstanceState(composeRule.activity, saved) }
        val strings = savedStrings(saved)
        assertTrue("the search finds the saveable control", strings.any { SAVED_CONTROL in it })
        assertEquals("saved strings holding the password", emptyList<String>(), strings.filter { PASSWORD in it })
    }

    private fun typeBoth(password: String) {
        val fields = composeRule.onAllNodes(IsTextField and InDialog).assertCountEquals(2)
        fields[0].performTextInput(password)
        fields[1].performTextInput(password)
    }

    private fun assertHidden(vararg markers: String) = markers.forEach {
        assertEquals("unmerged nodes showing a hidden password", 0, composeRule.nodesShowing(it).size)
    }

    private fun assertShown(marker: String) =
        assertTrue("the shown password is in the tree", composeRule.nodesShowing(marker).isNotEmpty())

    /** Recorded for the coordinator, not asserted: whether InputText carries the raw value while hidden. */
    private fun recordInputText(field: SemanticsNodeInteraction) {
        val raw = field.fetchSemanticsNode().config.getOrNull(SemanticsProperties.InputText)?.text
        Log.i(TAG, "InputText while hidden holds the typed value: ${raw?.contains(FIRST) == true}, defined: ${raw != null}")
    }

    private fun showButtons(description: String, count: Int) =
        composeRule.onAllNodes(hasContentDescription(description)).assertCountEquals(count)

    private fun ink(): Int = inkColor(confirm().captureToImage().asAndroidBitmap())

    private fun confirm() = composeRule.onNode(hasText(string(R.string.encrypted_backup_create_action)) and hasClickAction() and InDialog)

    private fun cancel() = composeRule.onNode(hasText(string(R.string.cancel)) and hasClickAction() and InDialog)

    private fun title() = composeRule.onNode(hasText(string(R.string.encrypted_backup_password_title)))

    /**
     * A real Back key to the dialog's window. The keyboard is hidden first: an open keyboard takes
     * the first Back for itself and the dialog would never see it.
     */
    private fun pressBack() {
        hideKeyboard()
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
    }

    private fun hideKeyboard() {
        val view = (composeRule.onNode(isDialog()).fetchSemanticsNode().root as ViewRootForTest).view
        composeRule.runOnUiThread {
            view.context.getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(view.windowToken, 0)
        }
        SystemClock.sleep(KEYBOARD_SETTLE_MS)
    }

    /** A tap halfway between the status bar and the dialog's surface (the node with its pane title). */
    private fun tapOutside() {
        hideKeyboard()
        val surfaceTop = composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle))
            .fetchSemanticsNode().positionOnScreen.y
        val resources = composeRule.activity.resources
        @SuppressLint("DiscouragedApi", "InternalInsetResource")
        val statusBar = resources.getDimensionPixelSize(resources.getIdentifier("status_bar_height", "dimen", "android"))
        val x = resources.displayMetrics.widthPixels / 2f
        val y = (statusBar + surfaceTop) / 2f
        assertTrue("room above the dialog: surface top $surfaceTop, status bar $statusBar", surfaceTop - statusBar > 40)
        val down = SystemClock.uptimeMillis()
        instrumentation.sendPointerSync(MotionEvent.obtain(down, down, MotionEvent.ACTION_DOWN, x, y, 0))
        instrumentation.sendPointerSync(MotionEvent.obtain(down, down + 50, MotionEvent.ACTION_UP, x, y, 0))
    }

    private fun string(id: Int): String = composeRule.activity.getString(id)

    private companion object {
        const val TAG = "B3DialogTest"
        const val PASSWORD = "QZB3DLG-pass01"
        const val FIRST = "QZB3SHOW-first1"
        const val SECOND = "QZB3SHOW-second2"
        const val SAVED_CONTROL = "QZB3SAVECTRL"
        const val FRAMES_MS = 200L
        const val KEYBOARD_SETTLE_MS = 600L
    }
}
