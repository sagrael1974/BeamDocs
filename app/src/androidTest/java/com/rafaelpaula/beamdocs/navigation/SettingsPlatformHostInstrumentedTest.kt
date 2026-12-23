package com.rafaelpaula.beamdocs.navigation

import android.app.Activity
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.applock.DeviceCredential
import com.rafaelpaula.beamdocs.applock.rememberDeviceCredential
import com.rafaelpaula.beamdocs.settings.ui.AppLockCredentialResult
import com.rafaelpaula.beamdocs.settings.ui.SettingsPlatformHost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The credential half of the shell's Settings host (`applock-no-device-lock`, AC7). Without a
 * device credential a request reports `Unavailable` and launches nothing; with one the prompt is
 * launched and its result code is forwarded.
 */
@RunWith(AndroidJUnit4::class)
class SettingsPlatformHostInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val registry = RecordingActivityResultRegistry()
    private val results = mutableListOf<AppLockCredentialResult>()
    private var trustedStarts = 0
    private lateinit var context: NoKeyguardContext
    private lateinit var host: SettingsPlatformHost

    /** The production owner over a context without a `KeyguardManager`. */
    @Test
    fun requestWithoutAKeyguardManagerIsUnavailableAndLaunchesNothing() =
        assertUnavailable { rememberDeviceCredential() }

    @Test
    fun requestWithoutACredentialIsUnavailableAndLaunchesNothing() =
        assertUnavailable { FakeDeviceCredential(available = false) }

    @Test
    fun requestWithACredentialLaunchesThePromptAndForwardsItsResultCode() {
        val credential = FakeDeviceCredential(available = true)
        compose { credential }
        assertTrue("credential available", host.isDeviceCredentialAvailable())

        listOf(Activity.RESULT_OK, Activity.RESULT_CANCELED).forEach { resultCode ->
            registry.launches.clear()
            results.clear()

            request()
            assertEquals("launched", listOf<Any?>(credential.confirm), registry.launches.toList())
            assertEquals("no result before the prompt answers", emptyList<AppLockCredentialResult>(), results)

            composeRule.runOnUiThread { registry.deliver(resultCode) }
            composeRule.waitForIdle()
            assertEquals(
                listOf<AppLockCredentialResult>(AppLockCredentialResult.Completed(resultCode)),
                results
            )
        }
        assertNoOtherStart()
    }

    private fun assertUnavailable(credential: @Composable () -> DeviceCredential) {
        compose(credential)
        request()

        assertFalse("credential available", host.isDeviceCredentialAvailable())
        assertEquals(listOf<AppLockCredentialResult>(AppLockCredentialResult.Unavailable), results)
        assertEquals("activity-result launches", emptyList<Any?>(), registry.launches.toList())
        assertNoOtherStart()
    }

    private fun assertNoOtherStart() {
        assertEquals("plain starts", 0, context.started.size)
        assertEquals("trusted external starts", 0, trustedStarts)
    }

    private fun request() {
        composeRule.runOnUiThread { host.requestDeviceCredential { results += it } }
        composeRule.waitForIdle()
    }

    private fun compose(credential: @Composable () -> DeviceCredential) {
        val owner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry: ActivityResultRegistry = registry
        }
        context = NoKeyguardContext(composeRule.activity)
        composeRule.setContent {
            CompositionLocalProvider(
                LocalContext provides context,
                LocalActivityResultRegistryOwner provides owner
            ) {
                host = rememberSettingsPlatformHost(
                    onTrustedExternalActivityStarted = { trustedStarts++ },
                    deviceCredential = credential()
                )
            }
        }
        composeRule.waitForIdle()
    }
}
