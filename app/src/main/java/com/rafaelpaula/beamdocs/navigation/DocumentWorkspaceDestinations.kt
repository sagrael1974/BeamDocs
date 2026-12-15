package com.rafaelpaula.beamdocs.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailRoute
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailRouteArgs
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailRouteCallbacks
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailRouteNavigation
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfViewerRoute
import kotlin.time.TimeSource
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
        enterTransition = { documentDetailEnter(graph.detailMotion()) },
        popExitTransition = { documentDetailPopExit(graph.detailMotion()) }
    ) { backStackEntry ->
        val id = backStackEntry.arguments?.getLong("id") ?: return@composable
        val routeEnteredAt = remember(backStackEntry.id) { TimeSource.Monotonic.markNow() }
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
                reportDetailContentDisposed(navController, documentTransitionCoordinator, backStackEntry.id)
            }
        }
        // Composed before Detail's own Back owners, so signing, the OCR panel and sheets still
        // take Back first; only the leftover Back to the list is held until release.
        val previousRoute = remember(backStackEntry.id) {
            navController.previousBackStackEntry?.destination?.route
        }
        DocumentDetailListBackHandler(previousRoute = previousRoute) {
            navigateBackFromDocumentDetail(
                navController = navController,
                documentTransitionCoordinator = documentTransitionCoordinator,
                documentId = id,
                detailEntryId = backStackEntry.id
            )
        }
        // Detail renders Redesign B (`podglad-b-screen`); everything it hosts, the Fill-and-sign editor
        // included, inherits it. `BeamScreenThemeCallSiteTest` holds this as Detail's one wrapper.
        BeamScreenTheme(BeamScreen.Detail) {
            DocumentDetailRoute(
                reminderNotificationHost = rememberReminderNotificationHost(
                    graph.callbacks.onTrustedExternalActivityStarted
                ),
                snackbarHostState = graph.chrome.snackbarHostState,
                args = DocumentDetailRouteArgs(
                    documentId = id,
                    // Detail's chrome stays visible for the whole motion in and out.
                    navigationOwnsCollapsedBack = navController.previousBackStackEntry != null,
                    openReminderSheet = documentTransitionCoordinator.shouldOpenReminderSheet(id),
                    startSigning = documentTransitionCoordinator.shouldStartSigning(id),
                    thumbnailHandoff = documentTransitionCoordinator.thumbnailHandoffFor(id),
                    routeTelemetryKey = backStackEntry.id,
                    routeEnteredAt = routeEnteredAt,
                    // A popped or covered Detail stays composed while it slides out, but takes no input.
                    takesInput = navController.rememberEntryTakesInput(backStackEntry)
                ),
                navigation = DocumentDetailRouteNavigation(
                    onNavigateBack = {
                        navigateBackFromDocumentDetail(
                            navController = navController,
                            documentTransitionCoordinator = documentTransitionCoordinator,
                            documentId = id,
                            detailEntryId = backStackEntry.id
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

/** Tells the coordinator that the content of Detail entry [entryId] left composition. */
internal fun reportDetailContentDisposed(
    navController: NavHostController,
    documentTransitionCoordinator: DocumentTransitionCoordinator,
    entryId: String
) {
    documentTransitionCoordinator.onDetailContentDisposed(
        entryId = entryId,
        // `currentBackStack` is restricted to the navigation library group.
        // The public lookup returns the topmost Detail entry, or throws when
        // none is left; a different Detail on top only happens while Detail
        // is still current, which the coordinator ignores anyway.
        entryPopped = runCatching {
            navController.getBackStackEntry(Routes.DOCUMENT_DETAIL).id != entryId
        }.getOrDefault(true),
        detailStillCurrent = navController.currentDestination?.route == Routes.DOCUMENT_DETAIL
    )
}

/**
 * Back from Detail to the list under it is not previewed (2026-10-09): as in Luma,
 * the gesture changes nothing while the finger is down, and on release it runs the
 * same motion as Detail's Back button. A plain callback here takes the gesture
 * before the navigation host could drive its pop transition with the finger.
 */
@Composable
internal fun DocumentDetailListBackHandler(previousRoute: String?, onBack: () -> Unit) {
    BackHandler(enabled = detailBackCommitsOnRelease(previousRoute), onBack = onBack)
}

/** Only Back onto a list surface; every other way out of Detail keeps the host's own Back. */
internal fun detailBackCommitsOnRelease(previousRoute: String?): Boolean =
    previousRoute in DocumentDetailListRoutes
