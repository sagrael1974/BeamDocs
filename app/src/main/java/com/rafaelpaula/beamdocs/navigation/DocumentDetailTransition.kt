package com.rafaelpaula.beamdocs.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.navigation.NavBackStackEntry
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion

/**
 * The one definition of how Detail opens over a document list and closes back
 * onto it (2026-10-08, supersedes the 2026-09-21 slide). The whole Detail
 * screen - background, page, top bar and bottom actions - fades in while it
 * settles from a slight zoom, and the list underneath fades out in place; the
 * shell's tabs and Scan fade with it through the shell layer motion. Back runs
 * the same crossfade in reverse. Nothing slides and the list never moves: the
 * shell keeps the bottom slot measured under Detail.
 *
 * Only this pair of routes crossfades. Every other transition into or out of
 * Detail keeps its previous motion, including a signed copy replacing the
 * document it was made from.
 */
internal val DocumentDetailCrossfadeSourceRoutes: Set<String> = setOf(
    Routes.DOCUMENTS,
    Routes.DOCUMENT_LIST,
    Routes.FOLDERS,
    Routes.FAVORITES,
    Routes.DOCUMENT_REMINDERS
)

/** How far Detail is zoomed when it starts to appear, and when it has faded away on Back. */
internal const val DocumentDetailCrossfadeScale = 1.04f

internal fun isDocumentDetailCrossfade(fromRoute: String?, toRoute: String?): Boolean =
    (fromRoute in DocumentDetailCrossfadeSourceRoutes && toRoute == Routes.DOCUMENT_DETAIL) ||
        (fromRoute == Routes.DOCUMENT_DETAIL && toRoute in DocumentDetailCrossfadeSourceRoutes)

/** Opening: both sides decelerate, so Detail is there early and the list is gone with it. */
private fun <T> openingSpec(): FiniteAnimationSpec<T> =
    tween(durationMillis = BeamMotion.durationScreenTransition, easing = BeamMotion.easingDecelerate)

/** Closing: both sides accelerate, so Detail holds briefly and the list arrives as it leaves. */
private fun <T> closingSpec(): FiniteAnimationSpec<T> =
    tween(durationMillis = BeamMotion.durationScreenTransition, easing = BeamMotion.easingAccelerate)

/** Detail's own enter: the crossfade from a list, otherwise the previous instant entry. */
internal fun documentDetailEnterFor(fromRoute: String?, toRoute: String?, reducedMotion: Boolean): EnterTransition =
    if (isDocumentDetailCrossfade(fromRoute, toRoute) && !reducedMotion) {
        fadeIn(openingSpec()) + scaleIn(openingSpec(), initialScale = DocumentDetailCrossfadeScale)
    } else {
        EnterTransition.None
    }

/** Detail's own pop exit: the crossfade back to a list, otherwise the previous short fade. */
internal fun documentDetailPopExitFor(fromRoute: String?, toRoute: String?, reducedMotion: Boolean): ExitTransition =
    when {
        isDocumentDetailCrossfade(fromRoute, toRoute) && reducedMotion -> ExitTransition.None
        isDocumentDetailCrossfade(fromRoute, toRoute) ->
            fadeOut(closingSpec()) + scaleOut(closingSpec(), targetScale = DocumentDetailCrossfadeScale)
        else -> fadeOut(animationSpec = tween(DocumentDetailExitFadeMillis))
    }

/**
 * The list side of the pair. `null` keeps the navigation host's default for every other
 * destination; reduced motion makes the list side instant as well.
 */
internal fun documentDetailSourceExitFor(fromRoute: String?, toRoute: String?, reducedMotion: Boolean): ExitTransition? =
    when {
        !isDocumentDetailCrossfade(fromRoute, toRoute) -> null
        reducedMotion -> ExitTransition.None
        else -> fadeOut(openingSpec())
    }

internal fun documentDetailSourcePopEnterFor(fromRoute: String?, toRoute: String?, reducedMotion: Boolean): EnterTransition? =
    when {
        !isDocumentDetailCrossfade(fromRoute, toRoute) -> null
        reducedMotion -> EnterTransition.None
        else -> fadeIn(closingSpec())
    }

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.documentDetailEnter(
    reducedMotion: Boolean
): EnterTransition = documentDetailEnterFor(fromRoute(), toRoute(), reducedMotion)

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.documentDetailPopExit(
    reducedMotion: Boolean
): ExitTransition = documentDetailPopExitFor(fromRoute(), toRoute(), reducedMotion)

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.documentDetailSourceExit(
    reducedMotion: Boolean
): ExitTransition? = documentDetailSourceExitFor(fromRoute(), toRoute(), reducedMotion)

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.documentDetailSourcePopEnter(
    reducedMotion: Boolean
): EnterTransition? = documentDetailSourcePopEnterFor(fromRoute(), toRoute(), reducedMotion)

private fun AnimatedContentTransitionScope<NavBackStackEntry>.fromRoute(): String? =
    initialState.destination.route

private fun AnimatedContentTransitionScope<NavBackStackEntry>.toRoute(): String? =
    targetState.destination.route
