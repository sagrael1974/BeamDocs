package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut

/**
 * The one crossfade for a page change: a tab switch, a drill-down into a document list and
 * back, and a list page replacing another inside one screen (`docs/codex/LIST_ENTRY_MOTION_PLAN.md`,
 * L3). The incoming page fades in over [BeamMotion.durationScreenTransition] while the outgoing one
 * leaves faster, so both are never half-visible for long. Reduced motion makes it instant.
 *
 * Detail's horizontal pair is a separate motion and does not use this.
 */
object BeamPageTransition {
    fun enter(reducedMotion: Boolean): EnterTransition =
        if (reducedMotion) {
            EnterTransition.None
        } else {
            fadeIn(tween(durationMillis = BeamMotion.durationScreenTransition, easing = BeamMotion.easingStandard))
        }

    fun exit(reducedMotion: Boolean): ExitTransition =
        if (reducedMotion) {
            ExitTransition.None
        } else {
            fadeOut(tween(durationMillis = BeamMotion.durationFadeOut, easing = BeamMotion.easingStandard))
        }
}
