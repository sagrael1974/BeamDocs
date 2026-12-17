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
import com.rafaelpaula.beamdocs.core.ui.callback.noOp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsRoute
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsRouteChrome
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsRouteEntry
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsRouteNavigation
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsTopLevelMode
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsViewModel
import com.rafaelpaula.beamdocs.documents.ui.list.NoSearchOverlay
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentRemindersRoute

/**
 * Start, the filtered list, Dokumenty and Terminy. They share the
 * documents list surface and fade out in place while Detail fades in over them.
 * Between each other and the Settings tab they change page with the shared crossfade
 * ([ShellPageRoutes]).
 */
internal fun NavGraphBuilder.documentListDestinations(graph: AppNavGraphContext) {
    val navController = graph.navController
    val documentTransitionCoordinator = graph.documentTransitionCoordinator
    val onDocumentMenuExpandedChange = graph.callbacks.onDocumentMenuExpandedChange
    val onDocumentsFirstFrame = graph.callbacks.onDocumentsFirstFrame
    // Built once per graph, like the two callbacks above: a lambda made inside the destination
    // would differ on every composition and break [DocumentsRouteNavigation] equality.
    val onDueDatesTile = startDueDatesTileAction(graph.callbacks)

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
                        currentEntry = navController.documentsCurrentEntry(backStackEntry),
                        importPdfEnabled = chrome.importPdfEnabled,
                        onHomeEmptyChanged = chrome.onHomeEmptyChanged,
                        onSearchOverlayChanged = rememberSearchOverlayReport(
                            selectionChromeOwnerId,
                            chrome.onSearchOverlayChanged
                        ),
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
                        onNavigateToReminders = onDueDatesTile,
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
            BeamScreenTheme(BeamScreen.DocumentList) {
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
                        currentEntry = navController.documentsCurrentEntry(backStackEntry),
                        importPdfEnabled = chrome.importPdfEnabled,
                        onHomeEmptyChanged = { chrome.onHomeEmptyChanged(false) },
                        // The nested list (a folder's documents or a filter) searches in place: the tabs stay.
                        onSearchOverlayChanged = NoSearchOverlay,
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
                        // No control on a filtered list opens Terminy.
                        onNavigateToReminders = noOp(),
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
            BeamScreenTheme(BeamScreen.Folders) {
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
                        currentEntry = navController.documentsCurrentEntry(backStackEntry),
                        importPdfEnabled = chrome.importPdfEnabled,
                        onHomeEmptyChanged = { chrome.onHomeEmptyChanged(false) },
                        onSearchOverlayChanged = rememberSearchOverlayReport(
                            selectionChromeOwnerId,
                            chrome.onSearchOverlayChanged
                        ),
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
                        // No control on Dokumenty opens Terminy; the tab does.
                        onNavigateToReminders = noOp(),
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
    }

    composable(
        route = Routes.DUE_DATES,
        enterTransition = { shellPageEnter(graph.reducedMotion()) },
        exitTransition = { listPageExit(graph.detailMotion()) },
        popEnterTransition = { listPagePopEnter(graph.detailMotion()) },
        popExitTransition = { shellPageExit(graph.reducedMotion()) }
    ) {
        val chrome = graph.chrome
        val documentsViewModel: DocumentsViewModel = sharedDocumentsViewModelOrLocal(navController)
        TopLevelDestination(chrome.shellPadding) {
            BeamScreenTheme(BeamScreen.Reminders) {
                DocumentRemindersRoute(
                    snackbarHostState = chrome.snackbarHostState,
                    hostSnackbar = false,
                    // Detail opened from Terminy carries no origin key: its Back pops to this tab.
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
                            Routes.documentList(DocumentListFilter.ALL, DocumentListOrigin.DueDates)
                        ) {
                            launchSingleTop = true
                        }
                    },
                    viewModel = documentsViewModel
                )
            }
        }
    }
}
