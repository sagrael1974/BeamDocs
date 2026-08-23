package com.rafaelpaula.beamdocs.core.common

import java.time.Clock
import java.time.ZoneId
import java.util.TimeZone
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test

class SystemDefaultZoneClockTest {

    private lateinit var original: TimeZone

    @Before
    fun captureDefault() {
        original = TimeZone.getDefault()
    }

    @After
    fun restoreDefault() {
        TimeZone.setDefault(original)
    }

    @Test
    fun `the zone is read again after the device moves to another one`() {
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Warsaw"))
        assertEquals(ZoneId.of("Europe/Warsaw"), SystemDefaultZoneClock.zone)

        TimeZone.setDefault(TimeZone.getTimeZone("America/Argentina/Buenos_Aires"))

        assertEquals(ZoneId.of("America/Argentina/Buenos_Aires"), SystemDefaultZoneClock.zone)
    }

    @Test
    fun `the platform default freezes its zone, which is the reason this clock exists`() {
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Warsaw"))
        val frozen = Clock.systemDefaultZone()

        TimeZone.setDefault(TimeZone.getTimeZone("America/Argentina/Buenos_Aires"))

        assertEquals(ZoneId.of("Europe/Warsaw"), frozen.zone)
        assertNotEquals(frozen.zone, SystemDefaultZoneClock.zone)
    }

    @Test
    fun `asking for a fixed zone hands back an ordinary system clock in it`() {
        val newYork = ZoneId.of("America/New_York")

        assertEquals(newYork, SystemDefaultZoneClock.withZone(newYork).zone)
    }
}
