package com.rafaelpaula.beamdocs.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.rafaelpaula.beamdocs.core.navigation.DocumentListOrigin
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.documents.ui.contract.ChromeOwnerId
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSelectionChrome

/**
 * What the shell knows about its own chrome, as opposed to what a destination
 * knows: whether the empty-home welcome or the folders-root empty state is
 * showing, whether a document menu has dimmed the app, how many times the
 * folders tab was reselected, which entries report a full-screen search over
 * themselves, and which destination currently owns selection.
 *
 * Like [ScanFlowUiState] this is a holder over states created with their
 * original remember keys, not a ViewModel.
 */
@Stable
internal class AppShellUiState(
    foldersTabReselectionVersionState: MutableState<Int>,
    homeEmptyWelcomeVisibleState: MutableState<Boolean>,
    documentMenuScrimVisibleState: MutableState<Boolean>,
    private val searchOverlayReports: SearchOverlayReports,
    private val selectionChromeHost: DocumentSelectionChromeHost
) {
    var foldersTabReselectionVersion by foldersTabReselectionVersionState
    var homeEmptyWelcomeVisible by homeEmptyWelcomeVisibleState
    var documentMenuScrimVisible by documentMenuScrimVisibleState

    val selectionChrome: DocumentSelectionChrome?
        get() = selectionChromeHost.chrome

    val selectionModeActive: Boolean
        get() = selectionChromeHost.chrome != null

    /**
     * Held as a property rather than a method reference so the destinations keep
     * receiving one stable callback instance across recompositions.
     */
    val onSelectionChromeChanged: (ChromeOwnerId, DocumentSelectionChrome?) -> Unit =
        { ownerId, chrome -> selectionChromeHost.publish(ownerId, chrome) }

    /** Stable for the same reason as [onSelectionChromeChanged]; see [SearchOverlayReports]. */
    val onSearchOverlayChanged: (ChromeOwnerId, Boolean) -> Unit =
        { ownerId, visible -> searchOverlayReports.publish(ownerId, visible) }

    /** Whether the committed current entry, by [isCurrentEntry], reports its search open. */
    fun searchOverlayCoversCurrentEntry(isCurrentEntry: (String) -> Boolean): Boolean =
        searchOverlayReports.coversCurrentEntry(isCurrentEntry)
}

/**
 * The full-screen search reports of the back stack entries, each under its own [ChromeOwnerId].
 * Only the committed current entry's report hides the tabs and Scan, so a late report from an
 * entry that is leaving - an open search or its clear on dispose - neither hides nor shows them
 * over the entry that is now current. An entry clears only its own report.
 * BeamDocs_App_Flow.md -> Search -> report ownership.
 */
internal class SearchOverlayReports {
    var openOwners by mutableStateOf(emptySet<ChromeOwnerId>())
        private set

    fun publish(ownerId: ChromeOwnerId, visible: Boolean) {
        val updated = if (visible) openOwners + ownerId else openOwners - ownerId
        if (updated != openOwners) openOwners = updated
    }

    fun coversCurrentEntry(isCurrentEntry: (String) -> Boolean): Boolean =
        openOwners.any { isCurrentEntry(it.value) }
}

@Composable
internal fun rememberAppShellUiState(): AppShellUiState {
    val foldersTabReselectionVersion = rememberSaveable { mutableStateOf(0) }
    val homeEmptyWelcomeVisible = rememberSaveable { mutableStateOf(false) }
    val documentMenuScrimVisible = remember { mutableStateOf(false) }
    // Not saved: the destination reports it again from its own restored query.
    val searchOverlayReports = remember { SearchOverlayReports() }
    val selectionChromeHost = remember { DocumentSelectionChromeHost() }
    return remember {
        AppShellUiState(
            foldersTabReselectionVersionState = foldersTabReselectionVersion,
            homeEmptyWelcomeVisibleState = homeEmptyWelcomeVisible,
            documentMenuScrimVisibleState = documentMenuScrimVisible,
            searchOverlayReports = searchOverlayReports,
            selectionChromeHost = selectionChromeHost
        )
    }
}

/** The shell layout decisions for one frame, derived and never stored. */
internal data class AppShellLayout(
    val presentation: ShellPresentation,
    val bottomShellState: BottomShellState,
    val renderBottomShellSlot: Boolean,
    /** The tabs and Scan are drawn; they can be on their way back before they take touch. */
    val bottomShellSlotShown: Boolean,
    val bottomShellSlotEnabled: Boolean,
    /** The tabs and Scan leave and return with the list under Detail, along its axis. */
    val shellFollowsDetail: Boolean,
    val renderAppScaffold: Boolean,
    val hideAppScaffoldForScanFlow: Boolean,
    /** The hidden scaffold takes no Back and is not in the accessibility tree. */
    val appScaffoldInert: Boolean,
    val renderShellSnackbarHost: Boolean
)

