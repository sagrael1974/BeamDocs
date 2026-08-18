package com.rafaelpaula.beamdocs.settings.ui

/**
 * What the app shell provides so the root Settings route never reaches for the platform itself.
 *
 * Each capability is captured in composition by `:app` and handed down as a lambda, so nothing here
 * owns an Android context, builds an intent or resolves a system service. The decisions stay in this module:
 * [AppLockTogglePolicy] still says what a toggle means and what a credential result means, and the
 * shell only launches what it is told to and reports back what happened.
 */
data class SettingsPlatformHost(
    /** Whether the device has a credential App Lock can be backed by. */
    val isDeviceCredentialAvailable: () -> Boolean,
    /**
     * Launches the system credential confirmation and reports its outcome. The shell persists
     * nothing: enabling App Lock stays this module's decision, taken on the reported result.
     */
    val requestDeviceCredential: (onResult: (AppLockCredentialResult) -> Unit) -> Unit,
    /** Opens the privacy policy in whatever handles web links. */
    val openPrivacyPolicy: () -> Unit,
    /** Opens this app's store listing, falling back to the web listing when no store handles it. */
    val openStoreListing: () -> Unit,
    /** Re-creates the hosting activity so a language change takes effect. */
    val recreateActivity: () -> Unit,
)

/** The outcome of the system credential confirmation, as reported by the shell. */
sealed interface AppLockCredentialResult {
    /** No credential dialog exists on this device, so App Lock cannot be backed by one. */
    data object Unavailable : AppLockCredentialResult

    /** The dialog ran; [resultCode] is the activity result [AppLockTogglePolicy] interprets. */
    data class Completed(val resultCode: Int) : AppLockCredentialResult
}
