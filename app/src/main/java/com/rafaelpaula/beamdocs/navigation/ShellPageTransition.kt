package com.rafaelpaula.beamdocs.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.navigation.NavBackStackEntry
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.core.ui.theme.BeamPageTransition

/**
 * The routes that change page with [BeamPageTransition]: the four tabs and the two document lists
 * opened from them (`docs/codex/LIST_ENTRY_MOTION_PLAN.md`, L3). Any pair among them, either way,
 * is a tab switch or a drill-down and back; so is Settings to one of [SettingsSubpageRoutes] and
 * back. Every other pair keeps the navigation host's default, and Detail keeps its own pair
 * ([documentDetailSourceExit]).
 */
internal val ShellPageRoutes: Set<String> = setOf(
    Routes.DOCUMENTS,
    Routes.FOLDERS,
    Routes.FAVORITES,
    Routes.SETTINGS,
    Routes.DOCUMENT_LIST,
    Routes.DOCUMENT_REMINDERS
)

/**
 * Settings' own sub-screens. Only the drill-down from the Settings tab and back is a page change;
 * the paywall, reached from many places, keeps the navigation host's default.
 */
internal val SettingsSubpageRoutes: Set<String> = setOf(
    Routes.SETTINGS_PRIVACY,
    Routes.SETTINGS_BACKUP,
    Routes.SETTINGS_SIGNATURE
)

internal fun isShellPageTransition(fromRoute: String?, toRoute: String?): Boolean =
    (fromRoute in ShellPageRoutes && toRoute in ShellPageRoutes) ||
        (fromRoute == Routes.SETTINGS && toRoute in SettingsSubpageRoutes) ||
        (fromRoute in SettingsSubpageRoutes && toRoute == Routes.SETTINGS)

/** `null` keeps the navigation host's default for a pair outside [ShellPageRoutes]. */
internal fun shellPageEnterFor(fromRoute: String?, toRoute: String?, reducedMotion: Boolean): EnterTransition? =
    if (isShellPageTransition(fromRoute, toRoute)) BeamPageTransition.enter(reducedMotion) else null

internal fun shellPageExitFor(fromRoute: String?, toRoute: String?, reducedMotion: Boolean): ExitTransition? =
    if (isShellPageTransition(fromRoute, toRoute)) BeamPageTransition.exit(reducedMotion) else null

/** A list route's side towards Detail is Detail's pair; towards the other shell pages, the crossfade. */
internal fun listPageExitFor(fromRoute: String?, toRoute: String?, motion: DocumentDetailMotion): ExitTransition? =
    documentDetailSourceExitFor(fromRoute, toRoute, motion)
        ?: shellPageExitFor(fromRoute, toRoute, motion.reducedMotion)

internal fun listPagePopEnterFor(fromRoute: String?, toRoute: String?, motion: DocumentDetailMotion): EnterTransition? =
    documentDetailSourcePopEnterFor(fromRoute, toRoute, motion)
        ?: shellPageEnterFor(fromRoute, toRoute, motion.reducedMotion)

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.listPageExit(
    motion: DocumentDetailMotion
): ExitTransition? = listPageExitFor(initialState.destination.route, targetState.destination.route, motion)

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.listPagePopEnter(
    motion: DocumentDetailMotion
): EnterTransition? = listPagePopEnterFor(initialState.destination.route, targetState.destination.route, motion)

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.shellPageEnter(
    reducedMotion: Boolean
): EnterTransition? = shellPageEnterFor(initialState.destination.route, targetState.destination.route, reducedMotion)

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.shellPageExit(
    reducedMotion: Boolean
): ExitTransition? = shellPageExitFor(initialState.destination.route, targetState.destination.route, reducedMotion)
