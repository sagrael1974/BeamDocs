package com.rafaelpaula.beamdocs.documents.ui.list

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class DocumentListDateContextSourceTest {
    private val warsaw = ZoneId.of("Europe/Warsaw")

    @Test
    fun `emits the current day at once and the next day just after local midnight`() = runTest {
        // 23:59 on 15 September in Warsaw.
        val clock = SchedulerClock(testScheduler, Instant.parse("2026-09-15T21:59:00Z"), warsaw)
        val seen = collectDays(DocumentListDateContextSource({ emptyFlow() }, clock), emptyFlow())

        runCurrent()
        assertEquals(listOf(LocalDate.of(2026, 9, 15)), seen)

        advanceTimeBy(Duration.ofSeconds(59).toMillis())
        runCurrent()
        assertEquals(listOf(LocalDate.of(2026, 9, 15)), seen)

        advanceTimeBy(Duration.ofSeconds(2).toMillis())
        runCurrent()
        assertEquals(listOf(LocalDate.of(2026, 9, 15), LocalDate.of(2026, 9, 16)), seen)
        coroutineContext.cancelChildren()
    }

    @Test
    fun `the 25-hour day of the autumn clock change rolls over at its real midnight`() = runTest {
        // 00:00 CEST on 25 October in Warsaw; the next midnight is 25 hours away.
        val clock = SchedulerClock(testScheduler, Instant.parse("2026-10-24T22:00:00Z"), warsaw)
        val seen = collectDays(DocumentListDateContextSource({ emptyFlow() }, clock), emptyFlow())

        advanceTimeBy(Duration.ofHours(24).plusMinutes(59).toMillis())
        runCurrent()
        assertEquals(listOf(LocalDate.of(2026, 10, 25)), seen)

        advanceTimeBy(Duration.ofMinutes(2).toMillis())
        runCurrent()
        assertEquals(listOf(LocalDate.of(2026, 10, 25), LocalDate.of(2026, 10, 26)), seen)
        coroutineContext.cancelChildren()
    }

    @Test
    fun `system time changes and refresh requests re-read the day and restart the midnight timer`() = runTest {
        val clock = SchedulerClock(testScheduler, Instant.parse("2026-09-15T10:00:00Z"), warsaw)
        val systemChanges = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        val refreshes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        val contexts = mutableListOf<DocumentListDateContext>()
        launch {
            DocumentListDateContextSource({ systemChanges }, clock).contexts(refreshes).collect { contexts += it }
        }
        runCurrent()

        // The date was set two days forward.
        clock.jumpMillis += Duration.ofDays(2).toMillis()
        systemChanges.tryEmit(Unit)
        runCurrent()
        // The device slept past midnight and the timer did not run; the route asks on start.
        clock.jumpMillis += Duration.ofDays(1).toMillis()
        refreshes.tryEmit(Unit)
        runCurrent()
        // Same day again: nothing new is emitted.
        refreshes.tryEmit(Unit)
        runCurrent()
        assertEquals(
            listOf(LocalDate.of(2026, 9, 15), LocalDate.of(2026, 9, 17), LocalDate.of(2026, 9, 18)),
            contexts.map { it.today }
        )

        // 10:00 UTC is exactly midnight on the next day at UTC+14.
        val kiritimati = ZoneId.of("Pacific/Kiritimati")
        clock.zoneId = kiritimati
        systemChanges.tryEmit(Unit)
        runCurrent()
        assertEquals(DocumentListDateContext(LocalDate.of(2026, 9, 19), kiritimati), contexts.last())

        // The restarted timer targets the new zone's midnight, a full day away.
        advanceTimeBy(Duration.ofHours(23).toMillis())
        runCurrent()
        assertEquals(LocalDate.of(2026, 9, 19), contexts.last().today)
        advanceTimeBy(Duration.ofHours(1).plusMillis(1).toMillis())
        runCurrent()
        assertEquals(LocalDate.of(2026, 9, 20), contexts.last().today)
        coroutineContext.cancelChildren()
    }

    private fun TestScope.collectDays(
        source: DocumentListDateContextSource,
        refreshes: kotlinx.coroutines.flow.Flow<Unit>
    ): List<LocalDate> {
        val days = mutableListOf<LocalDate>()
        launch { source.contexts(refreshes).collect { days += it.today } }
        return days
    }

    /** Wall-clock time that advances with the test scheduler, plus manual jumps and zone changes. */
    private class SchedulerClock(
        private val scheduler: TestCoroutineScheduler,
        private val start: Instant,
        var zoneId: ZoneId
    ) : Clock() {
        var jumpMillis = 0L

        override fun getZone(): ZoneId = zoneId

        override fun withZone(zone: ZoneId): Clock = SchedulerClock(scheduler, start, zone).also {
            it.jumpMillis = jumpMillis
        }

        override fun instant(): Instant = start.plusMillis(scheduler.currentTime + jumpMillis)
    }
}
