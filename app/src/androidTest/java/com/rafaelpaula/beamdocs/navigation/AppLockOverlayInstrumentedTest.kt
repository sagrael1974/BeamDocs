package com.rafaelpaula.beamdocs.navigation

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.ui.R as CoreUiR
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The production lock overlay in the production shell, over a fake device lock and the real
 * `AppLockViewModel` (`applock-no-device-lock`, AC5). The letters are the points of AC5. Every
 * credential prompt and every plain start is recorded, none leaves the app.
 */
@RunWith(AndroidJUnit4::class)
class AppLockOverlayInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var starts: NoKeyguardContext
    private var startFailure: (String?) -> RuntimeException? = { null }
    private val scene = AppShellLockScene().apply {
        snackbar = false
        wrapContext = { base ->
            NoKeyguardContext(base).also { context ->
                context.failure = { startFailure(it.action) }
                starts = context
            }
        }
    }
    private val lockState get() = scene.viewModel.uiState.value

    /** (a) */
    @Test
    fun firstShownWithoutADeviceLockAsksForOne() {
        show(FakeDeviceCredential(available = false))

        assertAsksForADeviceLock()
        assertLockedAndNotPending()
    }

    /** (a) */
    @Test
    fun firstShownWithADeviceLockOffersUnlock() {
        show(FakeDeviceCredential(available = true))

        assertOffersUnlock()
        assertLockedAndNotPending()
    }

    /** (b), and setting a lock alone opens nothing. */
    @Test
    fun aDeviceLockSetWhileAwayIsSeenOnResume() {
        val device = FakeDeviceCredential(available = false)
        show(device)
        val activity = composeRule.activity

        device.available = true
        composeRule.waitForIdle()
        assertAsksForADeviceLock()
        pauseAndResume()

        assertSame("activity", activity, composeRule.activity)
        assertOffersUnlock()
        assertLockedAndNotPending()
    }

    /** (b) */
    @Test
    fun aDeviceLockRemovedWhileAwayIsSeenOnResume() {
        val device = FakeDeviceCredential(available = true)
        show(device)
        val activity = composeRule.activity

        device.available = false
        composeRule.waitForIdle()
        assertOffersUnlock()
        pauseAndResume()

        assertSame("activity", activity, composeRule.activity)
        assertAsksForADeviceLock()
        assertLockedAndNotPending()
    }

    /** (c) */
    @Test
    fun aRecreatedActivityReadsTheDeviceAgain() {
        val device = FakeDeviceCredential(available = true)
        showInActivity(device)
        assertOffersUnlock()

        listOf(false, true).forEach { available ->
            val before = composeRule.activity
            val readsBefore = device.reads
            device.available = available
            composeRule.activityRule.scenario.recreate()
            showInActivity(device)

            assertNotSame("activity", before, composeRule.activity)
            assertTrue("the device was read again", device.reads > readsBefore)
            if (available) assertOffersUnlock() else assertAsksForADeviceLock()
            assertLockedAndNotPending()
        }
    }

    /** (d), with the production owner over a context that has no `KeyguardManager`. */
    @Test
    fun aDeviceWithoutAKeyguardServiceAsksForADeviceLock() {
        show(device = null)

        assertAsksForADeviceLock()
        assertLockedAndNotPending()
    }

    /**
     * (e), the reported defect: the lock is gone by the time of the tap, so Android gives no
     * prompt. Before the fix the tap changed nothing and said nothing.
     */
    @Test
    fun unlockWithoutAPromptSaysADeviceLockIsNeeded() {
        show(FakeDeviceCredential(available = true, confirm = null))

        tap(CoreUiR.string.app_lock_unlock_action)

        assertAsksForADeviceLock()
        assertPromptLaunches(0)
        assertPlainStarts()
        assertLockedAndNotPending()
    }

    /** (f) */
    @Test
    fun aPromptThatCannotStartCanBeTriedAgain() {
        show(FakeDeviceCredential(available = true))

        listOf(ActivityNotFoundException("synthetic"), SecurityException("synthetic")).forEach { failure ->
            scene.registry.failure = failure
            tap(CoreUiR.string.app_lock_unlock_action)
            assertPromptLaunches(0)
            assertOffersUnlock()
            assertLockedAndNotPending()
        }
        scene.registry.failure = null
        tap(CoreUiR.string.app_lock_unlock_action)

        assertPromptLaunches(1)
        assertTrue("prompt pending", lockState.authenticationPromptPending)
        assertTrue("still locked", lockState.isLocked)
    }

    /** (g) */
    @Test
    fun aCancelledPromptKeepsTheAppLockedAndTheButtonEnabled() {
        show(FakeDeviceCredential(available = true))
        tap(CoreUiR.string.app_lock_unlock_action)
        button(CoreUiR.string.app_lock_unlock_action).assertIsNotEnabled()

        deliver(Activity.RESULT_CANCELED)

        assertOffersUnlock()
        assertLockedAndNotPending()
    }

    /** (h) */
    @Test
    fun onlyAConfirmedPromptUnlocks() {
        show(FakeDeviceCredential(available = true))
        listOf(Activity.RESULT_CANCELED, Activity.RESULT_FIRST_USER).forEach { resultCode ->
            tap(CoreUiR.string.app_lock_unlock_action)
            assertTrue("locked while the prompt is open", lockState.isLocked)
            deliver(resultCode)
            assertLockedAndNotPending()
        }

        tap(CoreUiR.string.app_lock_unlock_action)
        deliver(Activity.RESULT_OK)

        assertFalse("locked after a confirmed prompt", lockState.isLocked)
        assertFalse("prompt pending", lockState.authenticationPromptPending)
    }

    /** (i) */
    @Test
    fun setupStartsTheFirstScreenThatOpens() {
        show(FakeDeviceCredential(available = false))

        tap(CoreUiR.string.app_lock_set_device_lock_action)

        assertPlainStarts(FakeDeviceCredential.SETUP_ACTIONS[0])
        assertSetupOpenedNothingElse()
    }

    /** (i) */
    @Test
    fun setupFallsBackInOrder() {
        val (first, second, third) = FakeDeviceCredential.SETUP_ACTIONS
        startFailure = { action ->
            when (action) {
                first -> ActivityNotFoundException("synthetic")
                second -> SecurityException("synthetic")
                else -> null
            }
        }
        show(FakeDeviceCredential(available = false))

        tap(CoreUiR.string.app_lock_set_device_lock_action)

        assertPlainStarts(first, second, third)
        assertSetupOpenedNothingElse()
    }

    /** (i) */
    @Test
    fun setupThatOpensNothingCanBeTriedAgain() {
        startFailure = { ActivityNotFoundException("synthetic") }
        show(FakeDeviceCredential(available = false))

        tap(CoreUiR.string.app_lock_set_device_lock_action)
        assertPlainStarts(*FakeDeviceCredential.SETUP_ACTIONS.toTypedArray())
        assertSetupOpenedNothingElse()

        startFailure = { null }
        tap(CoreUiR.string.app_lock_set_device_lock_action)
        assertPlainStarts(*FakeDeviceCredential.SETUP_ACTIONS.toTypedArray(), FakeDeviceCredential.SETUP_ACTIONS[0])
        assertSetupOpenedNothingElse()
    }

    /**
     * (j) The way to the setup screen is an ordinary background: the readable caches are wiped and
     * the app comes back locked. An armed trusted-external marker would skip the wipe on that stop.
     */
    @Test
    fun leavingForSetupIsAnOrdinaryBackground() {
        scene.followsLifecycle = true
        val device = FakeDeviceCredential(available = false)
        show(device)
        assertEquals("wipes before leaving", 0, scene.cleaner.wipes)

        tap(CoreUiR.string.app_lock_set_device_lock_action)
        device.available = true
        device.confirm = Intent(FakeDeviceCredential.CONFIRM_ACTION)
        stopAndStart()

        assertEquals("wipes on the way to setup", 1, scene.cleaner.wipes)
        assertOffersUnlock()
        assertLockedAndNotPending()

        // Nothing is left armed for later either: an unlocked app locks on its next background.
        tap(CoreUiR.string.app_lock_unlock_action)
        deliver(Activity.RESULT_OK)
        assertFalse("locked after a confirmed prompt", lockState.isLocked)
        stopAndStart()
        assertEquals("wipes on the next background", 2, scene.cleaner.wipes)
        assertLockedAndNotPending()
    }

    /** (j) Setup pressed in an unlocked session: the return evaluates the lock instead of skipping it. */
    @Test
    fun setupDoesNotExemptTheNextBackgroundFromTheLock() {
        scene.followsLifecycle = true
        show(FakeDeviceCredential(available = false))
        tap(CoreUiR.string.app_lock_set_device_lock_action)
        composeRule.runOnIdle { scene.viewModel.onUnlockSucceeded() }
        assertFalse("locked", lockState.isLocked)

        stopAndStart()

        assertLockedAndNotPending()
        assertEquals("wipes", 1, scene.cleaner.wipes)
    }

    /** (k) The result arrives before the resume, as Android delivers it. */
    @Test
    fun aDeviceLockRemovedDuringThePromptAsksForOneAfterTheCancel() {
        val device = FakeDeviceCredential(available = true)
        show(device)
        tap(CoreUiR.string.app_lock_unlock_action)
        assertTrue("prompt pending", lockState.authenticationPromptPending)

        composeRule.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        device.available = false
        device.confirm = null
        composeRule.runOnUiThread { scene.registry.deliver(Activity.RESULT_CANCELED) }
        composeRule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        composeRule.waitForIdle()

        assertAsksForADeviceLock()
        assertLockedAndNotPending()
    }

    private fun show(device: FakeDeviceCredential?) {
        scene.deviceCredential = device
        composeRule.setContent { scene.Content() }
        composeRule.waitForIdle()
    }

    /** The rule takes content once per test; a recreated activity needs it again. */
    private fun showInActivity(device: FakeDeviceCredential) {
        scene.deviceCredential = device
        composeRule.runOnUiThread { composeRule.activity.setContent { scene.Content() } }
        composeRule.waitForIdle()
    }

    private fun pauseAndResume() = leaveThrough(Lifecycle.State.STARTED)

    private fun stopAndStart() = leaveThrough(Lifecycle.State.CREATED)

    private fun leaveThrough(state: Lifecycle.State) {
        composeRule.activityRule.scenario.moveToState(state)
        composeRule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        composeRule.waitForIdle()
    }

    private fun deliver(resultCode: Int) {
        composeRule.runOnIdle { scene.registry.deliver(resultCode) }
        composeRule.waitForIdle()
    }

    private fun tap(label: Int) {
        button(label).assertIsEnabled().performClick()
        composeRule.waitForIdle()
    }

    private fun assertAsksForADeviceLock() {
        assertShown(CoreUiR.string.app_lock_device_lock_required, 1)
        assertShown(CoreUiR.string.app_lock_locked_body, 0)
        assertShown(CoreUiR.string.app_lock_unlock_action, 0)
        button(CoreUiR.string.app_lock_set_device_lock_action).assertIsEnabled()
    }

    private fun assertOffersUnlock() {
        assertShown(CoreUiR.string.app_lock_locked_body, 1)
        assertShown(CoreUiR.string.app_lock_device_lock_required, 0)
        assertShown(CoreUiR.string.app_lock_set_device_lock_action, 0)
        button(CoreUiR.string.app_lock_unlock_action).assertIsEnabled()
    }

    private fun assertLockedAndNotPending() {
        assertTrue("still locked", lockState.isLocked)
        assertFalse("prompt pending", lockState.authenticationPromptPending)
    }

    private fun assertSetupOpenedNothingElse() {
        assertPromptLaunches(0)
        assertAsksForADeviceLock()
        assertLockedAndNotPending()
    }

    private fun assertPromptLaunches(count: Int) =
        assertEquals("activity-result launches", count, scene.registry.launches.size)

    private fun assertPlainStarts(vararg actions: String) =
        assertEquals("plain activity starts", actions.toList(), starts.started.map { it.action })

    private fun button(label: Int) = composeRule.onNode(
        hasText(string(label)) and hasClickAction() and !hasText(string(CoreUiR.string.app_lock_locked_title))
    )

    private fun assertShown(id: Int, count: Int) {
        composeRule.onAllNodesWithText(string(id), useUnmergedTree = true).assertCountEquals(count)
    }

    private fun string(id: Int): String =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(id)
}
