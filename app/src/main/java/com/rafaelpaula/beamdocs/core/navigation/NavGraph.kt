package com.rafaelpaula.beamdocs.core.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailRoute
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsRoute
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanReviewRoute
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentRemindersRoute
import com.rafaelpaula.beamdocs.paywall.PaywallSource
import com.rafaelpaula.beamdocs.settings.ui.SettingsPrivacyRoute
import com.rafaelpaula.beamdocs.settings.ui.SettingsRoute
import com.rafaelpaula.beamdocs.settings.ui.BackupSettingsRoute
import com.rafaelpaula.beamdocs.settings.ui.SignatureSettingsRoute
import com.rafaelpaula.beamdocs.paywall.ui.PaywallRoute
import com.rafaelpaula.beamdocs.signatures.ui.SignDocumentRoute

@Composable
fun NavGraph() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Routes.DOCUMENTS
    ) {
        composable(Routes.DOCUMENTS) {
            DocumentsRoute(
                onNavigateToDetail = { id ->
                    navController.navigate(Routes.documentDetail(id)) {
                        launchSingleTop = true
                    }
                },
                onNavigateToReminders = {
                    navController.navigate(Routes.DOCUMENT_REMINDERS) {
                        launchSingleTop = true
                    }
                },
                onNavigateToPostScanReview = { id ->
                    navController.navigate(Routes.postScanReview(id)) {
                        popUpTo(Routes.DOCUMENTS) { inclusive = false }
                        launchSingleTop = true
                    }
                },
                onNavigateToSettings = {
                    navController.navigate(Routes.SETTINGS) {
                        launchSingleTop = true
                    }
                },
                onNavigateToPaywall = { source ->
                    navController.navigate(Routes.paywall(source)) {
                        popUpTo(Routes.DOCUMENTS) { inclusive = false }
                        launchSingleTop = true
                    }
                },
                onNavigateToSignDocument = { id ->
                    navController.navigate(Routes.signDocument(id)) {
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(Routes.DOCUMENT_REMINDERS) {
            DocumentRemindersRoute(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToDetail = { id ->
                    navController.navigate(Routes.documentDetail(id)) {
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(
            route = Routes.DOCUMENT_DETAIL,
            arguments = listOf(
                navArgument("id") { type = NavType.LongType },
                navArgument("review") {
                    type = NavType.BoolType
                    defaultValue = false
                }
            )
        ) { backStackEntry ->
            val id = backStackEntry.arguments?.getLong("id") ?: return@composable
            val isReviewMode = backStackEntry.arguments?.getBoolean("review") ?: false
            DocumentDetailRoute(
                documentId = id,
                isReviewMode = isReviewMode,
                onNavigateBack = { navController.popBackStack() },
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
                        popUpTo(Routes.DOCUMENTS) { inclusive = true }
                        launchSingleTop = true
                    }
                }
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
                    navController.navigate(Routes.documentDetail(signedId)) {
                        popUpTo(Routes.DOCUMENTS) { inclusive = false }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(
            route = Routes.POST_SCAN_REVIEW,
            arguments = listOf(navArgument("id") { type = NavType.LongType })
        ) { backStackEntry ->
            val id = backStackEntry.arguments?.getLong("id") ?: return@composable
            PostScanReviewRoute(
                documentId = id,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToDocuments = {
                    navController.navigate(Routes.DOCUMENTS) {
                        popUpTo(Routes.DOCUMENTS) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onNavigateToPaywall = { source ->
                    navController.navigate(Routes.paywall(source)) {
                        popUpTo(Routes.DOCUMENTS) { inclusive = false }
                        launchSingleTop = true
                    }
                },
                onNavigateToSignDocument = { documentId ->
                    navController.navigate(Routes.signDocument(documentId)) {
                        popUpTo(Routes.DOCUMENTS) { inclusive = false }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(Routes.SETTINGS) {
            SettingsRoute(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToPrivacy = {
                    navController.navigate(Routes.SETTINGS_PRIVACY) {
                        launchSingleTop = true
                    }
                },
                onNavigateToBackup = {
                    navController.navigate(Routes.SETTINGS_BACKUP) {
                        launchSingleTop = true
                    }
                },
                onNavigateToSignature = {
                    navController.navigate(Routes.SETTINGS_SIGNATURE) {
                        launchSingleTop = true
                    }
                },
                onNavigateToPaywall = { source ->
                    navController.navigate(Routes.paywall(source))
                }
            )
        }

        composable(Routes.SETTINGS_BACKUP) {
            BackupSettingsRoute(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Routes.SETTINGS_SIGNATURE) {
            SignatureSettingsRoute(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToPaywall = { source ->
                    navController.navigate(Routes.paywall(source)) {
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(Routes.SETTINGS_PRIVACY) {
            SettingsPrivacyRoute(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Routes.PAYWALL,
            arguments = listOf(navArgument("source") { defaultValue = PaywallSource.UNKNOWN })
        ) { backStackEntry ->
            val source = backStackEntry.arguments?.getString("source") ?: PaywallSource.UNKNOWN
            PaywallRoute(
                source = source,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
