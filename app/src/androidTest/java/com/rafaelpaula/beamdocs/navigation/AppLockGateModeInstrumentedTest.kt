package com.rafaelpaula.beamdocs.navigation

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.applock.AppLockGate
import com.rafaelpaula.beamdocs.core.security.AppLockGateMode
import com.rafaelpaula.beamdocs.core.ui.R as CoreUiR
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** What the lock gate says and offers in each of its two states (`applock-no-device-lock`, AC2). */
@RunWith(AndroidJUnit4::class)
class AppLockGateModeInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var unlockClicks = 0
    private var setDeviceLockClicks = 0

    @Test
    fun withoutADeviceLockTheOnlyButtonLeadsToSettingOne() {
        show(AppLockGateMode.DeviceLockRequired)

        assertShown(CoreUiR.string.app_lock_locked_title, 1)
        assertShown(CoreUiR.string.app_lock_device_lock_required, 1)
        assertShown(CoreUiR.string.app_lock_locked_body, 0)
        assertShown(CoreUiR.string.app_lock_unlock_action, 0)
        clickTheOnlyButton(CoreUiR.string.app_lock_set_device_lock_action)

        assertEquals("setup clicks", 1, setDeviceLockClicks)
        assertEquals("unlock clicks", 0, unlockClicks)
    }

    @Test
    fun withoutADeviceLockTheButtonStaysEnabledWhateverIsPending() {
        show(AppLockGateMode.DeviceLockRequired, promptPending = true)

        composeRule.onNode(button(CoreUiR.string.app_lock_set_device_lock_action)).assertIsEnabled()
    }

    @Test
    fun withADeviceLockTheOnlyButtonUnlocks() {
        show(AppLockGateMode.Unlock)

        assertShown(CoreUiR.string.app_lock_locked_title, 1)
        assertShown(CoreUiR.string.app_lock_locked_body, 1)
        assertShown(CoreUiR.string.app_lock_device_lock_required, 0)
        assertShown(CoreUiR.string.app_lock_set_device_lock_action, 0)
        clickTheOnlyButton(CoreUiR.string.app_lock_unlock_action)

        assertEquals("unlock clicks", 1, unlockClicks)
        assertEquals("setup clicks", 0, setDeviceLockClicks)
    }

    @Test
    fun withADeviceLockTheButtonWaitsForThePendingPrompt() {
        show(AppLockGateMode.Unlock, promptPending = true)

        composeRule.onNode(button(CoreUiR.string.app_lock_unlock_action)).assertIsNotEnabled()
    }

    private fun show(mode: AppLockGateMode, promptPending: Boolean = false) {
        composeRule.setContent {
            ScannerAppTheme {
                AppLockGate(
                    isLocked = true,
                    mode = mode,
                    authenticationPromptPending = promptPending,
                    onUnlockClick = { unlockClicks++ },
                    onSetDeviceLockClick = { setDeviceLockClicks++ }
                )
            }
        }
        composeRule.waitForIdle()
    }

    private fun assertShown(id: Int, count: Int) {
        composeRule.onAllNodesWithText(string(id), useUnmergedTree = true).assertCountEquals(count)
    }

    private fun clickTheOnlyButton(label: Int) {
        composeRule.onAllNodes(insideTheGate).assertCountEquals(1)
        composeRule.onNode(button(label)).assertIsEnabled().performClick()
        composeRule.waitForIdle()
    }

    private fun button(label: Int): SemanticsMatcher = hasText(string(label)) and insideTheGate

    /** The gate itself is clickable, to swallow taps, and carries the title. */
    private val insideTheGate: SemanticsMatcher
        get() = hasClickAction() and !hasText(string(CoreUiR.string.app_lock_locked_title))

    private fun string(id: Int): String =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(id)
}
