package com.rafaelpaula.beamdocs.core.security

object BeamSecurityPolicy {
    fun requiresSecureWindow(
        route: String?,
        appLockEnabled: Boolean = false,
        screenshotsAllowed: Boolean = false
    ): Boolean = !screenshotsAllowed && (appLockEnabled || route in secureWindowRoutes)

    /**
     * The App Lock session rule. No time is read: the app is locked while App Lock is enabled and
     * either this process has not been unlocked yet or the app went to the background after the
     * last unlock. A timeout measured on the device clock let a clock set back skip the unlock, and
     * the timeout was zero anyway. The state lives in memory, so a new process starts locked.
     */
    fun shouldRequireUnlock(
        appLockEnabled: Boolean,
        unlockedInThisProcess: Boolean,
        backgroundedSinceUnlock: Boolean
    ): Boolean = appLockEnabled && (!unlockedInThisProcess || backgroundedSinceUnlock)

    private val secureWindowRoutes = setOf(
        BeamSecurityRoutes.DOCUMENT_DETAIL,
        BeamSecurityRoutes.PDF_VIEWER,
        BeamSecurityRoutes.POST_SCAN_REVIEW,
        BeamSecurityRoutes.POST_SCAN_REVIEW_SESSION,
        BeamSecurityRoutes.SETTINGS_BACKUP,
        BeamSecurityRoutes.SETTINGS_SIGNATURE
    )
}
