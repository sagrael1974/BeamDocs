package com.rafaelpaula.beamdocs.settings.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenshotPermissionTogglePolicyTest {
    @Test
    fun `enabling asks for informed consent before the repository can change`() {
        assertEquals(
            ScreenshotPermissionToggleAction.ShowConsent,
            ScreenshotPermissionTogglePolicy.actionFor(requestedEnabled = true)
        )
    }

    @Test
    fun `disabling restores protection immediately without a second dialog`() {
        assertEquals(
            ScreenshotPermissionToggleAction.SaveDisabled,
            ScreenshotPermissionTogglePolicy.actionFor(requestedEnabled = false)
        )
    }
}
