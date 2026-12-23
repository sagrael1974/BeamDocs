package com.rafaelpaula.beamdocs.navigation

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.ui.R as CoreUiR
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The production lock overlay in the production shell, over a fake device lock and the real
 * `AppLockViewModel` (`applock-no-device-lock`, AC5).
 */
@RunWith(AndroidJUnit4::class)
class AppLockOverlayInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var starts: NoKeyguardContext
    private val scene = AppShellLockScene().apply {
        snackbar = false
        wrapContext = { base -> NoKeyguardContext(base).also { starts = it } }
    }

    /**
     * AC5 (e), the reported defect: the lock is gone by the time of the tap, so Android gives no
     * prompt. Before the fix the tap changed nothing and said nothing.
     */
    @Test
    fun unlockWithoutAPromptSaysADeviceLockIsNeeded() {
        scene.deviceCredential = FakeDeviceCredential(available = true, confirm = null)
        composeRule.setContent { scene.Content() }
        composeRule.waitForIdle()

        button(CoreUiR.string.app_lock_unlock_action).performClick()
        composeRule.waitForIdle()

        assertShown(CoreUiR.string.app_lock_device_lock_required, 1)
        assertShown(CoreUiR.string.app_lock_unlock_action, 0)
        button(CoreUiR.string.app_lock_set_device_lock_action).assertIsEnabled()
        assertEquals("activity-result launches", emptyList<Any?>(), scene.registry.launches.toList())
        assertEquals("plain activity starts", 0, starts.started.size)
        val state = scene.viewModel.uiState.value
        assertFalse("prompt pending", state.authenticationPromptPending)
        assertTrue("still locked", state.isLocked)
    }

    private fun button(label: Int) = composeRule.onNode(
        hasText(string(label)) and hasClickAction() and !hasText(string(CoreUiR.string.app_lock_locked_title))
    )

    private fun assertShown(id: Int, count: Int) {
        composeRule.onAllNodesWithText(string(id), useUnmergedTree = true).assertCountEquals(count)
    }

    private fun string(id: Int): String =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(id)
}
