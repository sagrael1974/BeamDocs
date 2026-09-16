package com.rafaelpaula.beamdocs.documents.ui.list

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteEntryResetGuardTest {

    @Test
    fun `first entry resets the surface`() {
        assertTrue(RouteEntryResetGuard().shouldResetOnEntry())
    }

    @Test
    fun `rotation keeps the query and filters of the same entry`() {
        val guard = RouteEntryResetGuard()
        guard.shouldResetOnEntry()

        guard.onSurfaceDisposed(changingConfigurations = true)

        assertFalse(guard.shouldResetOnEntry())
    }

    @Test
    fun `returning to a tab after leaving it resets again`() {
        val guard = RouteEntryResetGuard()
        guard.shouldResetOnEntry()

        guard.onSurfaceDisposed(changingConfigurations = false)

        assertTrue(guard.shouldResetOnEntry())
    }

    @Test
    fun `a kept rotation does not suppress the next real entry`() {
        val guard = RouteEntryResetGuard()
        guard.onSurfaceDisposed(changingConfigurations = true)
        guard.shouldResetOnEntry()

        assertTrue(guard.shouldResetOnEntry())
    }
}
