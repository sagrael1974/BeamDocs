package com.rafaelpaula.beamdocs.navigation

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.core.ui.callback.noOp1
import com.rafaelpaula.beamdocs.core.ui.theme.rememberBeamReducedMotionEnabled
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentsReadiness
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentsStartupReveal

/**
 * The longest the splash holds, from the first statement of `onCreate`. The slowest settled Start
 * of the baseline took 297 ms there; 1.3 times that is below the 900 ms floor, and 1000 ms is the
 * ceiling (COLD_START_REVEAL_PLAN sections 4.8 and 9.3).
 */
internal const val STARTUP_REVEAL_CAP_MILLIS = 900L

/**
 * The longest the splash holds while App Lock and the welcome flag are still unknown. Until then the
 * shell can show nothing but a blank surface, so the splash stays past [STARTUP_REVEAL_CAP_MILLIS];
 * this is only the safety ceiling. The first start after an install took 2.35 s there on A065
 * (Rafael's call, 2026-10-12).
 */
internal const val STARTUP_REVEAL_STARTUP_STATE_CAP_MILLIS = 3_000L

/** Why the splash lifted. Published once per activity, by name only. */
internal enum class StartupRevealReason {
    READY,
    LOCKED,
    WELCOME,
    OTHER_ROUTE,
    ACQUISITION,
    CAP_THUMBNAILS,
    CAP_LOADING,

    /** App Lock or the welcome flag still unknown at [STARTUP_REVEAL_STARTUP_STATE_CAP_MILLIS]. */
    CAP_STARTUP_STATE,

    /** A host without a splash - tests and previews - has nothing to hold. */
    NO_SPLASH
}

internal sealed interface StartupRevealDecision {
    data object Hold : StartupRevealDecision
    data class Release(val reason: StartupRevealReason) : StartupRevealDecision
}

/** What the navigation host shows, as far as the reveal cares. */
internal sealed interface RouteResolution {
    /** The host has no entry yet. */
    data object Pending : RouteResolution

    /** Start or Dokumenty: a documents surface that reports its own readiness. */
    data class DocumentsTab(val entryId: String) : RouteResolution
    data object Welcome : RouteResolution

    /** Any other route, Terminy and Opcje included: neither reports readiness through `DocumentsRoute`. */
    data object Other : RouteResolution
}

private val DocumentsTabRoutes = setOf(Routes.DOCUMENTS, Routes.FOLDERS)

/**
 * The one place a back stack entry becomes a [RouteResolution]. Welcome and other routes count only
 * once the host shows nothing else ([hostSettled]): a reminder opens Detail over Start, and until
 * Detail has replaced it, what is on screen is a Start still loading.
 */
internal fun routeResolutionOf(route: String?, entryId: String?, hostSettled: Boolean): RouteResolution = when {
    route == null || entryId == null -> RouteResolution.Pending
    route in DocumentsTabRoutes -> RouteResolution.DocumentsTab(entryId)
    !hostSettled -> RouteResolution.Pending
    route == Routes.WELCOME_VALUE -> RouteResolution.Welcome
    else -> RouteResolution.Other
}

/** What the shell knows in one composition. */
internal data class StartupRevealInputs(
    val startupState: StartupState,
    val route: RouteResolution,
    val deepLinkPending: Boolean,
    val acquisitionInProgress: Boolean
) {
    companion object {
        val Initial = StartupRevealInputs(
            startupState = StartupState.Loading,
            route = RouteResolution.Pending,
            deepLinkPending = false,
            acquisitionInProgress = false
        )
    }
}

/**
 * Whether the splash may lift, in the order of COLD_START_REVEAL_PLAN section 4.1: the cap first -
 * the longer [startupStateCapMillis] while App Lock and the welcome flag are unknown, since there is
 * nothing but a blank shell to reveal - then what owns the screen ahead of the library - the lock, a running scan, Welcome, any other
 * route - and only then the documents surface's own readiness. A report from another entry than
 * the one on screen does not count.
 */
internal fun startupRevealDecision(
    inputs: StartupRevealInputs,
    readyEntryId: String?,
    readiness: DocumentsReadiness,
    elapsedMillis: Long,
    capMillis: Long,
    startupStateCapMillis: Long
): StartupRevealDecision {
    val route = inputs.route
    val entryReadiness = if (route is RouteResolution.DocumentsTab && route.entryId == readyEntryId) {
        readiness
    } else {
        DocumentsReadiness.NONE
    }
    return when {
        elapsedMillis >= capMillis && entryReadiness >= DocumentsReadiness.DATA_PLACED ->
            StartupRevealDecision.Release(StartupRevealReason.CAP_THUMBNAILS)
        inputs.startupState == StartupState.Loading -> if (elapsedMillis >= startupStateCapMillis) {
            StartupRevealDecision.Release(StartupRevealReason.CAP_STARTUP_STATE)
        } else {
            StartupRevealDecision.Hold
        }
        elapsedMillis >= capMillis -> StartupRevealDecision.Release(StartupRevealReason.CAP_LOADING)
        // The lock overlay is drawn by the shell, not by the navigation host.
        inputs.startupState == StartupState.Locked ->
            StartupRevealDecision.Release(StartupRevealReason.LOCKED)
        inputs.acquisitionInProgress -> StartupRevealDecision.Release(StartupRevealReason.ACQUISITION)
        route == RouteResolution.Pending -> StartupRevealDecision.Hold
        route == RouteResolution.Welcome -> StartupRevealDecision.Release(StartupRevealReason.WELCOME)
        route == RouteResolution.Other -> StartupRevealDecision.Release(StartupRevealReason.OTHER_ROUTE)
        // A reminder is about to open Detail over Start; that navigation releases as another route.
        inputs.deepLinkPending -> StartupRevealDecision.Hold
        entryReadiness == DocumentsReadiness.SETTLED -> StartupRevealDecision.Release(StartupRevealReason.READY)
        else -> StartupRevealDecision.Hold
    }
}

