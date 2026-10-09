package com.rafaelpaula.beamdocs.navigation

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.zIndex
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * Fully opaque while a layer is live, so a selection swap never lets the surface flicker; while
 * the last layer fades out the surface fades with it. A layer travelling with the list under
 * Detail brings the surface with it both ways: snapping it opaque as the tabs start back would
 * cover Detail's own actions before anything moved.
 */
internal fun shellSurfaceAlpha(vararg layers: ShellLayerMotion): Float =
    if (layers.any { it.active && !it.followsList }) 1f else layers.maxOf { it.alpha }

internal val Placeable.size: IntSize
    get() = IntSize(width, height)

/**
 * One shell layer's crossfade: the animated values and whether it is the live layer. The bottom
 * slot and the navigation rail swap the same two layers - the tabs, and the selection actions -
 * and both keep them measured, so a swap never changes their size; a faded-out layer is left
 * unplaced, so it takes no touch.
 */
internal class ShellLayerMotion(
    val active: Boolean,
    val reducedMotion: Boolean,
    private val alphaState: State<Float>,
    private val shiftState: State<Float>,
    /** Moving with the list under Detail: the shift is to the left, whatever the layer's axis. */
    val followsList: Boolean = false
) {
    val alpha: Float get() = alphaState.value
    val shift: Float get() = shiftState.value

    /** The live layer, or one still fading out; a layer at zero alpha is left unplaced. */
    val placed: Boolean get() = active || alphaState.value > 0f
}

/** The direction a hidden layer slides: down out of the bottom slot, sideways out of the rail. */
internal enum class ShellLayerAxis {
    Vertical,
    Horizontal
}

/**
 * Crossfades one shell layer. The layers stay measured, so the shift is
 * a draw-time translation and can never move the content beside the shell.
 * Reduced motion keeps the swap instant instead of sliding it.
 *
 * With [followsDetail] the layer leaves and returns with the list under Detail:
 * the same curve, and the same distance to the left, so the tabs read as part
 * of the list rather than as a bar of their own.
 */
@Composable
internal fun shellLayerMotion(
    active: Boolean,
    reducedMotion: Boolean,
    followsDetail: DocumentDetailMotion? = null
): ShellLayerMotion {
    val spec = when {
        reducedMotion -> snap<Float>()
        // Returning is Back, leaving is opening: the same curves as the list it travels with.
        followsDetail != null && active -> documentDetailBackSpec()
        followsDetail != null -> documentDetailOpeningSpec()
        else -> tween(
            durationMillis = BeamMotion.durationSelectionSwap,
            easing = BeamMotion.easingStandard
        )
    }
    val layerAlpha = animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = spec,
        label = "bottomShellLayerAlpha"
    )
    val hiddenShiftPx = followsDetail?.shiftPx?.toFloat()
        ?: with(LocalDensity.current) { BeamUi.space8.toPx() }
    val layerShift = animateFloatAsState(
        targetValue = if (active) 0f else hiddenShiftPx,
        animationSpec = spec,
        label = "bottomShellLayerShift"
    )
    return ShellLayerMotion(
        active = active,
        reducedMotion = reducedMotion,
        alphaState = layerAlpha,
        shiftState = layerShift,
        followsList = followsDetail != null
    )
}

internal fun Modifier.shellLayer(motion: ShellLayerMotion, axis: ShellLayerAxis): Modifier =
    graphicsLayer {
        alpha = motion.alpha
        val shift = if (motion.reducedMotion) 0f else motion.shift
        when {
            motion.followsList || axis == ShellLayerAxis.Horizontal -> translationX = -shift
            else -> translationY = shift
        }
    }
        .zIndex(if (motion.active) 1f else 0f)
        .focusProperties { canFocus = motion.active }
        .semantics {
            if (!motion.active) hideFromAccessibility()
        }

/**
 * Shell chrome drawn ahead of taking touch - the tabs and Scan returning over a leaving Detail -
 * looks live but takes no pointer input and is not offered to accessibility. Disabling it instead
 * would draw it in its disabled look and then switch.
 */
internal fun Modifier.takesNoInputUnless(touchable: Boolean): Modifier =
    if (touchable) {
        this
    } else {
        pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                }
            }
        }.clearAndSetSemantics { }
    }
