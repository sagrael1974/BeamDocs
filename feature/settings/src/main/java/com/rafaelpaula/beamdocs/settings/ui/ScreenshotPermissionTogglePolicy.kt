package com.rafaelpaula.beamdocs.settings.ui

/**
 * Enabling screenshot access is an informed privacy choice; disabling restores protection
 * immediately and never needs a second confirmation.
 */
internal object ScreenshotPermissionTogglePolicy {
    fun actionFor(requestedEnabled: Boolean): ScreenshotPermissionToggleAction =
        if (requestedEnabled) {
            ScreenshotPermissionToggleAction.ShowConsent
        } else {
            ScreenshotPermissionToggleAction.SaveDisabled
        }
}

internal enum class ScreenshotPermissionToggleAction {
    ShowConsent,
    SaveDisabled
}