/**
 * The splash's hold for one activity. Once released it never holds again, and [onRevealed] hears
 * the reason exactly once. Main thread only: the shell updates it after a composition, the
 * documents surface reports while it is laid out, and the activity calls [onCapReached] when the
 * cap passes, so the cap applies even when nothing recomposes.
 *
 * While [holding] the activity keeps the splash over its content; the content underneath composes,
 * lays out and draws as usual, so the documents surface can get ready.
 */
@Stable
internal class StartupRevealGate(
    private val startedAtUptimeMillis: Long,
    val capMillis: Long = STARTUP_REVEAL_CAP_MILLIS,
    val startupStateCapMillis: Long = STARTUP_REVEAL_STARTUP_STATE_CAP_MILLIS,
    private val uptimeMillis: () -> Long = SystemClock::uptimeMillis,
    private val onRevealed: (StartupRevealReason) -> Unit = noOp1(),
    revealedReason: StartupRevealReason? = null
) {
    private var inputs = StartupRevealInputs.Initial
    private var readyEntryId: String? = null
    private var readiness = DocumentsReadiness.NONE

    var revealReason: StartupRevealReason? by mutableStateOf(revealedReason)
        private set

    val holding: Boolean get() = revealReason == null

    fun update(inputs: StartupRevealInputs) {
        this.inputs = inputs
        evaluate()
    }

    fun report(entryId: String, readiness: DocumentsReadiness) {
        if (entryId != readyEntryId) {
            readyEntryId = entryId
            this.readiness = readiness
        } else if (readiness > this.readiness) {
            this.readiness = readiness
        }
        evaluate()
    }

    fun onCapReached() = evaluate()

    private fun evaluate() {
        if (!holding) return
        val decision = startupRevealDecision(
            inputs = inputs,
            readyEntryId = readyEntryId,
            readiness = readiness,
            elapsedMillis = uptimeMillis() - startedAtUptimeMillis,
            capMillis = capMillis,
            startupStateCapMillis = startupStateCapMillis
        )
        if (decision is StartupRevealDecision.Release) {
            revealReason = decision.reason
            onRevealed(decision.reason)
        }
    }

    companion object {
        /** A gate for a host without a splash: released from the start. */
        fun withoutSplash(): StartupRevealGate = StartupRevealGate(
            startedAtUptimeMillis = 0L,
            revealedReason = StartupRevealReason.NO_SPLASH
        )
    }
}

/** Hands [gate] what the shell knows after each composition, until the splash lifts. */
@Composable
internal fun StartupRevealEffect(
    gate: StartupRevealGate,
    startupState: StartupState,
    navController: NavHostController,
    acquisitionInProgress: Boolean,
    deepLinkPending: Boolean = rememberReminderDeepLinkPending()
) {
    if (!gate.holding) return
    val backStackEntry by navController.currentBackStackEntryAsState()
    // Read only while the splash holds: a transition adds the entry it leaves to this list.
    val visibleEntries by navController.visibleEntries.collectAsState()
    val entry = backStackEntry
    val inputs = StartupRevealInputs(
        startupState = startupState,
        route = routeResolutionOf(
            route = entry?.destination?.route,
            entryId = entry?.id,
            hostSettled = visibleEntries.size <= 1
        ),
        deepLinkPending = deepLinkPending,
        acquisitionInProgress = acquisitionInProgress
    )
    SideEffect { gate.update(inputs) }
}

/**
 * While the splash holds, the shell's entrances snap the way they do with reduced motion: what
 * changes under the splash is already in place when it lifts.
 */
internal val LocalStartupRevealHolding = compositionLocalOf { false }

@Composable
internal fun rememberShellReducedMotion(): Boolean =
    rememberBeamReducedMotionEnabled() || LocalStartupRevealHolding.current

/**
 * The reveal contract for the documents surface of [entry], reporting as that entry. One instance
 * per entry: the callbacks are the shell's stable forwarders, so the reveal changes nothing that is
 * handed down.
 */
@Composable
internal fun AppNavGraphContext.documentsStartupReveal(entry: NavBackStackEntry): DocumentsStartupReveal {
    val callbacks = callbacks
    val entryId = entry.id
    return remember(callbacks, entryId) {
        DocumentsStartupReveal(
            isPending = callbacks.isStartupRevealPending,
            onReadiness = { readiness -> callbacks.onStartupReadiness(entryId, readiness) }
        )
    }
}
