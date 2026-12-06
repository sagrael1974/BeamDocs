package com.rafaelpaula.beamdocs.navigation

import androidx.compose.runtime.LaunchedEffect
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.navigation.DocumentListOrigin
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsRoute
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsRouteChrome
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsRouteEntry
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsRouteNavigation
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsTopLevelMode
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsViewModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentRemindersRoute

/**
 * Home, filtered list, folders, favorites and reminders. They share the
 * documents list surface and fade out in place while Detail fades in over them.
 * Between each other and the Settings tab they change page with the shared crossfade
 * ([ShellPageRoutes]).
 */
internal fun NavGraphBuilder.documentListDestinations(graph: AppNavGraphContext) {
    val navController = graph.navController
    val documentTransitionCoordinator = graph.documentTransitionCoordinator
    val onDocumentMenuExpandedChange = graph.callbacks.onDocumentMenuExpandedChange
    val onDocumentsFirstFrame = graph.callbacks.onDocumentsFirstFrame

    composable(
        route = Routes.DOCUMENTS,
        enterTransition = { shellPageEnter(graph.reducedMotion()) },
        exitTransition = { listPageExit(graph.detailMotion()) },
        popEnterTransition = { listPagePopEnter(graph.detailMotion()) },
        popExitTransition = { shellPageExit(graph.reducedMotion()) }
    ) { backStackEntry ->
        val chrome = graph.chrome
        val documentsViewModel: DocumentsViewModel = hiltViewModel()
        val selectionChromeOwnerId = rememberSelectionChromeOwnerId(backStackEntry)
        TopLevelDestination(chrome.shellPadding) {
            BeamScreenTheme(BeamScreen.Start) {
                DocumentsRoute(
                    entry = DocumentsRouteEntry(topLevelMode = DocumentsTopLevelMode.Home),
                    chrome = DocumentsRouteChrome(
                        snackbarHostState = chrome.snackbarHostState,
                        selectionChromeOwnerId = selectionChromeOwnerId,
                        onSelectionChromeChanged = chrome.onDocumentSelectionChromeChanged,
                        onScanClick = chrome.onScanClick,
                        onImportPdfClick = chrome.onImportPdfClick,
                        isCurrentBackStackEntry = navController.isCurrentBackStackEntry(backStackEntry),
                        importPdfEnabled = chrome.importPdfEnabled,
                        onHomeEmptyChanged = chrome.onHomeEmptyChanged,
                        onSearchOverlayChanged = chrome.onSearchOverlayChanged,
                        onFirstFrame = onDocumentsFirstFrame,
                        onDocumentMenuExpandedChange = onDocumentMenuExpandedChange,
                        startupReveal = graph.documentsStartupReveal(backStackEntry)
                    ),
                    navigation = DocumentsRouteNavigation(
                        onNavigateToDetail = { id, thumbnailUri ->
                            graph.warmUpDetailEntry(id, thumbnailUri)
                            beginDocumentDetailNavigation(
                                navController = navController,
                                documentTransitionCoordinator = documentTransitionCoordinator,
                                documentId = id,
                                thumbnailUri = thumbnailUri,
                                originKey = TopLevelDestinationKey.Home
                            )
                        },
                        onNavigateToDocumentReminder = { id, thumbnailUri ->
                            graph.warmUpDetailEntry(id, thumbnailUri)
                            beginDocumentDetailFadeNavigation(
                                navController = navController,
                                documentTransitionCoordinator = documentTransitionCoordinator,
                                documentId = id,
                                thumbnailUri = thumbnailUri,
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
                        onNavigateToSignDocument = { id, thumbnailUri ->
                            graph.warmUpDetailEntry(id, thumbnailUri)
                            beginDocumentDetailFadeNavigation(
                                navController = navController,
                                documentTransitionCoordinator = documentTransitionCoordinator,
                                documentId = id,
                                thumbnailUri = thumbnailUri,
                                startSigning = true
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
        ),
        enterTransition = { shellPageEnter(graph.reducedMotion()) },
        exitTransition = { listPageExit(graph.detailMotion()) },
        popEnterTransition = { listPagePopEnter(graph.detailMotion()) },
        popExitTransition = { shellPageExit(graph.reducedMotion()) }
    ) { backStackEntry ->
        val chrome = graph.chrome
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
        TopLevelDestination(chrome.shellPadding) {
            DocumentsRoute(
                entry = DocumentsRouteEntry(
                    topLevelMode = DocumentsTopLevelMode.Home,
                    documentListFilter = filter
                ),
                chrome = DocumentsRouteChrome(
                    snackbarHostState = chrome.snackbarHostState,
                    selectionChromeOwnerId = selectionChromeOwnerId,
                    onSelectionChromeChanged = chrome.onDocumentSelectionChromeChanged,
                    onScanClick = chrome.onScanClick,
                    onImportPdfClick = chrome.onImportPdfClick,
                    isCurrentBackStackEntry = navController.isCurrentBackStackEntry(backStackEntry),
                    importPdfEnabled = chrome.importPdfEnabled,
                    onHomeEmptyChanged = { chrome.onHomeEmptyChanged(false) },
                    onDocumentMenuExpandedChange = onDocumentMenuExpandedChange
                ),
                navigation = DocumentsRouteNavigation(
                    onNavigateToDetail = { id, thumbnailUri ->
                        graph.warmUpDetailEntry(id, thumbnailUri)
                        beginDocumentDetailNavigation(
                            navController = navController,
                            documentTransitionCoordinator = documentTransitionCoordinator,
                            documentId = id,
                            thumbnailUri = thumbnailUri,
                            originKey = origin.toTopLevelDestinationKey()
                        )
                    },
                    onNavigateToDocumentReminder = { id, thumbnailUri ->
                        graph.warmUpDetailEntry(id, thumbnailUri)
                        beginDocumentDetailFadeNavigation(
                            navController = navController,
                            documentTransitionCoordinator = documentTransitionCoordinator,
                            documentId = id,
                            thumbnailUri = thumbnailUri,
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
                    onNavigateToSignDocument = { id, thumbnailUri ->
                        graph.warmUpDetailEntry(id, thumbnailUri)
                        beginDocumentDetailFadeNavigation(
                            navController = navController,
                            documentTransitionCoordinator = documentTransitionCoordinator,
                            documentId = id,
                            thumbnailUri = thumbnailUri,
                            startSigning = true
                        )
                    },
                    onNavigateBackFromDocumentList = { navController.popBackStack() }
                ),
                viewModel = documentsViewModel
            )
        }
    }

    composable(
        route = Routes.FOLDERS,
        enterTransition = { shellPageEnter(graph.reducedMotion()) },
        exitTransition = { listPageExit(graph.detailMotion()) },
        popEnterTransition = { listPagePopEnter(graph.detailMotion()) },
        popExitTransition = { shellPageExit(graph.reducedMotion()) }
    ) { backStackEntry ->
        val chrome = graph.chrome
        val documentsViewModel: DocumentsViewModel = sharedDocumentsViewModelOrLocal(navController)
        val selectionChromeOwnerId = rememberSelectionChromeOwnerId(backStackEntry)
        TopLevelDestination(chrome.shellPadding) {
            DocumentsRoute(
                entry = DocumentsRouteEntry(
                    topLevelMode = DocumentsTopLevelMode.Folders,
                    foldersTabReselectionVersion = chrome.foldersTabReselectionVersion
                ),
                chrome = DocumentsRouteChrome(
                    snackbarHostState = chrome.snackbarHostState,
                    selectionChromeOwnerId = selectionChromeOwnerId,
                    onSelectionChromeChanged = chrome.onDocumentSelectionChromeChanged,
                    onScanClick = chrome.onScanClick,
                    onImportPdfClick = chrome.onImportPdfClick,
                    isCurrentBackStackEntry = navController.isCurrentBackStackEntry(backStackEntry),
                    importPdfEnabled = chrome.importPdfEnabled,
                    onHomeEmptyChanged = { chrome.onHomeEmptyChanged(false) },
                    onDocumentMenuExpandedChange = onDocumentMenuExpandedChange,
                    startupReveal = graph.documentsStartupReveal(backStackEntry)
                ),
                navigation = DocumentsRouteNavigation(
                    onNavigateToDetail = { id, thumbnailUri ->
                        graph.warmUpDetailEntry(id, thumbnailUri)
                        beginDocumentDetailNavigation(
                            navController = navController,
                            documentTransitionCoordinator = documentTransitionCoordinator,
                            documentId = id,
                            thumbnailUri = thumbnailUri,
                            originKey = TopLevelDestinationKey.Folders
                        )
                    },
                    onNavigateToDocumentReminder = { id, thumbnailUri ->
                        graph.warmUpDetailEntry(id, thumbnailUri)
                        beginDocumentDetailFadeNavigation(
                            navController = navController,
                            documentTransitionCoordinator = documentTransitionCoordinator,
                            documentId = id,
                            thumbnailUri = thumbnailUri,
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
                    onNavigateToSignDocument = { id, thumbnailUri ->
                        graph.warmUpDetailEntry(id, thumbnailUri)
                        beginDocumentDetailFadeNavigation(
                            navController = navController,
                            documentTransitionCoordinator = documentTransitionCoordinator,
                            documentId = id,
                            thumbnailUri = thumbnailUri,
                            startSigning = true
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

    composable(
        route = Routes.FAVORITES,
        enterTransition = { shellPageEnter(graph.reducedMotion()) },
        exitTransition = { listPageExit(graph.detailMotion()) },
        popEnterTransition = { listPagePopEnter(graph.detailMotion()) },
        popExitTransition = { shellPageExit(graph.reducedMotion()) }
    ) { backStackEntry ->
        val chrome = graph.chrome
        val documentsViewModel: DocumentsViewModel = sharedDocumentsViewModelOrLocal(navController)
        val selectionChromeOwnerId = rememberSelectionChromeOwnerId(backStackEntry)
        TopLevelDestination(chrome.shellPadding) {
            DocumentsRoute(
                entry = DocumentsRouteEntry(topLevelMode = DocumentsTopLevelMode.Favorites),
                chrome = DocumentsRouteChrome(
                    snackbarHostState = chrome.snackbarHostState,
                    selectionChromeOwnerId = selectionChromeOwnerId,
                    onSelectionChromeChanged = chrome.onDocumentSelectionChromeChanged,
                    onScanClick = chrome.onScanClick,
                    onImportPdfClick = chrome.onImportPdfClick,
                    isCurrentBackStackEntry = navController.isCurrentBackStackEntry(backStackEntry),
                    importPdfEnabled = chrome.importPdfEnabled,
                    onHomeEmptyChanged = { chrome.onHomeEmptyChanged(false) },
                    onDocumentMenuExpandedChange = onDocumentMenuExpandedChange,
                    startupReveal = graph.documentsStartupReveal(backStackEntry)
                ),
                navigation = DocumentsRouteNavigation(
                    onNavigateToDetail = { id, thumbnailUri ->
                        graph.warmUpDetailEntry(id, thumbnailUri)
                        beginDocumentDetailNavigation(
                            navController = navController,
                            documentTransitionCoordinator = documentTransitionCoordinator,
                            documentId = id,
                            thumbnailUri = thumbnailUri,
                            originKey = TopLevelDestinationKey.Favorites
                        )
                    },
                    onNavigateToDocumentReminder = { id, thumbnailUri ->
                        graph.warmUpDetailEntry(id, thumbnailUri)
                        beginDocumentDetailFadeNavigation(
                            navController = navController,
                            documentTransitionCoordinator = documentTransitionCoordinator,
                            documentId = id,
                            thumbnailUri = thumbnailUri,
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
                    onNavigateToSignDocument = { id, thumbnailUri ->
                        graph.warmUpDetailEntry(id, thumbnailUri)
                        beginDocumentDetailFadeNavigation(
                            navController = navController,
                            documentTransitionCoordinator = documentTransitionCoordinator,
                            documentId = id,
                            thumbnailUri = thumbnailUri,
                            startSigning = true
                        )
                    }
                ),
                viewModel = documentsViewModel
            )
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
        ),
        enterTransition = { shellPageEnter(graph.reducedMotion()) },
        exitTransition = { listPageExit(graph.detailMotion()) },
        popEnterTransition = { listPagePopEnter(graph.detailMotion()) },
        popExitTransition = { shellPageExit(graph.reducedMotion()) }
    ) { backStackEntry ->
        val chrome = graph.chrome
        val remindersOrigin =
            DocumentListOrigin.fromRouteKey(backStackEntry.arguments?.getString("origin"))
                ?: DocumentListOrigin.Start
        val documentsViewModel: DocumentsViewModel = sharedDocumentsViewModelOrLocal(navController)
        TopLevelDestination(chrome.shellPadding) {
            DocumentRemindersRoute(
                snackbarHostState = chrome.snackbarHostState,
                hostSnackbar = false,
                onNavigateToDetail = { id, thumbnailUri ->
                    graph.warmUpDetailEntry(id, thumbnailUri)
                    beginDocumentDetailFadeNavigation(
                        navController = navController,
                        documentTransitionCoordinator = documentTransitionCoordinator,
                        documentId = id,
                        thumbnailUri = thumbnailUri
                    )
                },
                onNavigateToDocumentReminder = { id, thumbnailUri ->
                    graph.warmUpDetailEntry(id, thumbnailUri)
                    beginDocumentDetailFadeNavigation(
                        navController = navController,
                        documentTransitionCoordinator = documentTransitionCoordinator,
                        documentId = id,
                        thumbnailUri = thumbnailUri,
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