internal fun deriveAppShellLayout(
    currentRoute: String?,
    documentListOrigin: DocumentListOrigin,
    startupState: StartupState,
    shell: AppShellUiState,
    scanFlow: ScanFlowUiState,
    documentAcquisitionInProgress: Boolean,
    listChrome: ListChrome,
    /** The shell navigation's `isCurrentEntry`, the one committed-current-entry rule. */
    isCurrentEntry: (String) -> Boolean
): AppShellLayout {
    val presentation = shellPresentationForRoute(currentRoute)
    val bottomShellState = deriveBottomShellState(
        presentation = presentation,
        selectedDestination = selectedBottomDestinationForRoute(
            route = currentRoute,
            documentListOrigin = documentListOrigin
        ),
        documentAcquisitionInProgress = documentAcquisitionInProgress,
        appLockInitializing = startupState == StartupState.Loading,
        appLocked = startupState == StartupState.Locked,
        selectionModeActive = shell.selectionModeActive,
        listChromeVisible = listChrome.shown,
        searchOverlayActive = shell.searchOverlayCoversCurrentEntry(isCurrentEntry)
    )
    val onPostScanRoute = currentRoute == Routes.POST_SCAN_REVIEW ||
        currentRoute == Routes.POST_SCAN_REVIEW_SESSION
    return AppShellLayout(
        presentation = presentation,
        bottomShellState = bottomShellState,
        // Detail keeps the slot measured: its layers fade out with the list and the slot then paints
        // nothing and takes no touch, but the list under Detail keeps its bottom clearance, so it
        // never relays out - and reveals the row the tabs covered - while Detail opens or closes.
        renderBottomShellSlot = presentation != ShellPresentation.TaskFullscreen ||
            shell.selectionChrome != null ||
            currentRoute == Routes.DOCUMENT_DETAIL,
        bottomShellSlotShown = presentation != ShellPresentation.TaskFullscreen &&
            listChrome.shown &&
            startupState != StartupState.Loading &&
            startupState != StartupState.Locked,
        bottomShellSlotEnabled = presentation != ShellPresentation.TaskFullscreen &&
            listChrome.touchable &&
            startupState != StartupState.Loading &&
            startupState != StartupState.Locked,
        shellFollowsDetail = listChrome.followsDetail,
        // While the external scanner is open the scaffold stays composed, hidden and inert under
        // the scan-flow shell, so a cancelled scan returns to the same Home instead of composing
        // it from scratch. From PreparingReview on, Home stays out until the review is current.
        renderAppScaffold = !scanFlow.active || onPostScanRoute || scanFlow.externalScannerOpen,
        hideAppScaffoldForScanFlow = scanFlow.active && !scanFlow.finalContentReady &&
            !scanFlow.slowImportReviewExposed,
        appScaffoldInert = scanFlow.externalScannerOpen,
        renderShellSnackbarHost = shellRendersSnackbarHost(currentRoute)
    )
}

/**
 * What the list chrome - the tabs and Scan - does this frame: whether it is drawn,
 * whether it takes touch, and whether it moves with the list under Detail.
 */
internal data class ListChrome(
    val shown: Boolean,
    val touchable: Boolean,
    val followsDetail: Boolean = false
) {
    companion object {
        /** No Detail in flight: drawn and live together, or neither. */
        fun settled(visible: Boolean) = ListChrome(shown = visible, touchable = visible)
    }
}

internal fun listChromeOf(
    documentTransitionCoordinator: DocumentTransitionCoordinator,
    currentRoute: String?,
    currentDocumentId: Long?
): ListChrome = ListChrome(
    shown = isListChromeShown(documentTransitionCoordinator, currentRoute, currentDocumentId),
    touchable = isListChromeVisible(documentTransitionCoordinator, currentRoute, currentDocumentId),
    followsDetail = shellFollowsDetail(documentTransitionCoordinator, currentRoute)
)

/**
 * List chrome belongs to the list surfaces only: it takes touch only while no
 * Detail is on screen. It is hidden while the detail workspace owns the screen,
 * even before the route itself has changed, and a popped Detail still leaving
 * keeps it from taking touch, after the route has changed.
 */
internal fun isListChromeVisible(
    documentTransitionCoordinator: DocumentTransitionCoordinator,
    currentRoute: String?,
    currentDocumentId: Long?
): Boolean =
    // The shell draws above the navigation host, so Scan and the tabs would
    // otherwise sit on top of the leaving Detail and take its taps.
    !documentTransitionCoordinator.detailOnScreen &&
        isListChromeShown(documentTransitionCoordinator, currentRoute, currentDocumentId)

/**
 * Whether list chrome is drawn. Unlike [isListChromeVisible] it returns with the
 * list while a popped Detail is still leaving, so the tabs and Scan come back in
 * the same motion as the list instead of after it; they take no touch until
 * Detail has gone.
 */
internal fun isListChromeShown(
    documentTransitionCoordinator: DocumentTransitionCoordinator,
    currentRoute: String?,
    currentDocumentId: Long?
): Boolean {
    // A stale detail transition may survive a direct return from a task flow
    // (such as import review). Top-level destinations always own list chrome,
    // so that stale state must not leave their reserved bottom slot empty.
    if (currentRoute in topLevelRoutes) return true
    if (documentTransitionCoordinator.detailOnScreen && currentRoute in DocumentDetailListRoutes) return true
    val workspaceMode = deriveDocumentWorkspaceMode(
        currentRoute = currentRoute,
        documentId = currentDocumentId,
        transitionOrigin = documentTransitionCoordinator.origin
    )
    return documentTransitionCoordinator.chromeState == DocumentFlowChromeState.List &&
        workspaceMode !is DocumentWorkspaceMode.Document
}

/**
 * The shell's tabs and Scan move with the list while Detail opens over it, sits on
 * it, or leaves it; at any other time they keep their own swap motion.
 */
internal fun shellFollowsDetail(
    documentTransitionCoordinator: DocumentTransitionCoordinator,
    currentRoute: String?
): Boolean =
    currentRoute == Routes.DOCUMENT_DETAIL ||
        documentTransitionCoordinator.detailOnScreen ||
        documentTransitionCoordinator.chromeState != DocumentFlowChromeState.List
