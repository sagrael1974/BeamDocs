package com.rafaelpaula.beamdocs.navigation

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.navigation.DocumentListOrigin
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSharedElement
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSharedKey
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSharedTransitionContext
import com.rafaelpaula.beamdocs.documents.ui.contract.LocalDocumentSharedTransition
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsRoute
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsRouteChrome
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsRouteEntry
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsRouteNavigation
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsTopLevelMode
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsViewModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentRemindersRoute

/**
 * Home, filtered list, folders, favorites and reminders. They share the
 * documents list surface and the shared-element handoff into detail.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
internal fun NavGraphBuilder.documentListDestinations(
    graph: AppNavGraphContext,
    sharedTransitionScope: SharedTransitionScope
) {
    val navController = graph.navController
    val documentTransitionCoordinator = graph.documentTransitionCoordinator
    val pdfWarmupCoordinator = graph.pdfWarmupCoordinator
    val predictedPreviewWidthPx = graph.predictedPreviewWidthPx
    val shellPadding = graph.chrome.shellPadding
    val snackbarHostState = graph.chrome.snackbarHostState
    val onScanClick = graph.chrome.onScanClick
    val onImportPdfClick = graph.chrome.onImportPdfClick
    val importPdfEnabled = graph.chrome.importPdfEnabled
    val onHomeEmptyChanged = graph.chrome.onHomeEmptyChanged
    val onSearchOverlayChanged = graph.chrome.onSearchOverlayChanged
    val onFoldersRootWithoutCustomFoldersVisibleChanged =
        graph.chrome.onFoldersRootWithoutCustomFoldersVisibleChanged
    val onDocumentSelectionChromeChanged = graph.chrome.onDocumentSelectionChromeChanged
    val foldersTabReselectionVersion = graph.chrome.foldersTabReselectionVersion
    val onDocumentMenuExpandedChange = graph.callbacks.onDocumentMenuExpandedChange
    val onDocumentsFirstFrame = graph.callbacks.onDocumentsFirstFrame

    composable(Routes.DOCUMENTS) { backStackEntry ->
        val documentsViewModel: DocumentsViewModel = hiltViewModel()
        val selectionChromeOwnerId = rememberSelectionChromeOwnerId(backStackEntry)
        val transitionContext = DocumentSharedTransitionContext(
            transitionScope = sharedTransitionScope,
            visibilityScope = this@composable,
            sourceKeyFor = { documentId ->
                DocumentSharedKey(documentId, backStackEntry.id, "home-document-$documentId", DocumentSharedElement.Thumbnail)
            },
            activeKey = {
                documentTransitionCoordinator.origin?.documentId?.let(
                    documentTransitionCoordinator::activeSharedThumbnailKeyFor
                )
            },
            onSourceThumbnailBoundsChanged = documentTransitionCoordinator::onSourceThumbnailBoundsChanged
        )
        CompositionLocalProvider(LocalDocumentSharedTransition provides transitionContext) {
        UnderBottomShellDestination(shellPadding) { bottomShellHeight ->
            DocumentsRoute(
                entry = DocumentsRouteEntry(topLevelMode = DocumentsTopLevelMode.Home),
                chrome = DocumentsRouteChrome(
                    snackbarHostState = snackbarHostState,
                    bottomShellHeight = bottomShellHeight,
                    selectionChromeOwnerId = selectionChromeOwnerId,
                    onSelectionChromeChanged = onDocumentSelectionChromeChanged,
                    onScanClick = onScanClick,
                    onImportPdfClick = onImportPdfClick,
                    importPdfEnabled = importPdfEnabled,
                    onHomeEmptyChanged = onHomeEmptyChanged,
                    onSearchOverlayChanged = onSearchOverlayChanged,
                    onFoldersRootWithoutCustomFoldersVisibleChanged = {
                        onFoldersRootWithoutCustomFoldersVisibleChanged(false)
                    },
                    onFirstFrame = onDocumentsFirstFrame,
                    onDocumentMenuExpandedChange = onDocumentMenuExpandedChange
                ),
                navigation = DocumentsRouteNavigation(
                    onNavigateToDetail = { id, thumbnailUri ->
                        pdfWarmupCoordinator.warmUpFirstPage(id, predictedPreviewWidthPx)
                        beginDocumentDetailNavigation(
                            navController = navController,
                            documentTransitionCoordinator = documentTransitionCoordinator,
                            sourceBackStackEntry = backStackEntry,
                            documentId = id,
                            sourceItemKey = "home-document-$id",
                            thumbnailUri = thumbnailUri,
                            originKey = TopLevelDestinationKey.Home
                        )
                    },
                    onNavigateToDocumentReminder = { id ->
                        beginDocumentDetailFadeNavigation(
                            navController = navController,
                            documentTransitionCoordinator = documentTransitionCoordinator,
                            documentId = id,
                            openReminder = true
                        )
                    },
                    onNavigateToReminders = {
                        navController.navigate(Routes.documentReminders(DocumentListOrigin.Start)) {
                            launchSingleTop = true
                        }
                    },
                    onNavigateToSettings = {
                        navController.navigate(Routes.SETTINGS) {
                            launchSingleTop = true
                        }
                    },
                    onNavigateToSignDocument = { id ->
                        beginDocumentDetailFadeNavigation(
                            navController, documentTransitionCoordinator, id, startSigning = true
                        )
                    },
                    onNavigateToDocumentList = { filter ->
                        navController.navigate(
                            Routes.documentList(filter, DocumentListOrigin.Start)
                        ) {
                            launchSingleTop = true
                        }
                    }
                ),
                viewModel = documentsViewModel
            )
        }
        }
    }

    composable(
        route = Routes.DOCUMENT_LIST,
        arguments = listOf(
            navArgument("filter") { type = NavType.StringType },
            navArgument("origin") {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            }
        )
    ) { backStackEntry ->
        val filter = DocumentListFilter.fromRouteKey(backStackEntry.arguments?.getString("filter"))
        val origin = DocumentListOrigin.fromRouteKey(backStackEntry.arguments?.getString("origin"))
            ?: DocumentListOrigin.Start
        if (filter == null) {
            LaunchedEffect(Unit) {
                navController.navigate(Routes.DOCUMENTS) {
                    popUpTo(Routes.DOCUMENTS) { inclusive = false }
                    launchSingleTop = true
                }
            }
            return@composable
        }
        val documentsViewModel: DocumentsViewModel = sharedDocumentsViewModelOrLocal(navController)
        val selectionChromeOwnerId = rememberSelectionChromeOwnerId(backStackEntry)
        val transitionContext = DocumentSharedTransitionContext(
            transitionScope = sharedTransitionScope,
            visibilityScope = this@composable,
            sourceKeyFor = { documentId ->
                DocumentSharedKey(
                    documentId,
                    backStackEntry.id,
                    "document-list-${filter.routeKey}-document-$documentId",
                    DocumentSharedElement.Thumbnail
                )
            },
            activeKey = {
                documentTransitionCoordinator.origin?.documentId?.let(
                    documentTransitionCoordinator::activeSharedThumbnailKeyFor
                )
            },
            onSourceThumbnailBoundsChanged = documentTransitionCoordinator::onSourceThumbnailBoundsChanged
        )
        CompositionLocalProvider(LocalDocumentSharedTransition provides transitionContext) {
        UnderBottomShellDestination(shellPadding) { bottomShellHeight ->
            DocumentsRoute(
                entry = DocumentsRouteEntry(
                    topLevelMode = DocumentsTopLevelMode.Home,
                    documentListFilter = filter
                ),
                chrome = DocumentsRouteChrome(
                    snackbarHostState = snackbarHostState,
                    bottomShellHeight = bottomShellHeight,
                    selectionChromeOwnerId = selectionChromeOwnerId,
                    onSelectionChromeChanged = onDocumentSelectionChromeChanged,
                    onScanClick = onScanClick,
                    onImportPdfClick = onImportPdfClick,
                    importPdfEnabled = importPdfEnabled,
                    onHomeEmptyChanged = { onHomeEmptyChanged(false) },
                    onFoldersRootWithoutCustomFoldersVisibleChanged = {
                        onFoldersRootWithoutCustomFoldersVisibleChanged(false)
                    },
                    onDocumentMenuExpandedChange = onDocumentMenuExpandedChange
                ),
                navigation = DocumentsRouteNavigation(
                    onNavigateToDetail = { id, thumbnailUri ->
                        pdfWarmupCoordinator.warmUpFirstPage(id, predictedPreviewWidthPx)
                        beginDocumentDetailNavigation(
                            navController = navController,
                            documentTransitionCoordinator = documentTransitionCoordinator,
                            sourceBackStackEntry = backStackEntry,
                            documentId = id,
                            sourceItemKey = "document-list-${filter.routeKey}-document-$id",
                            thumbnailUri = thumbnailUri,
                            originKey = origin.toTopLevelDestinationKey()
                        )
                    },
                    onNavigateToDocumentReminder = { id ->
                        beginDocumentDetailFadeNavigation(
                            navController = navController,
                            documentTransitionCoordinator = documentTransitionCoordinator,
                            documentId = id,
                            openReminder = true
                        )
                    },
                    onNavigateToReminders = {
                        navController.navigate(Routes.documentReminders(origin)) {
                            launchSingleTop = true
                        }
                    },
                    onNavigateToSettings = {
                        navController.navigate(Routes.SETTINGS) {
                            launchSingleTop = true
                        }
                    },
                    onNavigateToSignDocument = { id ->
                        beginDocumentDetailFadeNavigation(
                            navController, documentTransitionCoordinator, id, startSigning = true
                        )
                    },
                    onNavigateBackFromDocumentList = { navController.popBackStack() }
                ),
                viewModel = documentsViewModel
            )
        }
        }
    }

    composable(Routes.FOLDERS) { backStackEntry ->
        val documentsViewModel: DocumentsViewModel = sharedDocumentsViewModelOrLocal(navController)
        val selectionChromeOwnerId = rememberSelectionChromeOwnerId(backStackEntry)
        val transitionContext = DocumentSharedTransitionContext(
            transitionScope = sharedTransitionScope,
            visibilityScope = this@composable,
            sourceKeyFor = { documentId ->
                DocumentSharedKey(documentId, backStackEntry.id, "folders-document-$documentId", DocumentSharedElement.Thumbnail)
            },
            activeKey = {
                documentTransitionCoordinator.origin?.documentId?.let(
                    documentTransitionCoordinator::activeSharedThumbnailKeyFor
                )
            },
            onSourceThumbnailBoundsChanged = documentTransitionCoordinator::onSourceThumbnailBoundsChanged
        )
        CompositionLocalProvider(LocalDocumentSharedTransition provides transitionContext) {
        UnderBottomShellDestination(shellPadding) { bottomShellHeight ->
            DocumentsRoute(
                entry = DocumentsRouteEntry(
                    topLevelMode = DocumentsTopLevelMode.Folders,
                    foldersTabReselectionVersion = foldersTabReselectionVersion
                ),
                chrome = DocumentsRouteChrome(
                    snackbarHostState = snackbarHostState,
                    bottomShellHeight = bottomShellHeight,
                    selectionChromeOwnerId = selectionChromeOwnerId,
                    onSelectionChromeChanged = onDocumentSelectionChromeChanged,
                    onScanClick = onScanClick,
                    onImportPdfClick = onImportPdfClick,
                    importPdfEnabled = importPdfEnabled,
                    onHomeEmptyChanged = { onHomeEmptyChanged(false) },
                    onFoldersRootWithoutCustomFoldersVisibleChanged =
                        onFoldersRootWithoutCustomFoldersVisibleChanged,
                    onDocumentMenuExpandedChange = onDocumentMenuExpandedChange
                ),
                navigation = DocumentsRouteNavigation(
                    onNavigateToDetail = { id, thumbnailUri ->
                        pdfWarmupCoordinator.warmUpFirstPage(id, predictedPreviewWidthPx)
                        beginDocumentDetailNavigation(
                            navController = navController,
                            documentTransitionCoordinator = documentTransitionCoordinator,
                            sourceBackStackEntry = backStackEntry,
                            documentId = id,
                            sourceItemKey = "folders-document-$id",
                            thumbnailUri = thumbnailUri,
                            originKey = TopLevelDestinationKey.Folders
                        )
                    },
                    onNavigateToDocumentReminder = { id ->
                        beginDocumentDetailFadeNavigation(
                            navController = navController,
                            documentTransitionCoordinator = documentTransitionCoordinator,
                            documentId = id,
                            openReminder = true
                        )
                    },
                    onNavigateToReminders = {
                        navController.navigate(Routes.documentReminders(DocumentListOrigin.Folders)) {
                            launchSingleTop = true
                        }
                    },
                    onNavigateToSettings = {
                        navController.navigate(Routes.SETTINGS) {
                            launchSingleTop = true
                        }
                    },
                    onNavigateToSignDocument = { id ->
                        beginDocumentDetailFadeNavigation(
                            navController, documentTransitionCoordinator, id, startSigning = true
                        )
                    },
                    onNavigateToDocumentList = { filter ->
                        navController.navigate(
                            Routes.documentList(filter, DocumentListOrigin.Folders)
                        ) {
                            launchSingleTop = true
                        }
                    }
                ),
                viewModel = documentsViewModel
            )
        }
        }
    }

    composable(Routes.FAVORITES) { backStackEntry ->
        val documentsViewModel: DocumentsViewModel = sharedDocumentsViewModelOrLocal(navController)
        val selectionChromeOwnerId = rememberSelectionChromeOwnerId(backStackEntry)
        val transitionContext = DocumentSharedTransitionContext(
            transitionScope = sharedTransitionScope,
            visibilityScope = this@composable,
            sourceKeyFor = { documentId ->
                DocumentSharedKey(documentId, backStackEntry.id, "favorites-document-$documentId", DocumentSharedElement.Thumbnail)
            },
            activeKey = {
                documentTransitionCoordinator.origin?.documentId?.let(
                    documentTransitionCoordinator::activeSharedThumbnailKeyFor
                )
            },
            onSourceThumbnailBoundsChanged = documentTransitionCoordinator::onSourceThumbnailBoundsChanged
        )
        CompositionLocalProvider(LocalDocumentSharedTransition provides transitionContext) {
        UnderBottomShellDestination(shellPadding) { bottomShellHeight ->
            DocumentsRoute(
                entry = DocumentsRouteEntry(topLevelMode = DocumentsTopLevelMode.Favorites),
                chrome = DocumentsRouteChrome(
                    snackbarHostState = snackbarHostState,
                    bottomShellHeight = bottomShellHeight,
                    selectionChromeOwnerId = selectionChromeOwnerId,
                    onSelectionChromeChanged = onDocumentSelectionChromeChanged,
                    onScanClick = onScanClick,
                    onImportPdfClick = onImportPdfClick,
                    importPdfEnabled = importPdfEnabled,
                    onHomeEmptyChanged = { onHomeEmptyChanged(false) },
                    onFoldersRootWithoutCustomFoldersVisibleChanged = {
                        onFoldersRootWithoutCustomFoldersVisibleChanged(false)
                    },
                    onDocumentMenuExpandedChange = onDocumentMenuExpandedChange
                ),
                navigation = DocumentsRouteNavigation(
                    onNavigateToDetail = { id, thumbnailUri ->
                        pdfWarmupCoordinator.warmUpFirstPage(id, predictedPreviewWidthPx)
                        beginDocumentDetailNavigation(
                            navController = navController,
                            documentTransitionCoordinator = documentTransitionCoordinator,
                            sourceBackStackEntry = backStackEntry,
                            documentId = id,
                            sourceItemKey = "favorites-document-$id",
                            thumbnailUri = thumbnailUri,
                            originKey = TopLevelDestinationKey.Favorites
                        )
                    },
                    onNavigateToDocumentReminder = { id ->
                        beginDocumentDetailFadeNavigation(
                            navController = navController,
                            documentTransitionCoordinator = documentTransitionCoordinator,
                            documentId = id,
                            openReminder = true
                        )
                    },
                    onNavigateToReminders = {
                        navController.navigate(Routes.documentReminders(DocumentListOrigin.Favorites)) {
                            launchSingleTop = true
                        }
                    },
                    onNavigateToSettings = {
                        navController.navigate(Routes.SETTINGS) {
                            launchSingleTop = true
                        }
                    },
                    onNavigateToSignDocument = { id ->
                        beginDocumentDetailFadeNavigation(
                            navController, documentTransitionCoordinator, id, startSigning = true
                        )
                    }
                ),
                viewModel = documentsViewModel
            )
        }
        }
    }

    composable(
        route = Routes.DOCUMENT_REMINDERS,
        arguments = listOf(
            navArgument("origin") {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            }
        )
    ) { backStackEntry ->
        val remindersOrigin =
            DocumentListOrigin.fromRouteKey(backStackEntry.arguments?.getString("origin"))
                ?: DocumentListOrigin.Start
        val documentsViewModel: DocumentsViewModel = sharedDocumentsViewModelOrLocal(navController)
        TopLevelDestination(shellPadding) {
            DocumentRemindersRoute(
                snackbarHostState = snackbarHostState,
                hostSnackbar = false,
                onNavigateToDetail = { id ->
                    beginDocumentDetailFadeNavigation(
                        navController = navController,
                        documentTransitionCoordinator = documentTransitionCoordinator,
                        documentId = id
                    )
                },
                onNavigateToDocumentReminder = { id ->
                    beginDocumentDetailFadeNavigation(
                        navController = navController,
                        documentTransitionCoordinator = documentTransitionCoordinator,
                        documentId = id,
                        openReminder = true
                    )
                },
                onNavigateToDocumentList = {
                    navController.navigate(
                        Routes.documentList(DocumentListFilter.ALL, remindersOrigin)
                    ) {
                        launchSingleTop = true
                    }
                },
                onBack = { navController.popBackStack() },
                viewModel = documentsViewModel
            )
        }
    }
}
