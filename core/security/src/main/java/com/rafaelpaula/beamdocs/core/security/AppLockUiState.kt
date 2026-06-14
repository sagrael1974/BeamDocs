package com.rafaelpaula.beamdocs.core.security

data class AppLockUiState(
    val isInitializing: Boolean = true,
    val appLockEnabled: Boolean = false,
    val isLocked: Boolean = false,
    val authenticationPromptPending: Boolean = false,
    val lastUnlockedAtMillis: Long? = null,
    val lastBackgroundedAtMillis: Long? = null
) {
    private fun shouldBeLocked(nowMillis: Long): Boolean =
        BeamSecurityPolicy.shouldRequireUnlock(
            appLockEnabled = appLockEnabled,
            nowMillis = nowMillis,
            lastUnlockedAtMillis = lastUnlockedAtMillis,
            lastBackgroundedAtMillis = lastBackgroundedAtMillis
        )

    fun withCurrentLockPolicy(nowMillis: Long): AppLockUiState =
        copy(isLocked = shouldBeLocked(nowMillis))

    fun withAppLockSetting(enabled: Boolean, nowMillis: Long): AppLockUiState =
        copy(
            isInitializing = false,
            appLockEnabled = enabled,
            isLocked = copy(appLockEnabled = enabled).shouldBeLocked(nowMillis),
            lastBackgroundedAtMillis = if (enabled) lastBackgroundedAtMillis else null,
            authenticationPromptPending = if (enabled) authenticationPromptPending else false
        )
}
