package com.rafaelpaula.beamdocs.navigation

import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentsReadiness
import org.junit.Assert.assertEquals
import org.junit.Test

/** Every row of the reveal table in COLD_START_REVEAL_PLAN section 4.1, in its order. */
class StartupRevealDecisionTest {

    private val start = RouteResolution.DocumentsTab(entryId = "start")

    @Test
    fun theCapReleasesFromEveryKnownStartupStateAndNotAMillisecondEarlier() {
        for (state in AllStartupStates - StartupState.Loading) {
            val inputs = StartupRevealInputs.Initial.copy(startupState = state, route = start)
            assertEquals("$state before the cap", hold(state), decide(inputs, elapsed = Cap - 1))
            assertEquals("$state at the cap", release(StartupRevealReason.CAP_LOADING), decide(inputs, elapsed = Cap))
            assertEquals("$state after the cap", release(StartupRevealReason.CAP_LOADING), decide(inputs, elapsed = Cap + 1))
        }
    }

    @Test
    fun theCapNamesAPlacedResultOfTheEntryOnScreen() {
        val inputs = documents(route = start)
        for (readiness in listOf(DocumentsReadiness.DATA_PLACED, DocumentsReadiness.SETTLED)) {
            assertEquals(
                release(StartupRevealReason.CAP_THUMBNAILS),
                decide(inputs, readyEntryId = "start", readiness = readiness, elapsed = Cap)
            )
        }
        assertEquals(
            "a result placed by another entry is not this screen's",
            release(StartupRevealReason.CAP_LOADING),
            decide(inputs, readyEntryId = "restored", readiness = DocumentsReadiness.SETTLED, elapsed = Cap)
        )
    }

    @Test
    fun anUnknownStartupStateHoldsPastTheCapUntilItsOwnCeiling() {
        val inputs = StartupRevealInputs.Initial.copy(route = start)
        assertEquals(StartupRevealDecision.Hold, decide(inputs, elapsed = Cap))
        assertEquals(StartupRevealDecision.Hold, decide(inputs, elapsed = StartupStateCap - 1))
        assertEquals(release(StartupRevealReason.CAP_STARTUP_STATE), decide(inputs, elapsed = StartupStateCap))
        assertEquals(release(StartupRevealReason.CAP_STARTUP_STATE), decide(inputs, elapsed = StartupStateCap + 1))
    }

    @Test
    fun loadingHoldsEvenWithAReadyStart() {
        val inputs = StartupRevealInputs.Initial.copy(route = start)
        assertEquals(
            StartupRevealDecision.Hold,
            decide(inputs, readyEntryId = "start", readiness = DocumentsReadiness.SETTLED)
        )
    }

    @Test
    fun theLockReleasesWithoutWaitingForTheLibrary() {
        val inputs = StartupRevealInputs.Initial.copy(
            startupState = StartupState.Locked,
            route = RouteResolution.Pending,
            deepLinkPending = true
        )
        assertEquals(release(StartupRevealReason.LOCKED), decide(inputs))
    }

    @Test
    fun aRunningScanOwnsTheScreen() {
        val inputs = documents(route = RouteResolution.Pending).copy(acquisitionInProgress = true)
        assertEquals(release(StartupRevealReason.ACQUISITION), decide(inputs))
    }

    @Test
    fun aHostWithoutAnEntryHoldsWhateverWasReported() {
        val inputs = documents(route = RouteResolution.Pending)
        for (readiness in DocumentsReadiness.entries) {
            assertEquals(
                StartupRevealDecision.Hold,
                decide(inputs, readyEntryId = "start", readiness = readiness)
            )
        }
    }

    @Test
    fun welcomeAndOtherRoutesRelease() {
        assertEquals(
            release(StartupRevealReason.WELCOME),
            decide(StartupRevealInputs.Initial.copy(startupState = StartupState.Welcome, route = RouteResolution.Welcome))
        )
        assertEquals(release(StartupRevealReason.OTHER_ROUTE), decide(documents(route = RouteResolution.Other)))
    }

