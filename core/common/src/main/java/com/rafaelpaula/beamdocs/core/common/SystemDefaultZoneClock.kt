package com.rafaelpaula.beamdocs.core.common

import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/**
 * The system clock, with the device's time zone read on every call rather than once.
 *
 * `Clock.systemDefaultZone()` resolves [ZoneId.systemDefault] a single time and returns a clock
 * with that zone baked in. Anything long-lived that holds such a clock - a `@Singleton`, a cached
 * state holder - keeps answering with the zone the process started in, and a zone change becomes
 * invisible until the process is restarted. For work that is scheduled from a local date and time
 * that is not a cosmetic difference: the same wall-clock reminder resolves to a different instant,
 * so re-deriving it after the zone moved either changes nothing or moves it by the wrong offset.
 *
 * Callers that need a fixed zone - tests, previews - pass their own [Clock] instead; this is only
 * the default for code that means "whatever zone the device is in right now".
 */
object SystemDefaultZoneClock : Clock() {

    override fun getZone(): ZoneId = ZoneId.systemDefault()

    override fun withZone(zone: ZoneId): Clock = system(zone)

    override fun instant(): Instant = Instant.now()

    override fun millis(): Long = System.currentTimeMillis()

    override fun toString(): String = "SystemDefaultZoneClock"
}
