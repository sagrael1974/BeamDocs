package com.rafaelpaula.beamdocs.navigation

import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentsReadiness
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The activity's hold: a latch that publishes its reason once and counts the cap on its own clock. */
class StartupRevealGateTest {

    private var now = StartedAt
    private val revealed = mutableListOf<StartupRevealReason>()
    private val gate = StartupRevealGate(
        startedAtUptimeMillis = StartedAt,
        uptimeMillis = { now },
        onRevealed = { reason -> revealed += reason }
    )
    private val onStart = StartupRevealInputs.Initial.copy(
        startupState = StartupState.Documents,
        route = RouteResolution.DocumentsTab(entryId = "start")
    )

    @Test
    fun aSettledStartReleasesInTheReportItself() {
        gate.update(onStart)
        assertTrue(gate.holding)

        gate.report("start", DocumentsReadiness.SETTLED)

        assertFalse(gate.holding)
        assertEquals(listOf(StartupRevealReason.READY), revealed)
    }

    @Test
    fun onceReleasedNothingHoldsAgainAndTheReasonIsPublishedOnce() {
        gate.update(onStart.copy(route = RouteResolution.Other))

        gate.update(StartupRevealInputs.Initial)
        gate.update(onStart.copy(route = RouteResolution.Pending, deepLinkPending = true))
        gate.report("start", DocumentsReadiness.NONE)
        now = StartedAt + STARTUP_REVEAL_CAP_MILLIS
        gate.onCapReached()

        assertFalse(gate.holding)
        assertEquals(StartupRevealReason.OTHER_ROUTE, gate.revealReason)
        assertEquals(listOf(StartupRevealReason.OTHER_ROUTE), revealed)
    }

    @Test
    fun theCapReleasesWithoutAnotherUpdate() {
        gate.update(onStart)
        now = StartedAt + STARTUP_REVEAL_CAP_MILLIS - 1
        gate.onCapReached()
        assertTrue(gate.holding)

        now = StartedAt + STARTUP_REVEAL_CAP_MILLIS
        gate.onCapReached()

        assertEquals(listOf(StartupRevealReason.CAP_LOADING), revealed)
    }

    @Test
    fun anUnknownStartupStateHoldsUntilItsOwnCeiling() {
        gate.update(StartupRevealInputs.Initial)
        now = StartedAt + STARTUP_REVEAL_CAP_MILLIS
        gate.onCapReached()
        assertTrue(gate.holding)

        now = StartedAt + STARTUP_REVEAL_STARTUP_STATE_CAP_MILLIS
        gate.onCapReached()

        assertEquals(listOf(StartupRevealReason.CAP_STARTUP_STATE), revealed)
    }

    @Test
    fun theCapNamesTheResultTheScreenAlreadyPlaced() {
        gate.update(onStart)
        gate.report("start", DocumentsReadiness.DATA_PLACED)
        assertTrue(gate.holding)

        now = StartedAt + STARTUP_REVEAL_CAP_MILLIS
        gate.onCapReached()

        assertEquals(listOf(StartupRevealReason.CAP_THUMBNAILS), revealed)
    }

    @Test
    fun aReportFromAnotherEntryDoesNotReleaseTheOneOnScreen() {
        gate.report("previous", DocumentsReadiness.SETTLED)
        gate.update(onStart)
        assertTrue(gate.holding)

        gate.report("start", DocumentsReadiness.SETTLED)
        assertEquals(listOf(StartupRevealReason.READY), revealed)
    }

    @Test
    fun aLateLowerReportDoesNotTakeBackReadiness() {
        gate.report("start", DocumentsReadiness.SETTLED)
        gate.report("start", DocumentsReadiness.DATA_PLACED)

        gate.update(onStart)

        assertEquals(listOf(StartupRevealReason.READY), revealed)
    }

    @Test
    fun aHostWithoutASplashNeverHolds() {
        val withoutSplash = StartupRevealGate.withoutSplash()

        assertFalse(withoutSplash.holding)
        assertEquals(StartupRevealReason.NO_SPLASH, withoutSplash.revealReason)
    }

    @Test
    fun aNewGateStartsHolding() {
        assertTrue(gate.holding)
        assertNull(gate.revealReason)
    }

    private companion object {
        const val StartedAt = 10_000L
    }
}
