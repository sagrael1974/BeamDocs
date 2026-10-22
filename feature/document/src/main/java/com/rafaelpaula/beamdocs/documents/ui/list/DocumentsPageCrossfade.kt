package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import com.rafaelpaula.beamdocs.core.ui.theme.BeamPageTransition
import com.rafaelpaula.beamdocs.core.ui.theme.rememberBeamReducedMotionEnabled

/**
 * Which frame a page crossfade shows (`docs/codex/LIST_ENTRY_MOTION_PLAN.md`, Contract, "Emission
 * during a transition"). While a change of page key runs, from [current] to [target], a new frame
 * of the incoming page is held and [target] stays; it is applied once the change ends, as an
 * in-page change. A frame of any other page retargets at once. With no change running, [incoming]
 * is shown.
 */
internal fun <T, K> pageFrameToShow(incoming: T, target: T?, current: T?, keyOf: (T) -> K): T {
    if (target == null || current == null) return incoming
    val changeRunning = keyOf(current) != keyOf(target)
    return if (changeRunning && keyOf(incoming) == keyOf(target)) target else incoming
}

/** The crossfade's transition, read before the next frame is chosen; one instance per crossfade. */
private class PageCrossfadeHold<T> {
    var transition: Transition<T>? = null
}

/**
 * One crossfade per change of page key, with [BeamPageTransition]: a frame with the same key
 * updates the page in place, a new key fades the outgoing page out from its own last frame.
 * [holdIncoming] holds the incoming page's new frames until the fade ends ([pageFrameToShow]); a
 * page with a text field the user types into passes `false`. [instant] skips the fade, as under
 * reduced motion. The size jumps to the incoming page's at once, so nothing below it slides.
 */
@Composable
internal fun <T, K> DocumentsPageCrossfade(
    frame: T,
    keyOf: (T) -> K,
    label: String,
    holdIncoming: Boolean,
    instant: (T) -> Boolean,
    modifier: Modifier = Modifier,
    content: @Composable AnimatedContentScope.(T) -> Unit
) {
    val reducedMotion = rememberBeamReducedMotionEnabled()
    val hold = remember { PageCrossfadeHold<T>() }
    val previous = hold.transition
    val shown = if (holdIncoming && previous != null) {
        // The end of a change moves currentState, so reading it brings the held frame in then.
        // The target is this composable's own last choice; observing it would be a backwards write.
        val target = Snapshot.withoutReadObservation { previous.targetState }
        pageFrameToShow(frame, target = target, current = previous.currentState, keyOf = keyOf)
    } else {
        frame
    }
    val transition = updateTransition(targetState = shown, label = label)
    hold.transition = transition
    transition.AnimatedContent(
        modifier = modifier,
        contentKey = keyOf,
        transitionSpec = {
            val fade = if (reducedMotion || instant(targetState)) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                BeamPageTransition.enter(reducedMotion = false) togetherWith
                    BeamPageTransition.exit(reducedMotion = false)
            }
            fade using SizeTransform(clip = false) { _, _ -> snap() }
        },
        content = content
    )
}
