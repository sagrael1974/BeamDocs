package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntSize
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.rememberBeamReducedMotionEnabled
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.collectLatest

/**
 * The ceiling the preview is measured with, which trails the one the form leaves
 * it. Both live in the layout phase: measuring writes [target] and reads
 * [shown], and the animation only moves [shown], so each frame is a relayout of
 * the preview — never a recomposition of the form, a reopened document or a new
 * render. The pages are bitmaps already rendered at a fixed width; a shorter tray
 * only draws them smaller.
 */
@Stable
internal class PostScanPreviewHeight {
    var target by mutableIntStateOf(0)
        private set
    private var shown by mutableFloatStateOf(0f)

    /** Plain on purpose: it only ever changes inside a measure pass. */
    private var window: IntSize? = null

    /**
     * Called from measure with the ceiling [postScanPreviewHeightLimit] gives
     * now; returns the one to measure with.
     */
    fun limitFor(targetPx: Int, window: IntSize): Int {
        val isNewWindow = window != this.window
        if (postScanPreviewResize(isNewWindow, isHeld = false, isReducedMotion = false) ==
            PostScanPreviewResize.Snap
        ) {
            this.window = window
            shown = targetPx.toFloat()
        }
        target = targetPx
        return shown.roundToInt()
    }

    fun snapTo(targetPx: Int) {
        shown = targetPx.toFloat()
    }

    suspend fun animateTo(targetPx: Int) {
        val startWindow = window
        animate(
            initialValue = shown,
            targetValue = targetPx.toFloat(),
            animationSpec = tween(
                durationMillis = POST_SCAN_PREVIEW_RESIZE_MILLIS,
                easing = BeamMotion.easingStandard
            )
        ) { value, _ ->
            // A window that changed mid-flight has been laid out afresh; a frame
            // from the old one would undo that.
            if (window == startWindow) shown = value
        }
    }
}

/**
 * [isHeld] is read inside a snapshot flow, so it must read snapshot state: when
 * it lets go, the latest [PostScanPreviewHeight.target] is applied — only that
 * one — and a hold that begins mid-flight stops the preview where it is.
 */
@Composable
internal fun rememberPostScanPreviewHeight(isHeld: () -> Boolean): PostScanPreviewHeight {
    val height = remember { PostScanPreviewHeight() }
    val isReducedMotion by rememberUpdatedState(rememberBeamReducedMotionEnabled())
    LaunchedEffect(height) {
        snapshotFlow { height.target to isHeld() }
            .collectLatest { (target, held) ->
                when (postScanPreviewResize(isNewWindow = false, held, isReducedMotion)) {
                    PostScanPreviewResize.Defer -> Unit
                    PostScanPreviewResize.Snap -> height.snapTo(target)
                    PostScanPreviewResize.Animate -> height.animateTo(target)
                }
            }
    }
    return height
}

/**
 * Reports whether a finger is on the preview, without taking the gesture: it
 * listens on the initial pass and consumes nothing, so paging and zoom stay the
 * viewer's. [onTouchingChanged] is captured once, so it should write state
 * rather than close over values.
 */
internal fun Modifier.observePreviewTouch(onTouchingChanged: (Boolean) -> Unit): Modifier =
    pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            onTouchingChanged(true)
            try {
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                } while (event.changes.any { it.pressed })
            } finally {
                onTouchingChanged(false)
            }
        }
    }
