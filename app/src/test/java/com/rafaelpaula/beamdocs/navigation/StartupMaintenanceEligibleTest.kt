package com.rafaelpaula.beamdocs.navigation

import com.rafaelpaula.beamdocs.core.navigation.Routes
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The library counts as visible and active only when every input says so; each one alone blocks. */
class StartupMaintenanceEligibleTest {

    @Test
    fun startFoldersAndFavoritesOnScreenAndInUseAreEligible() {
        for (route in listOf(Routes.DOCUMENTS, Routes.FOLDERS, Routes.FAVORITES)) {
            assertTrue(route, eligible(route = routeResolutionOf(route, entryId = "entry", hostSettled = true)))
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
