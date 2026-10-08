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
 * callbacks are forwarders in full: a field added to either needs its forwarder here.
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
    val chromeForwarders = remember {
        ChromeCallbackForwarders(
            onScanClick = { latestChrome.onScanClick() },
            onImportPdfClick = { latestChrome.onImportPdfClick() },
            onHomeEmptyChanged = { latestChrome.onHomeEmptyChanged(it) },
            onSearchOverlayChanged = { latestChrome.onSearchOverlayChanged(it) },
            onDocumentSelectionChromeChanged = { owner, selection ->
                latestChrome.onDocumentSelectionChromeChanged(owner, selection)
            }
        )
    }
    // Structural equality: a shell recomposition with equal values writes nothing.
    val chromeState = rememberUpdatedState(
        chrome.copy(
            onScanClick = chromeForwarders.onScanClick,
            onImportPdfClick = chromeForwarders.onImportPdfClick,
            onHomeEmptyChanged = chromeForwarders.onHomeEmptyChanged,
            onSearchOverlayChanged = chromeForwarders.onSearchOverlayChanged,
            onDocumentSelectionChromeChanged = chromeForwarders.onDocumentSelectionChromeChanged
        )
    )
    return remember {
        AppNavShellInputs(
            chromeState = chromeState,
            callbacks = AppNavHostCallbacks(
                onAppLockConfirmed = { latestCallbacks.onAppLockConfirmed() },
                onTrustedExternalActivityStarted = { latestCallbacks.onTrustedExternalActivityStarted() },
                onDocumentsFirstFrame = { latestCallbacks.onDocumentsFirstFrame() },
                onWelcomeBack = { latestCallbacks.onWelcomeBack() },
                onDocumentMenuExpandedChange = { latestCallbacks.onDocumentMenuExpandedChange(it) }
            ),
            postScanReview = PostScanReviewCallbacks(
                onSessionHandoffPreviewReady = { sessionId, snapshot ->
                    latestPostScanReview.onSessionHandoffPreviewReady(sessionId, snapshot)
                },
                onSessionFinalContentReady = { latestPostScanReview.onSessionFinalContentReady(it) },
                onSessionReady = { latestPostScanReview.onSessionReady(it) },
                onExitStarted = { latestPostScanReview.onExitStarted() },
                onExitCancelled = { latestPostScanReview.onExitCancelled() },
                onFinished = { latestPostScanReview.onFinished(it) }
            )
        )
    }
}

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

private class ChromeCallbackForwarders(
    val onScanClick: () -> Unit,
    val onImportPdfClick: () -> Unit,
    val onHomeEmptyChanged: (Boolean) -> Unit,
    val onSearchOverlayChanged: (Boolean) -> Unit,
    val onDocumentSelectionChromeChanged: (ChromeOwnerId, DocumentSelectionChrome?) -> Unit
)
