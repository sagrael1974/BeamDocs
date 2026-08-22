package com.rafaelpaula.beamdocs.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class StartupStateTest {

    @Test
    fun `app lock initialization blocks startup content`() {
        assertEquals(
            StartupState.Loading,
            resolveStartupState(
                appLockInitializing = true,
                appLocked = false,
                welcomeSeen = false
            )
        )
    }

    @Test
    fun `app lock wins over welcome`() {
        assertEquals(
            StartupState.Locked,
            resolveStartupState(
                appLockInitializing = false,
                appLocked = true,
                welcomeSeen = false
            )
        )
    }

    @Test
    fun `welcome flag loading blocks documents`() {
        assertEquals(
            StartupState.Loading,
            resolveStartupState(
                appLockInitializing = false,
                appLocked = false,
                welcomeSeen = null
            )
        )
    }

    @Test
    fun `unseen welcome starts welcome route`() {
        assertEquals(
            StartupState.Welcome,
            resolveStartupState(
                appLockInitializing = false,
                appLocked = false,
                welcomeSeen = false
            )
        )
    }

    @Test
    fun `seen welcome starts documents`() {
        assertEquals(
            StartupState.Documents,
            resolveStartupState(
                appLockInitializing = false,
                appLocked = false,
                welcomeSeen = true
            )
        )
    }
}
