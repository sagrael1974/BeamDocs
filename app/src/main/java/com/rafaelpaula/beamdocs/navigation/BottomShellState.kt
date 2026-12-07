package com.rafaelpaula.beamdocs.navigation

import com.rafaelpaula.beamdocs.core.navigation.DocumentListOrigin
import com.rafaelpaula.beamdocs.core.navigation.Routes

internal data class BottomShellState(
    val visible: Boolean,
    val scanEnabled: Boolean,
    val selectedDestination: BottomDestination?
)

internal enum class ShellPresentation {
    TopLevel,
    NestedWithShell,
    TaskFullscreen
}

/**
 * The top-level tabs, in the order the bar and the rail show them. This entry order is the one
 * declaration of the tab set and its order; [bottomDestinations] and [topLevelRoutes] derive from it.
 */
internal enum class BottomDestination(val route: String) {
    Start(Routes.DOCUMENTS),

    /** Dokumenty tab (historical name): its root offers "Wszystkie" and the folder hub "Foldery". */
    Folders(Routes.FOLDERS),

    /** Terminy tab: every saved due date. */
    DueDates(Routes.DUE_DATES),

    /** Opcje tab: the in-app settings. */
    Settings(Routes.SETTINGS);

    companion object {
        fun fromRoute(route: String?): BottomDestination? =
            entries.firstOrNull { it.route == route }
    }
}

internal val topLevelRoutes: Set<String> = BottomDestination.entries
    .map { it.route }
    .toSet()

internal fun shellPresentationForRoute(route: String?): ShellPresentation = when {
    route in topLevelRoutes -> ShellPresentation.TopLevel
    route == Routes.DOCUMENT_LIST -> ShellPresentation.NestedWithShell
    else -> ShellPresentation.TaskFullscreen
}

/**
 * Whether the shell scaffold draws the shared snackbar host on [route].
 *
 * Document detail is a fullscreen task with its own bottom dock, which the
 * shell cannot measure: a shell-hosted message there sat on the window edge
 * over Share, Sign, Remind and More. Detail renders the same host state above
 * its dock instead, so the shell steps aside rather than showing it twice.
 */
internal fun shellRendersSnackbarHost(route: String?): Boolean =
    route != Routes.DOCUMENT_DETAIL

internal fun selectedBottomDestinationForRoute(
    route: String?,
    documentListOrigin: DocumentListOrigin?
): BottomDestination? = when {
    route == Routes.DOCUMENT_LIST -> documentListOrigin.toBottomDestination()
    else -> BottomDestination.fromRoute(route)
}

internal fun deriveBottomShellState(
    presentation: ShellPresentation,
    selectedDestination: BottomDestination?,
    documentAcquisitionInProgress: Boolean,
    appLockInitializing: Boolean,
    appLocked: Boolean,
    selectionModeActive: Boolean,
    listChromeVisible: Boolean,
    searchOverlayActive: Boolean = false
): BottomShellState {
    // Full-screen search owns the whole window, keyboard included; tabs and Scan step aside.
    val visible = presentation != ShellPresentation.TaskFullscreen &&
        listChromeVisible &&
        !appLockInitializing &&
        !appLocked &&
        !selectionModeActive &&
        !searchOverlayActive
    return BottomShellState(
        visible = visible,
        scanEnabled = visible && !documentAcquisitionInProgress,
        selectedDestination = selectedDestination.takeIf { visible }
    )
}

private fun DocumentListOrigin?.toBottomDestination(): BottomDestination =
    when (this) {
        DocumentListOrigin.Folders -> BottomDestination.Folders
        DocumentListOrigin.DueDates -> BottomDestination.DueDates
        DocumentListOrigin.Start,
        null -> BottomDestination.Start
    }
