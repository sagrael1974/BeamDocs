package com.rafaelpaula.beamdocs.core.common

import javax.inject.Qualifier

/**
 * Qualifies a `TimeSource.WithComparableMarks` that keeps counting while the device is in deep
 * sleep (Android's `SystemClock.elapsedRealtimeNanos`), unlike the unqualified
 * `TimeSource.Monotonic`, which may stop. Use it for a lifetime that must expire in real elapsed
 * time, such as the prepared-share TTL; a measured duration of work keeps the unqualified source.
 */
@Qualifier
annotation class ElapsedRealtime
