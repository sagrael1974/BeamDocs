package com.rafaelpaula.beamdocs.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailRoute
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailRouteArgs
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailRouteCallbacks
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailRouteNavigation
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfViewerRoute
import kotlinx.coroutines.delay

/**
 * The single-document surfaces: detail, which also hosts signing, and the
 * standalone viewer.
 */
internal fun NavGraphBuilder.documentWorkspaceDestinations(graph: AppNavGraphContext) {
    val navController = graph.navController
    val documentTransitionCoordinator = graph.documentTransitionCoordinator

    composable(
        route = Routes.DOCUMENT_DETAIL,
        arguments = listOf(
            navArgument("id") { type = NavType.LongType }
        ),
        enterTransition = { documentDetailEnter(graph.reducedMotion()) },
        popExitTransition = { documentDetailPopExit(graph.reducedMotion()) }
    ) { backStackEntry ->
        val id = backStackEntry.arguments?.getLong("id") ?: return@composable
        val routeEnteredAtMillis = remember(backStackEntry.id) { System.currentTimeMillis() }
        LaunchedEffect(backStackEntry.id) {
            documentTransitionCoordinator.beginDetailEntry()
            // Fallback ceiling only: normally onPdfFirstPageRendered completes
            // entry as soon as page zero is ready, so chrome never appears
            // before the content it belongs to. This just guards against a
            // render that errors out and never sends that signal.
            delay(DocumentDetailChromeFallbackMillis)
            documentTransitionCoordinator.completeDetailEntry()
        }
        // The transition ends when this content leaves composition: after the
        // exit animation for a pop, never for a cancelled Back gesture.
        DisposableEffect(backStackEntry.id) {
            documentTransitionCoordinator.onDetailContentComposed(backStackEntry.id)
            onDispose {
                documentTransitionCoordinator.onDetailContentDisposed(
                    entryId = backStackEntry.id,
                    // `currentBackStack` is restricted to the navigation library group.
                    // The public lookup returns the topmost Detail entry, or throws when
                    // none is left; a different Detail on top only happens while Detail
                    // is still current, which the coordinator ignores anyway.
                    entryPopped = runCatching {
                        navController.getBackStackEntry(Routes.DOCUMENT_DETAIL).id != backStackEntry.id
                    }.getOrDefault(true),
                    detailStillCurrent =
                        navController.currentDestination?.route == Routes.DOCUMENT_DETAIL
                )
            }
        }
        DocumentDetailRoute(
            reminderNotificationHost = rememberReminderNotificationHost(
                graph.callbacks.onTrustedExternalActivityStarted
            ),
            snackbarHostState = graph.chrome.snackbarHostState,
            args = DocumentDetailRouteArgs(
                documentId = id,
                // Detail's chrome stays visible for the whole slide in and out.
                navigationOwnsCollapsedBack = navController.previousBackStackEntry != null,
                openReminderSheet = documentTransitionCoordinator.shouldOpenReminderSheet(id),
                startSigning = documentTransitionCoordinator.shouldStartSigning(id),
                thumbnailHandoff = documentTransitionCoordinator.thumbnailHandoffFor(id),
                routeTelemetryKey = backStackEntry.id,
                routeEnteredAtMillis = routeEnteredAtMillis
            ),
            navigation = DocumentDetailRouteNavigation(
                onNavigateBack = {
                    navigateBackFromDocumentDetail(
                        navController = navController,
                        documentTransitionCoordinator = documentTransitionCoordinator,
                        documentId = id
                    )
                },
                onNavigateToPaywall = { source ->
                    navController.navigate(Routes.paywall(source)) {
                        launchSingleTop = true
                    }
                },
                onNavigateToDocuments = {
                    navController.navigate(Routes.DOCUMENTS) {
                        popUpTo(Routes.DOCUMENTS) { inclusive = false }
                        launchSingleTop = true
                    }
                },
                onSignedCopySaved = { signedId ->
                    // Confirmation is shown on the destination, not on the (torn-down)
                    // signing surface — carry it across the navigation as a one-shot.
                    documentTransitionCoordinator.requestSignedCopyToast(signedId)
                    // Swap the viewer to the freshly signed copy.
                    beginDocumentDetailFadeNavigation(
                        navController = navController,
                        documentTransitionCoordinator = documentTransitionCoordinator,
                        documentId = signedId,
                        popUpToDocuments = true
                    )
                }
            ),
            callbacks = DocumentDetailRouteCallbacks(
                onPdfFirstPageRendered = { documentId ->
                    documentTransitionCoordinator.releaseThumbnailHandoff(documentId)
                    documentTransitionCoordinator.completeDetailEntry()
                },
                onOpenReminderSheetConsumed = { documentId ->
                    documentTransitionCoordinator.consumeReminderSheetRequest(documentId)
                },
                onStartSigningConsumed = { documentId ->
                    documentTransitionCoordinator.consumeSigningRequest(documentId)
                }
            )
        )
    }

    // Reserved route, currently unreachable from the UI - see DOCUMENT_OPEN_PERFORMANCE_PLAN §10.1.
    composable(
        route = Routes.PDF_VIEWER,
        arguments = listOf(navArgument("id") { type = NavType.LongType }),
        popExitTransition = { ExitTransition.None },
        popEnterTransition = { EnterTransition.None }
    ) { backStackEntry ->
        val id = backStackEntry.arguments?.getLong("id") ?: return@composable
        PdfViewerRoute(
            documentId = id,
            onNavigateBack = { navController.popBackStack() },
            platform = rememberPdfViewerRoutePlatform()
        )
    }
}
