package com.rafaelpaula.beamdocs.navigation

import com.rafaelpaula.beamdocs.core.navigation.Routes

internal sealed interface DocumentWorkspaceMode {
    data object None : DocumentWorkspaceMode

    data class Document(
        val documentId: Long,
        val origin: TopLevelDestinationKey
    ) : DocumentWorkspaceMode
}

internal enum class TopLevelDestinationKey {
    Home,
    Folders,
    Favorites,
    Settings,
    Unknown
}

internal fun topLevelDestinationKeyForRoute(route: String?): TopLevelDestinationKey =
    when (route) {
        Routes.DOCUMENTS -> TopLevelDestinationKey.Home
        Routes.FOLDERS -> TopLevelDestinationKey.Folders
        Routes.FAVORITES -> TopLevelDestinationKey.Favorites
        Routes.SETTINGS -> TopLevelDestinationKey.Settings
        else -> TopLevelDestinationKey.Unknown
    }

internal fun routeForTopLevelDestinationKey(key: TopLevelDestinationKey): String =
    when (key) {
        TopLevelDestinationKey.Home,
        TopLevelDestinationKey.Unknown -> Routes.DOCUMENTS
        TopLevelDestinationKey.Folders -> Routes.FOLDERS
        TopLevelDestinationKey.Favorites -> Routes.FAVORITES
        TopLevelDestinationKey.Settings -> Routes.SETTINGS
    }

internal fun deriveDocumentWorkspaceMode(
    currentRoute: String?,
    documentId: Long?,
    transitionOrigin: DocumentTransitionOrigin?
): DocumentWorkspaceMode =
    if (currentRoute == Routes.DOCUMENT_DETAIL && documentId != null) {
        DocumentWorkspaceMode.Document(
            documentId = documentId,
            origin = transitionOrigin
                ?.takeIf { it.documentId == documentId }
                ?.topLevelDestinationKey
                ?: TopLevelDestinationKey.Unknown
        )
    } else {
        DocumentWorkspaceMode.None
    }
