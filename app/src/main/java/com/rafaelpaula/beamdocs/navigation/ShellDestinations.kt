package com.rafaelpaula.beamdocs.navigation

import androidx.activity.compose.BackHandler
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.rafaelpaula.beamdocs.applock.rememberDeviceCredential
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.paywall.PaywallSource
import com.rafaelpaula.beamdocs.paywall.ui.PaywallRoute
import com.rafaelpaula.beamdocs.settings.ui.BackupSettingsRoute
import com.rafaelpaula.beamdocs.settings.ui.SettingsPrivacyRoute
import com.rafaelpaula.beamdocs.settings.ui.SettingsRoute
import com.rafaelpaula.beamdocs.settings.ui.SettingsRouteChrome
import com.rafaelpaula.beamdocs.settings.ui.SignatureSettingsRoute
import com.rafaelpaula.beamdocs.settings.ui.WelcomeValueMode
import com.rafaelpaula.beamdocs.settings.ui.WelcomeValueRoute
import com.rafaelpaula.beamdocs.signatures.ui.DrawSignatureConfirm
import com.rafaelpaula.beamdocs.signatures.ui.DrawSignatureDialog

/**
 * Destinations that belong to the shell rather than to a document: the
 * first-run welcome, settings and its sub-screens, and the paywall.
 */
internal fun NavGraphBuilder.welcomeDestination(graph: AppNavGraphContext) {
    val navController = graph.navController
    val onWelcomeBack = graph.callbacks.onWelcomeBack

    composable(Routes.WELCOME_VALUE) {
        BackHandler(onBack = onWelcomeBack)
        WelcomeValueRoute(
            mode = WelcomeValueMode.FirstRun,
            onContinue = {
                navController.navigate(Routes.DOCUMENTS) {
                    popUpTo(Routes.WELCOME_VALUE) {
                        inclusive = true
                    }
                    launchSingleTop = true
                }
            },
            onClose = onWelcomeBack
        )
    }
}

internal fun NavGraphBuilder.settingsDestinations(graph: AppNavGraphContext) {
    val navController = graph.navController
    val onAppLockConfirmed = graph.callbacks.onAppLockConfirmed
    val onTrustedExternalActivityStarted = graph.callbacks.onTrustedExternalActivityStarted

    // A tab: switching to or from the other tabs, and into its own sub-screens and back, uses the
    // shared page crossfade ([SettingsSubpageRoutes]); the paywall keeps the navigation host's default.
    composable(
        route = Routes.SETTINGS,
        enterTransition = { shellPageEnter(graph.reducedMotion()) },
        exitTransition = { shellPageExit(graph.reducedMotion()) },
        popEnterTransition = { shellPageEnter(graph.reducedMotion()) },
        popExitTransition = { shellPageExit(graph.reducedMotion()) }
    ) {
        val chrome = graph.chrome
        TopLevelDestination(chrome.shellPadding) {
            SettingsTheme {
                SettingsRoute(
                    chrome = SettingsRouteChrome(snackbarHostState = chrome.snackbarHostState),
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
                    },
                    onAppLockConfirmed = onAppLockConfirmed,
                    platform = rememberSettingsPlatformHost(
                        onTrustedExternalActivityStarted = onTrustedExternalActivityStarted,
                        deviceCredential = rememberDeviceCredential()
                    ),
                )
            }
        }
    }

    composable(
        route = Routes.SETTINGS_BACKUP,
        enterTransition = { shellPageEnter(graph.reducedMotion()) },
        exitTransition = { shellPageExit(graph.reducedMotion()) },
        popEnterTransition = { shellPageEnter(graph.reducedMotion()) },
        popExitTransition = { shellPageExit(graph.reducedMotion()) }
    ) {
        SettingsTheme {
            BackupSettingsRoute(
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }

    composable(
        route = Routes.SETTINGS_SIGNATURE,
        enterTransition = { shellPageEnter(graph.reducedMotion()) },
        exitTransition = { shellPageExit(graph.reducedMotion()) },
        popEnterTransition = { shellPageEnter(graph.reducedMotion()) },
        popExitTransition = { shellPageExit(graph.reducedMotion()) }
    ) {
        SettingsTheme {
            SignatureSettingsRoute(
                onNavigateBack = { navController.popBackStack() },
                drawingSurface = { onDismiss, onConfirm ->
                    DrawSignatureDialog(
                        onDismiss = onDismiss,
                        onConfirm = onConfirm,
                        confirmAction = DrawSignatureConfirm.SaveSignature
                    )
                }
            )
        }
    }

    composable(
        route = Routes.SETTINGS_PRIVACY,
        enterTransition = { shellPageEnter(graph.reducedMotion()) },
        exitTransition = { shellPageExit(graph.reducedMotion()) },
        popEnterTransition = { shellPageEnter(graph.reducedMotion()) },
        popExitTransition = { shellPageExit(graph.reducedMotion()) }
    ) {
        SettingsTheme {
            SettingsPrivacyRoute(
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }

    composable(Routes.FREE_PRO_INFO) {
        WelcomeValueRoute(
            mode = WelcomeValueMode.Settings,
            onContinue = { navController.navigateUp() },
            onClose = { navController.navigateUp() }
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
