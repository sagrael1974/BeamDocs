package com.rafaelpaula.beamdocs.core.di

import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * B3b: the one wall clock every injected `Clock` parameter receives. That it follows a time zone
 * change is `SystemDefaultZoneClockTest`'s job; this pins which clock the graph hands out.
 */
class PlatformModuleClockTest {

    @Test
    fun theInjectedClockIsTheSystemDefaultZoneClock() {
        assertSame(SystemDefaultZoneClock, PlatformModule.provideClock())
    }
}
