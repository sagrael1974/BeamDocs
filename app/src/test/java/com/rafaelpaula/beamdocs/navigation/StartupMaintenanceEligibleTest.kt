package com.rafaelpaula.beamdocs.navigation

import com.rafaelpaula.beamdocs.core.navigation.Routes
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The library counts as visible and active only when every input says so; each one alone blocks. */
class StartupMaintenanceEligibleTest {

    @Test
    fun startAndDokumentyOnScreenAndInUseAreEligible() {
        for (route in listOf(Routes.DOCUMENTS, Routes.FOLDERS)) {
            assertTrue(route, eligible(route = routeResolutionOf(route, entryId = "entry", hostSettled = true)))
        }
    }

    /**
     * Terminy and Opcje do not report readiness through `DocumentsRoute`, so a dwell there does not
     * count: with the host settled and every other gate open they stay not eligible. The maintenance
     * then runs on the next full dwell on Start or Dokumenty (`DocumentsStartupMaintenanceTest`).
     */
    @Test
    fun terminyAndOpcjeAreNotEligibleWithEveryOtherGateOpen() {
        for (route in listOf(Routes.DUE_DATES, Routes.SETTINGS)) {
            val resolution = routeResolutionOf(route, entryId = "entry", hostSettled = true)
            assertTrue(route, resolution == RouteResolution.Other)
            assertFalse(route, eligible(route = resolution))
        }
    }

    @Test
    fun anyOtherRouteIsNotEligible() {
        assertFalse(eligible(route = RouteResolution.Other))
        assertFalse(eligible(route = RouteResolution.Welcome))
        assertFalse(eligible(route = RouteResolution.Pending))
    }

    @Test
    fun aStartUnderTheSplashIsNotEligible() {
        assertFalse(eligible(splashHolding = true))
    }

    @Test
    fun aPendingReminderDeepLinkIsNotEligible() {
        assertFalse(eligible(deepLinkPending = true))
    }

    @Test
    fun aPausedActivityIsNotEligible() {
        assertFalse(eligible(resumed = false))
    }

    @Test
    fun theLockWelcomeAndAnUnknownStartupStateAreNotEligible() {
        for (state in listOf(StartupState.Locked, StartupState.Welcome, StartupState.Loading)) {
            assertFalse(state.toString(), eligible(startupState = state))
        }
    }

    @Test
    fun aRunningAcquisitionIsNotEligible() {
        assertFalse(eligible(acquisitionInProgress = true))
    }

    private fun eligible(
        startupState: StartupState = StartupState.Documents,
        route: RouteResolution = RouteResolution.DocumentsTab(entryId = "start"),
        splashHolding: Boolean = false,
        deepLinkPending: Boolean = false,
        resumed: Boolean = true,
        acquisitionInProgress: Boolean = false
    ): Boolean = startupMaintenanceEligible(
        startupState = startupState,
        route = route,
        splashHolding = splashHolding,
        deepLinkPending = deepLinkPending,
        resumed = resumed,
        acquisitionInProgress = acquisitionInProgress
    )
}
