package com.rafaelpaula.beamdocs.core.security

import com.rafaelpaula.beamdocs.core.navigation.Routes
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BeamSecurityPolicyTest {
    @Test
    fun requiresSecureWindow_marksSensitiveDocumentAndSecurityRoutes() {
        assertTrue(BeamSecurityPolicy.requiresSecureWindow(Routes.DOCUMENT_DETAIL))
        assertTrue(BeamSecurityPolicy.requiresSecureWindow(Routes.POST_SCAN_REVIEW))
        assertTrue(BeamSecurityPolicy.requiresSecureWindow(Routes.SIGN_DOCUMENT))
        assertTrue(BeamSecurityPolicy.requiresSecureWindow(Routes.SETTINGS_BACKUP))
        assertTrue(BeamSecurityPolicy.requiresSecureWindow(Routes.SETTINGS_SIGNATURE))
    }

    @Test
    fun requiresSecureWindow_leavesNonSensitiveRoutesClear() {
        assertFalse(BeamSecurityPolicy.requiresSecureWindow(Routes.DOCUMENTS))
        assertFalse(BeamSecurityPolicy.requiresSecureWindow(Routes.FOLDERS))
        assertFalse(BeamSecurityPolicy.requiresSecureWindow(Routes.SETTINGS))
        assertFalse(BeamSecurityPolicy.requiresSecureWindow(Routes.PAYWALL))
        assertFalse(BeamSecurityPolicy.requiresSecureWindow(null))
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
}
