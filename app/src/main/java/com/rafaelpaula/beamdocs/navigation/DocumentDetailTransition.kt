package com.rafaelpaula.beamdocs.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.unit.IntOffset
import androidx.navigation.NavBackStackEntry
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion

/**
 * The one definition of how Detail opens over a document list and closes back
 * onto it. The whole Detail screen - background, page, top bar and bottom
 * actions - slides in from the right edge and slides back out to it, while the
 * list underneath holds still: it neither fades nor moves.
 *
 * Only this pair of routes uses the slide. Every other transition into or out
 * of Detail keeps its previous motion, including a signed copy replacing the
 * document it was made from.
 */
internal val DocumentDetailSlideSourceRoutes: Set<String> = setOf(
    Routes.DOCUMENTS,
    Routes.DOCUMENT_LIST,
    Routes.FOLDERS,
    Routes.FAVORITES,
    Routes.DOCUMENT_REMINDERS
)

internal fun isDocumentDetailSlide(fromRoute: String?, toRoute: String?): Boolean =
    (fromRoute in DocumentDetailSlideSourceRoutes && toRoute == Routes.DOCUMENT_DETAIL) ||
        (fromRoute == Routes.DOCUMENT_DETAIL && toRoute in DocumentDetailSlideSourceRoutes)

private fun AnimatedContentTransitionScope<NavBackStackEntry>.slidesDocumentDetail(): Boolean =
    isDocumentDetailSlide(
        fromRoute = initialState.destination.route,
        toRoute = targetState.destination.route
    )

private fun documentDetailSlideSpec() = tween<IntOffset>(
    durationMillis = BeamMotion.durationScreenTransition,
    easing = BeamMotion.easingStandard
)

/** Detail's own enter: the slide from a list, otherwise the previous instant entry. */
internal fun AnimatedContentTransitionScope<NavBackStackEntry>.documentDetailEnter(
    reducedMotion: Boolean
): EnterTransition =
    if (slidesDocumentDetail() && !reducedMotion) {
        slideInHorizontally(animationSpec = documentDetailSlideSpec()) { fullWidth -> fullWidth }
    } else {
        EnterTransition.None
    }

/** Detail's own pop exit: the slide back to a list, otherwise the previous short fade. */
internal fun AnimatedContentTransitionScope<NavBackStackEntry>.documentDetailPopExit(
    reducedMotion: Boolean
): ExitTransition =
    when {
        slidesDocumentDetail() && reducedMotion -> ExitTransition.None
        slidesDocumentDetail() ->
            slideOutHorizontally(animationSpec = documentDetailSlideSpec()) { fullWidth -> fullWidth }
        else -> fadeOut(animationSpec = tween(DocumentDetailExitFadeMillis))
    }

/**
 * The list side of the pair. `null` keeps the navigation host's default for
 * every other destination, so only the list under Detail stops fading.
 */
internal fun AnimatedContentTransitionScope<NavBackStackEntry>.documentDetailSourceExit(): ExitTransition? =
    if (slidesDocumentDetail()) ExitTransition.None else null

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.documentDetailSourcePopEnter(): EnterTransition? =
    if (slidesDocumentDetail()) EnterTransition.None else null
