package com.rafaelpaula.beamdocs.core.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailRoute
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsRoute
import com.rafaelpaula.beamdocs.settings.ui.SettingsRoute
import com.rafaelpaula.beamdocs.paywall.ui.PaywallRoute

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
                    navController.navigate(Routes.documentDetail(id))
                },
                onNavigateToSettings = {
                    navController.navigate(Routes.SETTINGS)
                },
                onNavigateToPaywall = { source ->
                    navController.navigate(Routes.paywall(source))
                }
            )
        }

        composable(
            route = Routes.DOCUMENT_DETAIL,
            arguments = listOf(navArgument("id") { type = NavType.LongType })
        ) { backStackEntry ->
            val id = backStackEntry.arguments?.getLong("id") ?: return@composable
            DocumentDetailRoute(
                documentId = id,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Routes.SETTINGS) {
            SettingsRoute(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToPaywall = { source ->
                    navController.navigate(Routes.paywall(source))
                }
            )
        }

        composable(
            route = Routes.PAYWALL,
            arguments = listOf(navArgument("source") { defaultValue = "unknown" })
        ) { backStackEntry ->
            val source = backStackEntry.arguments?.getString("source") ?: "unknown"
            PaywallRoute(
                source = source,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
