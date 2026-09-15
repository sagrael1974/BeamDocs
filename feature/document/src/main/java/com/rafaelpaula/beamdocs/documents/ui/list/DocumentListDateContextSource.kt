package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.platform.SystemTimeChangeSignals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.transformLatest
import java.time.Clock
import java.time.Duration
import javax.inject.Inject

/**
 * The reference day for date-added headings, re-read on first collection, on every date, time or
 * zone change, on every [contexts] refresh request (the list route sends one when it starts again)
 * and at the next local midnight while the list is observed.
 *
 * Every trigger restarts the midnight timer, because a changed clock or zone moves the next
 * midnight. A refresh after the device slept is what corrects a timer that did not run during
 * sleep; nothing here schedules work outside the collection.
 */
class DocumentListDateContextSource internal constructor(
    private val systemTimeChanges: SystemTimeChangeSignals,
    private val clock: Clock
) {
    @Inject
    constructor(systemTimeChanges: SystemTimeChangeSignals) : this(systemTimeChanges, SystemDefaultZoneClock)

    @OptIn(ExperimentalCoroutinesApi::class)
    fun contexts(refreshRequests: Flow<Unit>): Flow<DocumentListDateContext> =
        merge(flowOf(Unit), systemTimeChanges.changes(), refreshRequests)
            .transformLatest {
                while (true) {
                    emit(current())
                    delay(millisUntilNextLocalMidnight())
                }
            }
            .distinctUntilChanged()

    private fun current(): DocumentListDateContext = DocumentListDateContext.at(clock.instant(), clock.zone)

    private fun millisUntilNextLocalMidnight(): Long {
        val zone = clock.zone
        val now = clock.instant()
        val nextMidnight = now.atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone).toInstant()
        return Duration.between(now, nextMidnight).toMillis() + MIDNIGHT_MARGIN_MILLIS
    }

    private companion object {
        /** Lands the re-read just past midnight rather than on the millisecond before it. */
        const val MIDNIGHT_MARGIN_MILLIS = 1L
    }
}
