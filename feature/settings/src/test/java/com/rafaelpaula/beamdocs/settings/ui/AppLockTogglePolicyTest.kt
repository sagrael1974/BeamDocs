package com.rafaelpaula.beamdocs.settings.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class AppLockTogglePolicyTest {
    @Test
    fun `enabling with a device credential asks for confirmation`() {
        val action = AppLockTogglePolicy.toggleAction(
            requestedEnabled = true,
            deviceCredentialAvailable = true
        )

        assertEquals(AppLockToggleAction.RequestDeviceCredential, action)
    }

    @Test
    fun `enabling without a device credential explains the requirement`() {
        val action = AppLockTogglePolicy.toggleAction(
            requestedEnabled = true,
            deviceCredentialAvailable = false
        )

        assertEquals(AppLockToggleAction.ShowDeviceLockRequired, action)
    }

    @Test
    fun `disabling stays immediate and never re-authenticates`() {
        val action = AppLockTogglePolicy.toggleAction(
            requestedEnabled = false,
            deviceCredentialAvailable = true
        )

        assertEquals(AppLockToggleAction.Disable, action)
    }

    @Test
    fun `disabling without a device credential still turns app lock off`() {
        val action = AppLockTogglePolicy.toggleAction(
            requestedEnabled = false,
            deviceCredentialAvailable = false
        )

        assertEquals(AppLockToggleAction.Disable, action)
    }

    @Test
    fun `confirmed credential enables app lock and marks the session unlocked`() {
        val action = AppLockTogglePolicy.credentialResultAction(RESULT_OK)

        assertEquals(AppLockCredentialAction.EnableAndConfirmUnlock, action)
    }

    @Test
    fun `cancelled credential prompt does not enable app lock`() {
        val action = AppLockTogglePolicy.credentialResultAction(RESULT_CANCELED)

        assertEquals(AppLockCredentialAction.Ignore, action)
    }

    private companion object {
        const val RESULT_OK = -1
        const val RESULT_CANCELED = 0
    }
}
