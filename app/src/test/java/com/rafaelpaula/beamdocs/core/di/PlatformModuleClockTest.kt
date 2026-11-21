package com.rafaelpaula.beamdocs.core.di

import com.rafaelpaula.beamdocs.core.common.ElapsedRealtime
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.TimeSource

/**
 * B3b: the one wall clock every injected `Clock` parameter receives. That it follows a time zone
 * change is `SystemDefaultZoneClockTest`'s job; this pins which clock the graph hands out.
 */
class PlatformModuleClockTest {

    @Test
    fun theInjectedClockIsTheSystemDefaultZoneClock() {
        assertSame(SystemDefaultZoneClock, PlatformModule.provideClock())
    }

    /** Measured durations keep the plain monotonic source (optimizer budget, thumbnail throttle). */
    @Test
    fun theUnqualifiedTimeSourceIsTheProcessMonotonicOne() {
        assertSame(TimeSource.Monotonic, PlatformModule.provideMonotonicTimeSource())
    }

    /** The prepared-share TTL counts deep sleep, so it gets the elapsed-realtime source under its qualifier. */
    @Test
    fun theElapsedRealtimeQualifierHandsOutTheDeepSleepCountingSource() {
        assertSame(ElapsedRealtimeTimeSource, PlatformModule.provideElapsedRealtimeTimeSource())
        assertTrue(
            PlatformModule::class.java.getMethod("provideElapsedRealtimeTimeSource")
                .isAnnotationPresent(ElapsedRealtime::class.java),
        )
    }
}
