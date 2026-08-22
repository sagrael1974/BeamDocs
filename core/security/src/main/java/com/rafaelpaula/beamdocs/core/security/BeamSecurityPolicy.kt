package com.rafaelpaula.beamdocs.core.security

object BeamSecurityPolicy {
    const val DEFAULT_APP_LOCK_TIMEOUT_MILLIS: Long = 0L

    fun requiresSecureWindow(
        route: String?,
        appLockEnabled: Boolean = false,
        screenshotsAllowed: Boolean = false
    ): Boolean = !screenshotsAllowed && (appLockEnabled || route in secureWindowRoutes)

    fun shouldRequireUnlock(
        appLockEnabled: Boolean,
        nowMillis: Long,
        lastUnlockedAtMillis: Long?,
        lastBackgroundedAtMillis: Long?,
        timeoutMillis: Long = DEFAULT_APP_LOCK_TIMEOUT_MILLIS
    ): Boolean {
        if (!appLockEnabled) return false
        if (lastUnlockedAtMillis == null) return true
        val backgroundedAtMillis = lastBackgroundedAtMillis ?: return false
        return nowMillis - backgroundedAtMillis >= timeoutMillis
    }

    private val secureWindowRoutes = setOf(
        BeamSecurityRoutes.DOCUMENT_DETAIL,
        BeamSecurityRoutes.PDF_VIEWER,
        BeamSecurityRoutes.POST_SCAN_REVIEW,
        BeamSecurityRoutes.POST_SCAN_REVIEW_SESSION,
        BeamSecurityRoutes.SIGN_DOCUMENT,
        BeamSecurityRoutes.SETTINGS_BACKUP,
        BeamSecurityRoutes.SETTINGS_SIGNATURE
    )
}
