package com.rafaelpaula.beamdocs.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import com.rafaelpaula.beamdocs.documents.ui.contract.ChromeOwnerId
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSelectionChrome

/**
 * What the shell hands the navigation graph, in a form that survives shell
 * recompositions.
 *
 * Navigation Compose keeps a graph only while its builder is the same instance. A
 * rebuilt graph replaces the destination of every back stack entry, so each visible
 * destination composes again with new parameter objects and nothing below it can
 * skip: entering Detail recomposed the whole Home list in its first two frames
 * (DETAIL_ENTRY_SMOOTHNESS_PLAN section 9). The graph is therefore built once, and
 * the shell's inputs reach it through this holder instead:
 *
 * - values are read in composition through [chrome], so a destination recomposes
 *   when one of them changes, and only then. The getter is `@Composable` so a read
 *   while the graph is built - which would freeze the value - does not compile;
 * - callbacks are stable forwarders to the shell's latest lambda, so a shell
 *   recomposition that creates new lambdas changes nothing below the graph.
 */
@Stable
internal class AppNavShellInputs(
    private val chromeState: State<AppNavHostChrome>,
    val callbacks: AppNavHostCallbacks,
    val postScanReview: PostScanReviewCallbacks
) {
    val chrome: AppNavHostChrome
        @Composable get() = chromeState.value
}

/**
 * The shell's current inputs as [AppNavShellInputs]. Chrome is copied from the value
 * the shell passed, with only its callbacks swapped for forwarders, so a value added
 * to [AppNavHostChrome] later is current by default. Callbacks and post-scan
 * callbacks are forwarders in full: a field added to any of the three needs its
 * forwarder below.
 */
@Composable
internal fun rememberAppNavShellInputs(
    chrome: AppNavHostChrome,
    callbacks: AppNavHostCallbacks,
    postScanReview: PostScanReviewCallbacks
): AppNavShellInputs {
    val latestChrome by rememberUpdatedState(chrome)
    val latestCallbacks by rememberUpdatedState(callbacks)
    val latestPostScanReview by rememberUpdatedState(postScanReview)
    val chromeForwarders = remember { chromeCallbackForwarders { latestChrome } }
    // Structural equality: a shell recomposition with equal values writes nothing.
    val chromeState = rememberUpdatedState(chrome.withCallbacks(chromeForwarders))
    return remember {
        AppNavShellInputs(
            chromeState = chromeState,
            callbacks = forwardingNavHostCallbacks { latestCallbacks },
            postScanReview = forwardingPostScanReview { latestPostScanReview }
        )
    }
}

/*
 * The forwarders are listed by hand, and a field added to one of these classes with a default
 * value would compile without one and silently reach destinations as the default.
 * `AppNavShellForwardersTest` walks every function-typed property reflectively to catch that.
 */

internal fun chromeCallbackForwarders(latest: () -> AppNavHostChrome) = ChromeCallbackForwarders(
    onScanClick = { latest().onScanClick() },
    onImportPdfClick = { latest().onImportPdfClick() },
    onHomeEmptyChanged = { latest().onHomeEmptyChanged(it) },
    onSearchOverlayChanged = { owner, visible -> latest().onSearchOverlayChanged(owner, visible) },
    onDocumentSelectionChromeChanged = { owner, selection ->
        latest().onDocumentSelectionChromeChanged(owner, selection)
    }
)

/** This chrome's values with every callback replaced by its stable forwarder. */
internal fun AppNavHostChrome.withCallbacks(forwarders: ChromeCallbackForwarders) = copy(
    onScanClick = forwarders.onScanClick,
    onImportPdfClick = forwarders.onImportPdfClick,
    onHomeEmptyChanged = forwarders.onHomeEmptyChanged,
    onSearchOverlayChanged = forwarders.onSearchOverlayChanged,
    onDocumentSelectionChromeChanged = forwarders.onDocumentSelectionChromeChanged
)

internal fun forwardingNavHostCallbacks(latest: () -> AppNavHostCallbacks) = AppNavHostCallbacks(
    onAppLockConfirmed = { latest().onAppLockConfirmed() },
    onTrustedExternalActivityStarted = { latest().onTrustedExternalActivityStarted() },
    onDocumentsFirstFrame = { latest().onDocumentsFirstFrame() },
    onWelcomeBack = { latest().onWelcomeBack() },
    onTopLevelDestinationSelected = { latest().onTopLevelDestinationSelected(it) },
    onDocumentMenuExpandedChange = { latest().onDocumentMenuExpandedChange(it) },
    onStartupReadiness = { entryId, readiness -> latest().onStartupReadiness(entryId, readiness) },
    isStartupRevealPending = { latest().isStartupRevealPending() }
)

internal fun forwardingPostScanReview(latest: () -> PostScanReviewCallbacks) = PostScanReviewCallbacks(
    onSessionHandoffPreviewReady = { sessionId, snapshot ->
        latest().onSessionHandoffPreviewReady(sessionId, snapshot)
    },
    onSessionFinalContentReady = { latest().onSessionFinalContentReady(it) },
    onSessionReady = { latest().onSessionReady(it) },
    onExitStarted = { latest().onExitStarted() },
    onExitCancelled = { latest().onExitCancelled() },
    onFinished = { latest().onFinished(it) }
)

/**
 * A [NavHost] whose graph is built once per [graph] and [destinations], so a
 * recomposition of the caller does not rebuild it. [graph] must be remembered by the
 * caller and [destinations] must not capture anything else.
 */
@Composable
internal fun <G : Any> AppNavGraphHost(
    navController: NavHostController,
    startDestination: String,
    graph: G,
    modifier: Modifier = Modifier,
    destinations: NavGraphBuilder.(G) -> Unit
) {
    val builder: NavGraphBuilder.() -> Unit = remember(graph, destinations) {
        { destinations(graph) }
    }
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
        builder = builder
    )
}

internal class ChromeCallbackForwarders(
    val onScanClick: () -> Unit,
    val onImportPdfClick: () -> Unit,
    val onHomeEmptyChanged: (Boolean) -> Unit,
    val onSearchOverlayChanged: (ChromeOwnerId, Boolean) -> Unit,
    val onDocumentSelectionChromeChanged: (ChromeOwnerId, DocumentSelectionChrome?) -> Unit
)
