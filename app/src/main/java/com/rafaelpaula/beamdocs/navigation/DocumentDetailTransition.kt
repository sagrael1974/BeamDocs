package com.rafaelpaula.beamdocs.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideIn
import androidx.compose.animation.slideOut
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.navigation.NavBackStackEntry
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * The one definition of how Detail opens over a document list and closes back
 * onto it (2026-10-09, supersedes the 2026-10-08 crossfade). Both screens move
 * along one horizontal axis while they fade: the list slips a little to the left
 * as Detail arrives a little from the right, and Back runs the same motion the
 * other way, the list returning from the left. The shell's tabs and Scan travel
 * with the list.
 *
 * Only this pair of routes uses it. Every other transition into or out of
 * Detail keeps its previous motion, including a signed copy replacing the
 * document it was made from.
 */
internal val DocumentDetailListRoutes: Set<String> = setOf(
    Routes.DOCUMENTS,
    Routes.DOCUMENT_LIST,
    Routes.FOLDERS,
    Routes.FAVORITES,
    Routes.DOCUMENT_REMINDERS
)

/** How far Detail travels in from the right, and the list out to the left. */
internal val DocumentDetailShift: Dp = BeamUi.space40

internal const val DocumentDetailTransitionMillis = 180

/**
 * Back is longer and starts slowly. Building the list again can hold the first frames of Back
 * for about 100 ms (measured on Start, 2026-10-09); a curve that starts fast is nearly over by
 * then and Back reads as a cut, while this one still has most of its motion left to show.
 */
internal const val DocumentDetailBackMillis = 220

/** What a Detail transition needs to know when it starts. */
internal data class DocumentDetailMotion(
    val reducedMotion: Boolean,
    val shiftPx: Int
) {
    companion object {
        fun of(reducedMotion: Boolean, density: Density): DocumentDetailMotion =
            DocumentDetailMotion(
                reducedMotion = reducedMotion,
                shiftPx = with(density) { DocumentDetailShift.roundToPx() }
            )
    }
}

/** A horizontal offset held as a value, so two transitions with the same shift compare equal. */
internal data class HorizontalShift(val px: Int) : (IntSize) -> IntOffset {
    override fun invoke(fullSize: IntSize): IntOffset = IntOffset(px, 0)
}

internal fun isDocumentDetailListTransition(fromRoute: String?, toRoute: String?): Boolean =
    (fromRoute in DocumentDetailListRoutes && toRoute == Routes.DOCUMENT_DETAIL) ||
        (fromRoute == Routes.DOCUMENT_DETAIL && toRoute in DocumentDetailListRoutes)

/** Opening: both sides share one curve, so the two screens move as one. */
internal fun <T> documentDetailOpeningSpec(): FiniteAnimationSpec<T> =
    tween(durationMillis = DocumentDetailTransitionMillis, easing = BeamMotion.easingStandard)

/** Back: both sides share one curve too, see [DocumentDetailBackMillis]. */
internal fun <T> documentDetailBackSpec(): FiniteAnimationSpec<T> =
    tween(durationMillis = DocumentDetailBackMillis, easing = BeamMotion.easingAccelerate)

/** Detail's own enter: in from the right over a list, otherwise the previous instant entry. */
internal fun documentDetailEnterFor(fromRoute: String?, toRoute: String?, motion: DocumentDetailMotion): EnterTransition =
    if (isDocumentDetailListTransition(fromRoute, toRoute) && !motion.reducedMotion) {
        fadeIn(documentDetailOpeningSpec()) + slideIn(documentDetailOpeningSpec(), HorizontalShift(motion.shiftPx))
    } else {
        EnterTransition.None
    }

/** Detail's own pop exit: out to the right over a list, otherwise the previous short fade. */
internal fun documentDetailPopExitFor(fromRoute: String?, toRoute: String?, motion: DocumentDetailMotion): ExitTransition =
    when {
        isDocumentDetailListTransition(fromRoute, toRoute) && motion.reducedMotion -> ExitTransition.None
        isDocumentDetailListTransition(fromRoute, toRoute) ->
            fadeOut(documentDetailBackSpec()) + slideOut(documentDetailBackSpec(), HorizontalShift(motion.shiftPx))
        else -> fadeOut(animationSpec = tween(DocumentDetailExitFadeMillis))
    }

/**
 * The list side of the pair. `null` keeps the navigation host's default for every other
 * destination; reduced motion makes the list side instant as well.
 */
internal fun documentDetailSourceExitFor(fromRoute: String?, toRoute: String?, motion: DocumentDetailMotion): ExitTransition? =
    when {
        !isDocumentDetailListTransition(fromRoute, toRoute) -> null
        motion.reducedMotion -> ExitTransition.None
        else -> motion.listSideExit()
    }

internal fun documentDetailSourcePopEnterFor(fromRoute: String?, toRoute: String?, motion: DocumentDetailMotion): EnterTransition? =
    when {
        !isDocumentDetailListTransition(fromRoute, toRoute) -> null
        motion.reducedMotion -> EnterTransition.None
        else -> motion.listSideEnter()
    }

/** The list side, also for the shell chrome that travels with it: out to the left, back from it. */
internal fun DocumentDetailMotion.listSideExit(): ExitTransition =
    fadeOut(documentDetailOpeningSpec()) + slideOut(documentDetailOpeningSpec(), HorizontalShift(-shiftPx))

internal fun DocumentDetailMotion.listSideEnter(): EnterTransition =
    fadeIn(documentDetailBackSpec()) + slideIn(documentDetailBackSpec(), HorizontalShift(-shiftPx))

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.documentDetailEnter(
    motion: DocumentDetailMotion
): EnterTransition = documentDetailEnterFor(fromRoute(), toRoute(), motion)

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.documentDetailPopExit(
    motion: DocumentDetailMotion
): ExitTransition = documentDetailPopExitFor(fromRoute(), toRoute(), motion)

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.documentDetailSourceExit(
    motion: DocumentDetailMotion
): ExitTransition? = documentDetailSourceExitFor(fromRoute(), toRoute(), motion)

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.documentDetailSourcePopEnter(
    motion: DocumentDetailMotion
): EnterTransition? = documentDetailSourcePopEnterFor(fromRoute(), toRoute(), motion)

private fun AnimatedContentTransitionScope<NavBackStackEntry>.fromRoute(): String? =
    initialState.destination.route

private fun AnimatedContentTransitionScope<NavBackStackEntry>.toRoute(): String? =
    targetState.destination.route
