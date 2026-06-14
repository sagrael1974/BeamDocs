package com.rafaelpaula.beamdocs.core.security

import com.rafaelpaula.beamdocs.core.navigation.Routes

object BeamSecurityPolicy {
    const val DEFAULT_APP_LOCK_TIMEOUT_MILLIS: Long = 0L

    fun requiresSecureWindow(route: String?, appLockEnabled: Boolean = false): Boolean =
        appLockEnabled || route in secureWindowRoutes

    fun shouldRequireUnlock(
        appLockEnabled: Boolean,
        nowMillis: Long,
        lastUnlockedAtMillis: Long?,
        lastBackgroundedAtMillis: Long?,
        timeoutMillis: Long = DEFAULT_APP_LOCK_TIMEOUT_MILLIS
    ): Boolean {
        if (!appLockEnabled) return false
        if (lastUnlockedAtMillis == null) return true
        val referenceTime = lastBackgroundedAtMillis ?: lastUnlockedAtMillis
        return nowMillis - referenceTime >= timeoutMillis
    }

    private val secureWindowRoutes = setOf(
        Routes.DOCUMENT_DETAIL,
        Routes.POST_SCAN_REVIEW,
        Routes.SIGN_DOCUMENT,
        Routes.SETTINGS_BACKUP,
        Routes.SETTINGS_SIGNATURE
    )
}
