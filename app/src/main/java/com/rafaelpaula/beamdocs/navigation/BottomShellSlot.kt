package com.rafaelpaula.beamdocs.navigation

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.zIndex
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.rememberBeamReducedMotionEnabled
import com.rafaelpaula.beamdocs.documents.ui.contract.BulkActionBar
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSelectionChrome

/**
 * The top-level shell owns the one stable bottom footprint shared by the four
 * tabs and document-selection actions. Both layers stay measured so entering
 * selection never changes the slot height or the content bounds it reports.
 *
 * Destinations end above this slot. It sits on the page background with one
 * hairline along its top, so the bottom frame speaks the same calm language as
 * the Start header (Rafael, 2026-09-24). Scan is not part of the slot: it
 * floats above the tabs as the shell Scaffold's action, see
 * [ShellScanFloatingAction]. The surface and the line are painted only while a
 * layer is on screen: a slot with no live layer (search, Detail sliding over,
 * App Lock) keeps its height, so nothing jumps, but shows no band.
 *
 * A layer that has faded out is measured but not placed: an unplaced layer
 * takes no pointer input or focus, so its disabled buttons can never win a
 * touch meant for the live layer.
 *
 * [snackbarAnchor] receives the slot height and how far the top of the highest
 * placed layer sits above the slot's bottom edge.
 */
@Composable
internal fun BottomShellSlot(
    selectedDestination: BottomDestination?,
    selectionChrome: DocumentSelectionChrome?,
    normalShellVisible: Boolean,
    enabled: Boolean,
    onDestinationClick: (String) -> Unit,
    snackbarAnchor: BottomShellSnackbarAnchor? = null,
    modifier: Modifier = Modifier
) {
    val selectionActive = selectionChrome != null && enabled
    val navigationActive = normalShellVisible && !selectionActive && enabled
    val reducedMotion = rememberBeamReducedMotionEnabled()
    val navigationLayer = shellLayerMotion(active = navigationActive, reducedMotion = reducedMotion)
    val selectionLayer = shellLayerMotion(active = selectionActive, reducedMotion = reducedMotion)
    val surfaceColor = MaterialTheme.colorScheme.background
    val lineColor = BeamColors.current.bottomNavBorder
    if (snackbarAnchor != null) {
        DisposableEffect(snackbarAnchor) {
            onDispose {
                snackbarAnchor.clearancePx = 0
                snackbarAnchor.slotHeightPx = 0
            }
        }
    }
    Layout(
        content = {
            BeamDocsBottomNavigation(
                selectedDestination = selectedDestination,
                onDestinationClick = onDestinationClick,
                enabled = navigationActive,
                modifier = Modifier.shellLayer(navigationLayer)
            )
            BulkActionBar(
                onMoveClick = selectionChrome?.onMove ?: {},
                onShareClick = selectionChrome?.onShare ?: {},
                onDeleteClick = selectionChrome?.onDelete ?: {},
                enabled = selectionActive,
                modifier = Modifier.shellLayer(selectionLayer)
            )
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag(BottomShellTag)
            // Before the inset padding, so the surface also fills the navigation-bar area.
            .drawBehind {
                val alpha = shellSurfaceAlpha(navigationLayer, selectionLayer)
                if (alpha > 0f) {
                    drawRect(color = surfaceColor, alpha = alpha)
                    val line = BeamUi.borderHairline.toPx()
                    drawLine(
                        color = lineColor,
                        start = Offset(0f, line / 2),
                        end = Offset(size.width, line / 2),
                        strokeWidth = line,
                        alpha = alpha
                    )
                }
            }
            .navigationBarsPadding()
            .then(modifier)
    ) { measurables, constraints ->
        val layerConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val navigation = measurables[0].measure(layerConstraints)
        val selection = measurables[1].measure(layerConstraints)
        val slot = IntSize(
            width = maxOf(constraints.minWidth, navigation.width, selection.width),
            height = maxOf(constraints.minHeight, navigation.height, selection.height)
        )
        layout(slot.width, slot.height) {
            // Read during placement, so a fade only re-places the layers and
            // never re-measures the slot.
            var highestTop = slot.height
            if (navigationLayer.placed) {
                val position = Alignment.BottomCenter.align(navigation.size, slot, layoutDirection)
                navigation.place(position)
                highestTop = minOf(highestTop, position.y)
            }
            if (selectionLayer.placed) {
                val position = Alignment.BottomCenter.align(selection.size, slot, layoutDirection)
                selection.place(position)
                highestTop = minOf(highestTop, position.y)
            }
            snackbarAnchor?.let { anchor ->
                val clearance = slot.height - highestTop
                if (anchor.clearancePx != clearance) anchor.clearancePx = clearance
                if (anchor.slotHeightPx != slot.height) anchor.slotHeightPx = slot.height
            }
        }
    }
}

internal const val BottomShellTag = "bottom_shell"

/**
 * What the shell's snackbar host has to clear above the navigation-bar inset: the slot layer on
 * screen ([clearancePx], 0 when none is) or, while Scan floats above the slot, the slot height
 * plus the Scan action ([scanActionPx], 0 when Scan is not shown).
 */
@Stable
internal class BottomShellSnackbarAnchor {
    var clearancePx by mutableIntStateOf(0)
    var slotHeightPx by mutableIntStateOf(0)
    var scanActionPx by mutableIntStateOf(0)
}

/**
 * Fully opaque while a layer is live, so a selection swap never lets the surface flicker; while
 * the last layer fades out the surface fades with it.
 */
private fun shellSurfaceAlpha(vararg layers: ShellLayerMotion): Float =
    if (layers.any { it.active }) 1f else layers.maxOf { it.alpha }

private val Placeable.size: IntSize
    get() = IntSize(width, height)

/** One shell layer's crossfade: the animated values and whether it is the live layer. */
private class ShellLayerMotion(
    val active: Boolean,
    val reducedMotion: Boolean,
    private val alphaState: State<Float>,
    private val shiftState: State<Float>
) {
    val alpha: Float get() = alphaState.value
    val shift: Float get() = shiftState.value

    /** The live layer, or one still fading out; a layer at zero alpha is left unplaced. */
    val placed: Boolean get() = active || alphaState.value > 0f
}

/**
 * Crossfades one bottom-shell layer. The layers stay measured, so the shift is
 * a draw-time translation and can never move the content above the slot.
 * Reduced motion keeps the swap instant instead of sliding it.
 */
@Composable
private fun shellLayerMotion(active: Boolean, reducedMotion: Boolean): ShellLayerMotion {
    val spec = if (reducedMotion) {
        snap<Float>()
    } else {
        tween(
            durationMillis = BeamMotion.durationSelectionSwap,
            easing = BeamMotion.easingStandard
        )
    }
    val layerAlpha = animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = spec,
        label = "bottomShellLayerAlpha"
    )
    val hiddenShiftPx = with(LocalDensity.current) { BeamUi.space8.toPx() }
    val layerShift = animateFloatAsState(
        targetValue = if (active) 0f else hiddenShiftPx,
        animationSpec = spec,
        label = "bottomShellLayerShift"
    )
    return ShellLayerMotion(
        active = active,
        reducedMotion = reducedMotion,
        alphaState = layerAlpha,
        shiftState = layerShift
    )
}

private fun Modifier.shellLayer(motion: ShellLayerMotion): Modifier =
    graphicsLayer {
        alpha = motion.alpha
        translationY = if (motion.reducedMotion) 0f else motion.shift
    }
        .zIndex(if (motion.active) 1f else 0f)
        .focusProperties { canFocus = motion.active }
        .semantics {
            if (!motion.active) hideFromAccessibility()
        }
