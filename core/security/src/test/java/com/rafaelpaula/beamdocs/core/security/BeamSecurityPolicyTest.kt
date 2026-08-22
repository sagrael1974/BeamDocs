package com.rafaelpaula.beamdocs.core.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BeamSecurityPolicyTest {
    @Test
    fun requiresSecureWindow_marksSensitiveDocumentAndSecurityRoutes() {
        assertTrue(BeamSecurityPolicy.requiresSecureWindow(BeamSecurityRoutes.DOCUMENT_DETAIL))
        assertTrue(BeamSecurityPolicy.requiresSecureWindow(BeamSecurityRoutes.PDF_VIEWER))
        assertTrue(BeamSecurityPolicy.requiresSecureWindow(BeamSecurityRoutes.POST_SCAN_REVIEW))
        assertTrue(BeamSecurityPolicy.requiresSecureWindow(BeamSecurityRoutes.POST_SCAN_REVIEW_SESSION))
        assertTrue(BeamSecurityPolicy.requiresSecureWindow(BeamSecurityRoutes.SIGN_DOCUMENT))
        assertTrue(BeamSecurityPolicy.requiresSecureWindow(BeamSecurityRoutes.SETTINGS_BACKUP))
        assertTrue(BeamSecurityPolicy.requiresSecureWindow(BeamSecurityRoutes.SETTINGS_SIGNATURE))
    }

    @Test
    fun requiresSecureWindow_leavesNonSensitiveRoutesClear() {
        assertFalse(BeamSecurityPolicy.requiresSecureWindow("documents"))
        assertFalse(BeamSecurityPolicy.requiresSecureWindow("folders"))
        assertFalse(BeamSecurityPolicy.requiresSecureWindow("settings"))
        assertFalse(BeamSecurityPolicy.requiresSecureWindow("paywall?source={source}"))
        assertFalse(BeamSecurityPolicy.requiresSecureWindow(null))
    }

    @Test
    fun requiresSecureWindow_marksTopLevelRoutesWhenAppLockIsEnabled() {
        assertTrue(BeamSecurityPolicy.requiresSecureWindow("documents", appLockEnabled = true))
        assertTrue(BeamSecurityPolicy.requiresSecureWindow("folders", appLockEnabled = true))
        assertTrue(BeamSecurityPolicy.requiresSecureWindow("documents/reminders", appLockEnabled = true))
        assertTrue(BeamSecurityPolicy.requiresSecureWindow("settings", appLockEnabled = true))
    }

    @Test
    fun screenshotConsent_overridesSensitiveRoutesAndAppLock() {
        assertFalse(
            BeamSecurityPolicy.requiresSecureWindow(
                BeamSecurityRoutes.DOCUMENT_DETAIL,
                screenshotsAllowed = true
            )
        )
        assertFalse(
            BeamSecurityPolicy.requiresSecureWindow(
                "settings",
                appLockEnabled = true,
                screenshotsAllowed = true
            )
        )
    }

    @Test
    fun withdrawingScreenshotConsent_restoresSensitiveRouteAndAppLockProtection() {
        assertTrue(BeamSecurityPolicy.requiresSecureWindow(BeamSecurityRoutes.DOCUMENT_DETAIL))
        assertTrue(BeamSecurityPolicy.requiresSecureWindow("settings", appLockEnabled = true))
    }

    @Test
    fun shouldRequireUnlock_staysDisabledWhenAppLockIsOff() {
        assertFalse(
            BeamSecurityPolicy.shouldRequireUnlock(
                appLockEnabled = false,
                nowMillis = 10_000L,
                lastUnlockedAtMillis = null,
                lastBackgroundedAtMillis = null
            )
        )
    }

    @Test
    fun shouldRequireUnlock_requiresUnlockWhenEnabledAndNeverUnlocked() {
        assertTrue(
            BeamSecurityPolicy.shouldRequireUnlock(
                appLockEnabled = true,
                nowMillis = 10_000L,
                lastUnlockedAtMillis = null,
                lastBackgroundedAtMillis = null
            )
        )
    }

    @Test
    fun shouldRequireUnlock_usesBackgroundTimestampForTimeout() {
        assertFalse(
            BeamSecurityPolicy.shouldRequireUnlock(
                appLockEnabled = true,
                nowMillis = 60_000L,
                lastUnlockedAtMillis = 0L,
                lastBackgroundedAtMillis = 30_000L,
                timeoutMillis = 45_000L
            )
        )
        assertTrue(
            BeamSecurityPolicy.shouldRequireUnlock(
                appLockEnabled = true,
                nowMillis = 80_000L,
                lastUnlockedAtMillis = 0L,
                lastBackgroundedAtMillis = 30_000L,
                timeoutMillis = 45_000L
            )
        )
    }

    @Test
    fun shouldRequireUnlock_requiresUnlockAfterBackgroundByDefault() {
        assertTrue(
            BeamSecurityPolicy.shouldRequireUnlock(
                appLockEnabled = true,
                nowMillis = 30_000L,
                lastUnlockedAtMillis = 10_000L,
                lastBackgroundedAtMillis = 30_000L
            )
        )
    }

    @Test
    fun shouldRequireUnlock_staysUnlockedUntilAppBackgrounds() {
        assertFalse(
            BeamSecurityPolicy.shouldRequireUnlock(
                appLockEnabled = true,
                nowMillis = 30_000L,
                lastUnlockedAtMillis = 0L,
                lastBackgroundedAtMillis = null,
                timeoutMillis = 45_000L
            )
        )
        assertFalse(
            BeamSecurityPolicy.shouldRequireUnlock(
                appLockEnabled = true,
                nowMillis = 46_000L,
                lastUnlockedAtMillis = 0L,
                lastBackgroundedAtMillis = null,
                timeoutMillis = 45_000L
            )
        )
    }
}
