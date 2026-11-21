package com.rafaelpaula.beamdocs.core.security

data class AppLockUiState(
    val isInitializing: Boolean = true,
    val appLockEnabled: Boolean = false,
    val isLocked: Boolean = false,
    val authenticationPromptPending: Boolean = false,
    /** A successful authentication happened in this process; a new process starts without one. */
    val unlockedInThisProcess: Boolean = false,
    /** The app went to the background after the last unlock while App Lock was enabled. */
    val backgroundedSinceUnlock: Boolean = false
) {
    private fun shouldBeLocked(): Boolean =
        BeamSecurityPolicy.shouldRequireUnlock(
            appLockEnabled = appLockEnabled,
            unlockedInThisProcess = unlockedInThisProcess,
            backgroundedSinceUnlock = backgroundedSinceUnlock
        )

    fun withCurrentLockPolicy(): AppLockUiState =
        copy(isLocked = shouldBeLocked())

    fun withAppLockSetting(enabled: Boolean): AppLockUiState =
        copy(
            isInitializing = false,
            appLockEnabled = enabled,
            isLocked = copy(appLockEnabled = enabled).shouldBeLocked(),
            backgroundedSinceUnlock = if (enabled) backgroundedSinceUnlock else false,
            authenticationPromptPending = if (enabled) authenticationPromptPending else false
        )
}
