package com.rafaelpaula.beamdocs.core.platform

import kotlinx.coroutines.flow.Flow

/**
 * Tells a collector that the device's calendar day may have moved for a reason other than time
 * passing: the date or wall-clock time was set, or the time zone changed.
 *
 * The signal carries no value on purpose. A collector re-reads its own clock, so no Android type and
 * no second notion of "now" crosses this boundary.
 */
fun interface SystemTimeChangeSignals {
    fun changes(): Flow<Unit>
}