    @Test
    fun aTappedReminderHoldsStartUntilDetailIsTheRoute() {
        val waiting = documents(route = start).copy(deepLinkPending = true)
        assertEquals(
            StartupRevealDecision.Hold,
            decide(waiting, readyEntryId = "start", readiness = DocumentsReadiness.SETTLED)
        )

        val onDetail = waiting.copy(route = RouteResolution.Other)
        assertEquals(release(StartupRevealReason.OTHER_ROUTE), decide(onDetail))
    }

    @Test
    fun startReleasesOnlyOnceItsOwnEntryIsSettled() {
        val inputs = documents(route = start)
        assertEquals(StartupRevealDecision.Hold, decide(inputs))
        assertEquals(
            StartupRevealDecision.Hold,
            decide(inputs, readyEntryId = "start", readiness = DocumentsReadiness.DATA_PLACED)
        )
        assertEquals(
            "a report from the previous activity's entry does not count",
            StartupRevealDecision.Hold,
            decide(inputs, readyEntryId = "previous", readiness = DocumentsReadiness.SETTLED)
        )
        assertEquals(
            release(StartupRevealReason.READY),
            decide(inputs, readyEntryId = "start", readiness = DocumentsReadiness.SETTLED)
        )
    }

    @Test
    fun routesResolveInOnePlace() {
        assertEquals(RouteResolution.Pending, resolve(route = null, entryId = null))
        assertEquals(RouteResolution.Pending, resolve(route = Routes.DOCUMENTS, entryId = null))
        for (tab in listOf(Routes.DOCUMENTS, Routes.FOLDERS, Routes.FAVORITES)) {
            assertEquals(RouteResolution.DocumentsTab("id"), resolve(route = tab))
            assertEquals(RouteResolution.DocumentsTab("id"), resolve(route = tab, hostSettled = false))
        }
        assertEquals(RouteResolution.Welcome, resolve(route = Routes.WELCOME_VALUE))
        for (other in listOf(Routes.DOCUMENT_DETAIL, Routes.DOCUMENT_LIST, Routes.SETTINGS)) {
            assertEquals(other, RouteResolution.Other, resolve(route = other))
        }
    }

    @Test
    fun anotherRouteCountsOnlyOnceTheHostShowsNothingElse() {
        for (route in listOf(Routes.DOCUMENT_DETAIL, Routes.WELCOME_VALUE)) {
            assertEquals(route, RouteResolution.Pending, resolve(route = route, hostSettled = false))
        }
    }

    private fun resolve(route: String?, entryId: String? = "id", hostSettled: Boolean = true) =
        routeResolutionOf(route = route, entryId = entryId, hostSettled = hostSettled)

    private fun documents(route: RouteResolution) =
        StartupRevealInputs.Initial.copy(startupState = StartupState.Documents, route = route)

    private fun decide(
        inputs: StartupRevealInputs,
        readyEntryId: String? = null,
        readiness: DocumentsReadiness = DocumentsReadiness.NONE,
        elapsed: Long = 0L
    ): StartupRevealDecision = startupRevealDecision(
        inputs = inputs,
        readyEntryId = readyEntryId,
        readiness = readiness,
        elapsedMillis = elapsed,
        capMillis = Cap,
        startupStateCapMillis = StartupStateCap
    )

    /** What each known startup state decides before the cap with Start on screen and nothing reported. */
    private fun hold(state: StartupState): StartupRevealDecision = when (state) {
        StartupState.Locked -> release(StartupRevealReason.LOCKED)
        else -> StartupRevealDecision.Hold
    }

    private fun release(reason: StartupRevealReason) = StartupRevealDecision.Release(reason)

    private companion object {
        const val Cap = STARTUP_REVEAL_CAP_MILLIS
        const val StartupStateCap = STARTUP_REVEAL_STARTUP_STATE_CAP_MILLIS
        val AllStartupStates = listOf(
            StartupState.Loading,
            StartupState.Locked,
            StartupState.Welcome,
            StartupState.Documents
        )
    }
}
