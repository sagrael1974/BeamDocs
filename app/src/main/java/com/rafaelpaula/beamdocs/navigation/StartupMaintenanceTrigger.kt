package com.rafaelpaula.beamdocs.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import kotlinx.coroutines.flow.Flow

/**
 * Whether the library is on screen and in use, so the startup maintenance may count its dwell:
 * Start, Folders or Favorites is the current route, the splash has lifted, the activity is
 * resumed, App Lock and Welcome are behind (`StartupState.Documents`) and no scan or import is
 * acquiring a document. A Start that only sits under the splash, PostScan, a running scan, the
 * lock and a paused activity all keep the maintenance waiting.
 */
internal fun startupMaintenanceEligible(
    startupState: StartupState,
    route: RouteResolution,
    splashHolding: Boolean,
    resumed: Boolean,
    acquisitionInProgress: Boolean
): Boolean =
    startupState == StartupState.Documents &&
        route is RouteResolution.DocumentsTab &&
        !splashHolding &&
        resumed &&
        !acquisitionInProgress

/** The shell's start-up effects: the splash's reveal and the startup maintenance's dwell. */
@Composable
internal fun StartupEffects(
    gate: StartupRevealGate,
    startupState: StartupState,
    navController: NavHostController,
    acquisitionInProgress: Boolean,
    runStartupMaintenance: suspend (eligible: Flow<Boolean>) -> Unit
) {
    StartupRevealEffect(
        gate = gate,
        startupState = startupState,
        navController = navController,
        acquisitionInProgress = acquisitionInProgress
    )
    StartupMaintenanceEffect(
        gate = gate,
        startupState = startupState,
        navController = navController,
        acquisitionInProgress = acquisitionInProgress,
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
    runStartupMaintenance: suspend (eligible: Flow<Boolean>) -> Unit
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val entry = backStackEntry
    val eligible = startupMaintenanceEligible(
        startupState = startupState,
        route = routeResolutionOf(route = entry?.destination?.route, entryId = entry?.id, hostSettled = true),
        splashHolding = gate.holding,
        resumed = lifecycleState.isAtLeast(Lifecycle.State.RESUMED),
        acquisitionInProgress = acquisitionInProgress
    )
    val currentEligible by rememberUpdatedState(eligible)
    val currentRun by rememberUpdatedState(runStartupMaintenance)
    // Keyed on nothing: a new lambda from a recomposition must not restart, and so cut, the dwell.
    LaunchedEffect(Unit) { currentRun(snapshotFlow { currentEligible }) }
}
