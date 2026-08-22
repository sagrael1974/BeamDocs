package com.rafaelpaula.beamdocs.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailViewModel
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanReviewLifecycle
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanReviewNavigation
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanReviewRoute
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanReviewSessionRoute

/**
 * Post-scan review, both the saved-document and the pending-session form.
 */
internal fun NavGraphBuilder.postScanDestinations(graph: AppNavGraphContext) {
    val navController = graph.navController
    val documentTransitionCoordinator = graph.documentTransitionCoordinator
    val onPostScanReviewSessionHandoffPreviewReady =
        graph.postScanReview.onSessionHandoffPreviewReady
    val onPostScanReviewSessionFinalContentReady =
        graph.postScanReview.onSessionFinalContentReady
    val onPostScanReviewSessionReady = graph.postScanReview.onSessionReady
    val onPostScanReviewExitStarted = graph.postScanReview.onExitStarted
    val onPostScanReviewExitCancelled = graph.postScanReview.onExitCancelled
    val onPostScanReviewFinished = graph.postScanReview.onFinished
    val onTrustedExternalActivityStarted = graph.callbacks.onTrustedExternalActivityStarted

    composable(
        route = Routes.POST_SCAN_REVIEW,
        arguments = listOf(navArgument("id") { type = NavType.LongType }),
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { ExitTransition.None }
    ) { backStackEntry ->
        val id = backStackEntry.arguments?.getLong("id") ?: return@composable
        val postScanViewModel: DocumentDetailViewModel = hiltViewModel()
        PostScanReviewRoute(
            documentId = id,
            reminderNotificationHost =
                rememberReminderNotificationHost(onTrustedExternalActivityStarted),
            navigation = PostScanReviewNavigation(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToDocuments = {
                    navController.navigate(Routes.DOCUMENTS) {
                        popUpTo(Routes.DOCUMENTS) { inclusive = false }
                        launchSingleTop = true
                    }
                },
                onNavigateToPaywall = { source ->
                    navController.navigate(Routes.paywall(source)) {
                        popUpTo(Routes.DOCUMENTS) { inclusive = false }
                        launchSingleTop = true
                    }
                },
                // Post-scan "Sign now": the review already saved the document, so hand
                // off to Detail with signing armed rather than to the standalone signing
                // screen. Signing then happens on the same in-place surface as everywhere
                // else, and leaving it drops the user on the document, not on a dead end.
                onNavigateToSignDocument = { documentId ->
                    beginDocumentDetailFadeNavigation(
                        navController = navController,
                        documentTransitionCoordinator = documentTransitionCoordinator,
                        documentId = documentId,
                        startSigning = true,
                        popUpToDocuments = true
                    )
                }
            ),
            lifecycle = PostScanReviewLifecycle(
                onReady = {},
                onExitStarted = onPostScanReviewExitStarted,
                onExitCancelled = onPostScanReviewExitCancelled,
                onFinished = onPostScanReviewFinished
            ),
            controller = postScanViewModel
        )
    }

    composable(
        route = Routes.POST_SCAN_REVIEW_SESSION,
        arguments = listOf(navArgument("sessionId") { type = NavType.StringType }),
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { ExitTransition.None }
    ) { backStackEntry ->
        val sessionId = backStackEntry.arguments?.getString("sessionId") ?: return@composable
        val postScanViewModel: DocumentDetailViewModel = hiltViewModel()
        PostScanReviewSessionRoute(
            sessionId = sessionId,
            reminderNotificationHost =
                rememberReminderNotificationHost(onTrustedExternalActivityStarted),
            navigation = PostScanReviewNavigation(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToDocuments = {
                    navController.navigate(Routes.DOCUMENTS) {
                        popUpTo(Routes.DOCUMENTS) { inclusive = false }
                        launchSingleTop = true
                    }
                },
                onNavigateToPaywall = { source ->
                    navController.navigate(Routes.paywall(source)) {
                        popUpTo(Routes.DOCUMENTS) { inclusive = false }
                        launchSingleTop = true
                    }
                },
                // Same handoff as the non-session post-scan route above.
                onNavigateToSignDocument = { documentId ->
                    beginDocumentDetailFadeNavigation(
                        navController = navController,
                        documentTransitionCoordinator = documentTransitionCoordinator,
                        documentId = documentId,
                        startSigning = true,
                        popUpToDocuments = true
                    )
                }
            ),
            lifecycle = PostScanReviewLifecycle(
                onContentReady = {
                    onPostScanReviewSessionFinalContentReady(sessionId)
                },
                onReady = { onPostScanReviewSessionReady(sessionId) },
                onExitStarted = onPostScanReviewExitStarted,
                onExitCancelled = onPostScanReviewExitCancelled,
                onFinished = onPostScanReviewFinished
            ),
            onHandoffPreviewReady = { bitmap, pageCount ->
                onPostScanReviewSessionHandoffPreviewReady(sessionId, bitmap, pageCount)
            },
            reviewController = postScanViewModel
        )
    }
}
