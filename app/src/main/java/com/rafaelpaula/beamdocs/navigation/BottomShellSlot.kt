package com.rafaelpaula.beamdocs.navigation

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.zIndex
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.rememberBeamReducedMotionEnabled
import com.rafaelpaula.beamdocs.documents.ui.contract.BulkActionBar
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSelectionChrome

/**
 * The top-level shell owns the one stable bottom footprint shared by navigation
 * and document-selection actions. Both layers stay measured so entering
 * selection never changes the slot height or the content bounds it reports.
 *
 * Content scrolls under this slot, so everything around the live controls must
 * stay transparent to touch. A layer that has faded out is therefore measured
 * but not placed: an unplaced layer takes no pointer input, where its disabled
 * buttons would otherwise still win the hit test and stop the list from
 * scrolling in the gaps beside Scan and above the tabs.
 */
@Composable
internal fun BottomShellSlot(
    selectedDestination: BottomDestination?,
    selectionChrome: DocumentSelectionChrome?,
    normalShellVisible: Boolean,
    gating: BottomNavGating,
    actions: BottomNavActions,
    importMenuDismissKey: Any? = Unit,
    modifier: Modifier = Modifier
) {
    val selectionActive = selectionChrome != null && gating.enabled
    val navigationActive = normalShellVisible && !selectionActive && gating.enabled
    val reducedMotion = rememberBeamReducedMotionEnabled()
    val navigationLayer = shellLayerMotion(active = navigationActive, reducedMotion = reducedMotion)
    val selectionLayer = shellLayerMotion(active = selectionActive, reducedMotion = reducedMotion)
    Layout(
        content = {
            BeamDocsBottomNavigation(
                selectedDestination = selectedDestination,
                actions = actions,
                gating = BottomNavGating(
                    enabled = navigationActive,
                    scanEnabled = navigationActive && gating.scanEnabled,
                    // Keep the same measured footprint under selection mode. The
                    // whole inactive layer has no touch or accessibility focus via
                    // shellLayer, while its Scan slot prevents list jumps.
                    showScanAction = gating.showScanAction
                ),
                importMenuDismissKey = importMenuDismissKey,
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
            .testTag("bottom_shell")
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
            if (navigationLayer.placed) navigation.place(Alignment.Center.align(navigation.size, slot, layoutDirection))
            if (selectionLayer.placed) selection.place(Alignment.Center.align(selection.size, slot, layoutDirection))
        }
    }
}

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
