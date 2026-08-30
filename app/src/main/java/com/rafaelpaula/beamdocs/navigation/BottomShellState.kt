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

internal enum class BottomDestination(val route: String) {
    Start(Routes.DOCUMENTS),
    Folders(Routes.FOLDERS),
    Favorites(Routes.FAVORITES),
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
    route == Routes.DOCUMENT_LIST || route == Routes.DOCUMENT_REMINDERS ->
        ShellPresentation.NestedWithShell
    else -> ShellPresentation.TaskFullscreen
}

internal fun selectedBottomDestinationForRoute(
    route: String?,
    documentListOrigin: DocumentListOrigin?
): BottomDestination? = when {
    route == Routes.DOCUMENT_LIST || route == Routes.DOCUMENT_REMINDERS ->
        documentListOrigin.toBottomDestination()
    else -> BottomDestination.fromRoute(route)
}

internal fun deriveBottomShellState(
    presentation: ShellPresentation,
    selectedDestination: BottomDestination?,
    documentAcquisitionInProgress: Boolean,
    appLockInitializing: Boolean,
    appLocked: Boolean,
    selectionModeActive: Boolean,
    listChromeVisible: Boolean
): BottomShellState {
    val visible = presentation != ShellPresentation.TaskFullscreen &&
        listChromeVisible &&
        !appLockInitializing &&
        !appLocked &&
        !selectionModeActive
    return BottomShellState(
        visible = visible,
        scanEnabled = visible && !documentAcquisitionInProgress,
        selectedDestination = selectedDestination.takeIf { visible }
    )
}

private fun DocumentListOrigin?.toBottomDestination(): BottomDestination =
    when (this) {
        DocumentListOrigin.Folders -> BottomDestination.Folders
        DocumentListOrigin.Favorites -> BottomDestination.Favorites
        DocumentListOrigin.Start,
        null -> BottomDestination.Start
    }
