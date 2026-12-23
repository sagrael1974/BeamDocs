package com.rafaelpaula.beamdocs.navigation

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.settings.ui.AppLockCredentialResult
import com.rafaelpaula.beamdocs.settings.ui.SettingsPlatformHost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The credential half of the shell's Settings host (`applock-no-device-lock`, AC7). Without a
 * device credential a request reports `Unavailable` and launches nothing.
 */
@RunWith(AndroidJUnit4::class)
class SettingsPlatformHostInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun requestWithoutACredentialIsUnavailableAndLaunchesNothing() {
        val registry = RecordingActivityResultRegistry()
        val owner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry: ActivityResultRegistry = registry
        }
        val context = NoKeyguardContext(composeRule.activity)
        var trustedStarts = 0
        lateinit var host: SettingsPlatformHost
        composeRule.setContent {
            CompositionLocalProvider(
                LocalContext provides context,
                LocalActivityResultRegistryOwner provides owner
            ) {
                host = rememberSettingsPlatformHost(onTrustedExternalActivityStarted = { trustedStarts++ })
            }
        }
        composeRule.waitForIdle()
        val results = mutableListOf<AppLockCredentialResult>()

        composeRule.runOnUiThread { host.requestDeviceCredential { results += it } }
        composeRule.waitForIdle()

        assertFalse("credential available", host.isDeviceCredentialAvailable())
        assertEquals(listOf<AppLockCredentialResult>(AppLockCredentialResult.Unavailable), results)
        assertEquals("activity-result launches", emptyList<Any?>(), registry.launches.toList())
        assertEquals("plain starts", 0, context.started.size)
        assertEquals("trusted external starts", 0, trustedStarts)
    }
}
