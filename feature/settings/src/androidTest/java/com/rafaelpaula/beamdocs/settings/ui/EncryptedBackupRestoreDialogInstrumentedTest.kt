package com.rafaelpaula.beamdocs.settings.ui

import android.annotation.SuppressLint
import android.os.Bundle
import android.os.SystemClock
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BEAM_DIALOG_CONFIRM_SPINNER_TAG
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * B4 on the real restore dialog, hosted with the state the coordinator would give it: AC1 busy,
 * AC6 the restore rule and the create-only hint, the wrong-password text as a polite live region
 * (and the create mismatch as none), and AC4's saved-state half (no typed password saved).
 *
 * Busy cases stop the test clock: the confirm's spinner animates forever.
 */
@RunWith(AndroidJUnit4::class)
class EncryptedBackupRestoreDialogInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test
    fun whileRestoringTheDialogStaysBusyAndTakesNoSecondPassword() {
        val host = PasswordDialogHost(restore = true, busyOnConfirm = true)
        composeRule.setContent { SettingsTestScene { host.Content() } }
        val disabledInk = ink()
        field().performTextInput(PASSWORD)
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
        field().assertIsNotEnabled()
        assertEquals("", field().fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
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

    /** The control for the busy case: Back and the outside tap used there do dismiss when idle. */
    @Test
    fun backAndOutsideTapDismissTheIdleRestoreDialog() {
        val host = PasswordDialogHost(restore = true)
        composeRule.setContent { SettingsTestScene { host.Content() } }
        listOf(::pressBack, ::tapOutside).forEachIndexed { index, exit ->
            field().performTextInput(PASSWORD)
            exit()
            composeRule.waitForIdle()
            assertEquals("exit $index dismisses", index + 1, host.dismissals)
            composeRule.runOnIdle { host.open = true }
        }
        assertEquals(emptyList<String>(), host.confirmed)
    }

    @Test
    fun theRestoreConfirmIsEnabledFromOneCharacterAndHasNoLengthHint() {
        composeRule.setContent { SettingsTestScene { PasswordDialogHost(restore = true).Content() } }
        confirm().assertIsNotEnabled()
        field().performTextInput("a")
        confirm().assertIsEnabled()
        field().performTextReplacement("abcdefg")
        confirm().assertIsEnabled()
        field().performTextReplacement("")
        confirm().assertIsNotEnabled()
        composeRule.onAllNodesWithText(string(R.string.encrypted_backup_password_hint), useUnmergedTree = true)
            .assertCountEquals(0)
    }

    /** The other half of AC6: the hint stays on create. */
    @Test
    fun theLengthHintStaysOnCreate() {
        composeRule.setContent { SettingsTestScene { PasswordDialogHost().Content() } }
        composeRule.onAllNodesWithText(string(R.string.encrypted_backup_password_hint), useUnmergedTree = true)
            .assertCountEquals(1)
    }

    /**
     * The wrong-password text announces itself (polite live region) on its own node; the editable
     * node never carries the live region, so typing announces nothing.
     */
    @Test
    fun theWrongPasswordTextIsAPoliteLiveRegionAndTheFieldIsNot() {
        val host = PasswordDialogHost(restore = true)
        composeRule.setContent { SettingsTestScene { host.Content() } }
        val wrong = string(R.string.encrypted_restore_wrong_password)
        composeRule.onAllNodesWithText(wrong, useUnmergedTree = true).assertCountEquals(0)
        composeRule.runOnIdle { host.passwordWrong = true }

        val errorNodes = composeRule.nodesShowing(wrong)
        assertEquals("one unmerged node shows the error", 1, errorNodes.size)
        assertEquals(LiveRegionMode.Polite, errorNodes.single().config.getOrNull(SemanticsProperties.LiveRegion))
        val merged = field().fetchSemanticsNode().config
        assertNull("the editable node carries no live region", merged.getOrNull(SemanticsProperties.LiveRegion))

        // Typing keeps the error (only the coordinator clears it) and still announces nothing.
        field().performTextInput(PASSWORD)
        assertEquals(1, composeRule.nodesShowing(wrong).size)
        assertNull(field().fetchSemanticsNode().config.getOrNull(SemanticsProperties.LiveRegion))
    }

    @Test
    fun theCreateMismatchTextIsNoLiveRegion() {
        composeRule.setContent { SettingsTestScene { PasswordDialogHost().Content() } }
        val fields = composeRule.onAllNodes(IsTextField and InDialog).assertCountEquals(2)
        fields[0].performTextInput("abcdefgh")
        fields[1].performTextInput("abcdefgX")
        val mismatch = composeRule.nodesShowing(string(R.string.encrypted_backup_password_mismatch))
        assertTrue("the mismatch text is shown", mismatch.isNotEmpty())
        assertEquals(
            "mismatch nodes with a live region",
            0,
            mismatch.count { it.config.getOrNull(SemanticsProperties.LiveRegion) != null }
        )
    }

    /** The search is proven on a saveable control value of the same composition first. */
    @Test
    fun noTypedRestorePasswordIsInTheSavedInstanceState() {
        val host = PasswordDialogHost(restore = true)
        composeRule.setContent {
            SettingsTestScene {
                val control by rememberSaveable { mutableStateOf(SAVED_CONTROL) }
                Text(control.take(1))
                host.Content()
            }
        }
        composeRule.runOnIdle { host.passwordWrong = true }
        field().performTextInput(PASSWORD)
        composeRule.onAllNodes(hasContentDescription(string(R.string.encrypted_backup_password_show)))
            .assertCountEquals(1)[0].performClick()
        composeRule.waitForIdle()

        val saved = Bundle()
        composeRule.runOnUiThread { instrumentation.callActivityOnSaveInstanceState(composeRule.activity, saved) }
        val strings = savedStrings(saved)
        assertTrue("the search finds the saveable control", strings.any { SAVED_CONTROL in it })
        assertEquals("saved strings holding the password", emptyList<String>(), strings.filter { PASSWORD in it })
    }

    private fun field() = composeRule.onAllNodes(IsTextField and InDialog).assertCountEquals(1)[0]

    private fun ink(): Int = inkColor(confirm().captureToImage().asAndroidBitmap())

    private fun confirm() = composeRule.onNode(hasText(string(R.string.encrypted_restore_action)) and hasClickAction() and InDialog)

    private fun cancel() = composeRule.onNode(hasText(string(R.string.cancel)) and hasClickAction() and InDialog)

    private fun title() = composeRule.onNode(hasText(string(R.string.encrypted_restore_password_title)))

    /** A real Back key; the keyboard is hidden first, or it would take the Back for itself. */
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
        const val PASSWORD = "Synthetic-Marker-0001"
        const val SAVED_CONTROL = "QZB4SAVECTRL"
        const val FRAMES_MS = 200L
        const val KEYBOARD_SETTLE_MS = 600L
    }
}
