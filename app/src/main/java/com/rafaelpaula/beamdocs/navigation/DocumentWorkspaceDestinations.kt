package com.rafaelpaula.beamdocs.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSharedElement
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSharedKey
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSharedTransitionContext
import com.rafaelpaula.beamdocs.documents.ui.contract.LocalDocumentSharedTransition
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailRoute
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailRouteArgs
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailRouteCallbacks
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailRouteNavigation
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfViewerRoute
import com.rafaelpaula.beamdocs.paywall.PaywallSource
import com.rafaelpaula.beamdocs.signatures.ui.SignDocumentRoute
import kotlinx.coroutines.delay

/**
 * The single-document surfaces: detail, the standalone viewer and signing.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
internal fun NavGraphBuilder.documentWorkspaceDestinations(
    graph: AppNavGraphContext,
    sharedTransitionScope: SharedTransitionScope
) {
    val navController = graph.navController
    val documentTransitionCoordinator = graph.documentTransitionCoordinator

    composable(
        route = Routes.DOCUMENT_DETAIL,
        arguments = listOf(
            navArgument("id") { type = NavType.LongType }
        ),
        enterTransition = { EnterTransition.None },
        popExitTransition = {
            if (documentTransitionCoordinator.reverseTransitionUsesSharedThumbnail) {
                ExitTransition.None
            } else {
                fadeOut(animationSpec = tween(DocumentDetailExitFadeMillis))
            }
        }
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
        val transitionContext = DocumentSharedTransitionContext(
            transitionScope = sharedTransitionScope,
            visibilityScope = this@composable,
            sourceKeyFor = { documentId ->
                documentTransitionCoordinator.originFor(documentId)?.sharedThumbnailKey
                    ?: DocumentSharedKey(documentId, backStackEntry.id, "detail-document-$documentId", DocumentSharedElement.Thumbnail)
            },
            activeKey = { documentTransitionCoordinator.activeSharedThumbnailKeyFor(id) }
        )
        CompositionLocalProvider(LocalDocumentSharedTransition provides transitionContext) {
        DocumentDetailRoute(
            reminderNotificationHost = rememberReminderNotificationHost(
                graph.callbacks.onTrustedExternalActivityStarted
            ),
            args = DocumentDetailRouteArgs(
                documentId = id,
                // Chrome is visible from the first frame: only the exit fade
                // (ExitingDetail) hides it. Waiting for a "ready" signal on
                // entry is what caused the top bar/action rail to visibly
                // lag behind the rest of the screen.
                detailChromeVisible =
                    documentTransitionCoordinator.chromeState != DocumentFlowChromeState.ExitingDetail,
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
                onNavigateToSignDocument = { documentId ->
                    navController.navigate(Routes.signDocument(documentId)) {
                        launchSingleTop = true
                    }
                },
                onNavigateToDocuments = {
                    navController.navigate(Routes.DOCUMENTS) {
                        popUpTo(Routes.DOCUMENTS) { inclusive = false }
                        launchSingleTop = true
                    }
                },
                onSignedCopySaved = { signedId, cameFromPostScan ->
                    // Confirmation is shown on the destination, not on the (torn-down)
                    // signing surface — carry it across the navigation as a one-shot.
                    documentTransitionCoordinator.requestSignedCopyToast(signedId)
                    if (cameFromPostScan) {
                        // Scan-to-sign: the work is done, land back on the documents list.
                        navController.navigate(Routes.DOCUMENTS) {
                            popUpTo(Routes.DOCUMENTS) { inclusive = false }
                            launchSingleTop = true
                        }
                    } else {
                        // In-detail signing: swap the viewer to the freshly signed copy.
                        beginDocumentDetailFadeNavigation(
                            navController = navController,
                            documentTransitionCoordinator = documentTransitionCoordinator,
                            documentId = signedId,
                            popUpToDocuments = true
                        )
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

    composable(
        route = Routes.SIGN_DOCUMENT,
        arguments = listOf(navArgument("id") { type = NavType.LongType })
    ) { backStackEntry ->
        val id = backStackEntry.arguments?.getLong("id") ?: return@composable
        SignDocumentRoute(
            documentId = id,
            onNavigateBack = { navController.popBackStack() },
            onNavigateToSignedDocument = { signedId ->
                beginDocumentDetailFadeNavigation(
                    navController = navController,
                    documentTransitionCoordinator = documentTransitionCoordinator,
                    documentId = signedId,
                    popUpToDocuments = true
                )
            },
            onNavigateToCapacityPaywall = {
                navController.navigate(Routes.paywall(PaywallSource.DOCUMENT_LIMIT)) {
                    launchSingleTop = true
                }
            }
        )
    }
}
