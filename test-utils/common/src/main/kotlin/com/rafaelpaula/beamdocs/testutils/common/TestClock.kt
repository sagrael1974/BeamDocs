package com.rafaelpaula.beamdocs.testutils.common

import java.time.Clock
import java.time.Instant
import java.time.ZoneId

object TestClock {
    fun fixedUtc(isoInstant: String = "2026-01-01T00:00:00Z"): Clock =
        Clock.fixed(Instant.parse(isoInstant), ZoneId.of("UTC"))
}
