package com.rafaelpaula.beamdocs.settings.ui

import android.app.Activity

/**
 * Decides what the App Lock switch on the root Settings screen does.
 *
 * App Lock is a UX/security gate backed by the device credential, so enabling it
 * always goes through the system confirmation, while disabling it stays
 * immediate: reaching Settings already requires an unlocked device.
 */
internal object AppLockTogglePolicy {
    fun toggleAction(
        requestedEnabled: Boolean,
        deviceCredentialAvailable: Boolean
    ): AppLockToggleAction = when {
        !requestedEnabled -> AppLockToggleAction.Disable
        deviceCredentialAvailable -> AppLockToggleAction.RequestDeviceCredential
        else -> AppLockToggleAction.ShowDeviceLockRequired
    }

    /**
     * A confirmed credential must both persist the setting and mark the session as
     * unlocked. Without the unlock signal the stale background timestamp from the
     * credential dialog is evaluated against the zero-timeout App Lock policy, and
     * the user is locked out immediately after authenticating.
     */
    fun credentialResultAction(resultCode: Int): AppLockCredentialAction =
        if (resultCode == Activity.RESULT_OK) {
            AppLockCredentialAction.EnableAndConfirmUnlock
        } else {
            AppLockCredentialAction.Ignore
        }
}

internal sealed interface AppLockToggleAction {
    data object Disable : AppLockToggleAction
    data object RequestDeviceCredential : AppLockToggleAction
    data object ShowDeviceLockRequired : AppLockToggleAction
}

internal sealed interface AppLockCredentialAction {
    data object EnableAndConfirmUnlock : AppLockCredentialAction
    data object Ignore : AppLockCredentialAction
}
