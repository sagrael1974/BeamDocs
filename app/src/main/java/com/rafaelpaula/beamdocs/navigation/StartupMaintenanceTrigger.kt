package com.rafaelpaula.beamdocs.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Whether the library is on screen and in use, so the startup maintenance may count its dwell:
 * Start or Dokumenty is the current route (Terminy and Opcje are not), the splash has lifted, no reminder waits to
 * open Detail, the activity is resumed, App Lock and Welcome are behind (`StartupState.Documents`)
 * and no scan or import is acquiring a document. A Start that only sits under the splash or under
 * a pending reminder, PostScan, a running scan, the lock and a paused activity all keep the
 * maintenance waiting.
 */
internal fun startupMaintenanceEligible(
    startupState: StartupState,
    route: RouteResolution,
    splashHolding: Boolean,
    deepLinkPending: Boolean,
    resumed: Boolean,
    acquisitionInProgress: Boolean
): Boolean =
    startupState == StartupState.Documents &&
        route is RouteResolution.DocumentsTab &&
        !splashHolding &&
        !deepLinkPending &&
        resumed &&
        !acquisitionInProgress

/** The shell's start-up effects: the splash's reveal and the startup maintenance's dwell. */
@Composable
internal fun StartupEffects(
    gate: StartupRevealGate,
    startupState: StartupState,
    navController: NavHostController,
    acquisitionInProgress: Boolean,
    runStartupMaintenance: suspend (eligible: StateFlow<Boolean>) -> Unit
) {
    val deepLinkPending = rememberReminderDeepLinkPending()
    StartupRevealEffect(
        gate = gate,
        startupState = startupState,
        navController = navController,
        acquisitionInProgress = acquisitionInProgress,
        deepLinkPending = deepLinkPending
    )
    StartupMaintenanceEffect(
        gate = gate,
        startupState = startupState,
        navController = navController,
        acquisitionInProgress = acquisitionInProgress,
        deepLinkPending = deepLinkPending,
        runStartupMaintenance = runStartupMaintenance
    )
}

/**
 * Hands [runStartupMaintenance] whether the library is eligible, for as long as this shell is
 * composed. The wait belongs to this composition, so leaving it cancels the wait; the attempt the
 * maintenance starts lives in its own scope.
 */
@Composable
private fun StartupMaintenanceEffect(
    gate: StartupRevealGate,
    startupState: StartupState,
    navController: NavHostController,
    acquisitionInProgress: Boolean,
    deepLinkPending: Boolean,
    runStartupMaintenance: suspend (eligible: StateFlow<Boolean>) -> Unit
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val entry = backStackEntry
    val eligible = startupMaintenanceEligible(
        startupState = startupState,
        route = routeResolutionOf(route = entry?.destination?.route, entryId = entry?.id, hostSettled = true),
        splashHolding = gate.holding,
        deepLinkPending = deepLinkPending,
        resumed = lifecycleState.isAtLeast(Lifecycle.State.RESUMED),
        acquisitionInProgress = acquisitionInProgress
    )
    val eligibleFlow = remember { MutableStateFlow(false) }
    SideEffect { eligibleFlow.value = eligible }
    val currentRun by rememberUpdatedState(runStartupMaintenance)
    // Keyed on nothing: a new lambda from a recomposition must not restart, and so cut, the dwell.
    LaunchedEffect(Unit) { currentRun(eligibleFlow) }
}
