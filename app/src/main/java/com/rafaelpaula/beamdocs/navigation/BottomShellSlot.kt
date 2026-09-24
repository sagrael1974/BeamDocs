package com.rafaelpaula.beamdocs.navigation

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
 * The top-level shell owns the one stable bottom footprint shared by navigation
 * and document-selection actions. Both layers stay measured so entering
 * selection never changes the slot height or the content bounds it reports.
 *
 * Destinations end above this whole slot, Scan row included, so Scan never
 * covers a card. The opaque full-width surface is only the navigation band:
 * from just above the tabs down through the navigation-bar inset, with Scan
 * standing on the page background above it (Rafael, 2026-09-24). It is painted
 * only while a layer is on screen: a slot with no live layer (search, Detail
 * sliding over, App Lock) keeps its height, so nothing jumps, but shows no
 * band. Both layers sit on the slot's bottom, so the selection bar rests on
 * the band too.
 *
 * A layer that has faded out is measured but not placed: an unplaced layer
 * takes no pointer input or focus, so its disabled buttons can never win a
 * touch meant for the live layer.
 *
 * [snackbarAnchor] receives how far the top of the highest placed layer sits
 * above the slot's bottom edge, which the shell's snackbar host clears.
 */
@Composable
internal fun BottomShellSlot(
    selectedDestination: BottomDestination?,
    selectionChrome: DocumentSelectionChrome?,
    normalShellVisible: Boolean,
    gating: BottomNavGating,
    actions: BottomNavActions,
    importMenuDismissKey: Any? = Unit,
    snackbarAnchor: BottomShellSnackbarAnchor? = null,
    modifier: Modifier = Modifier
) {
    val selectionActive = selectionChrome != null && gating.enabled
    val navigationActive = normalShellVisible && !selectionActive && gating.enabled
    val reducedMotion = rememberBeamReducedMotionEnabled()
    val navigationLayer = shellLayerMotion(active = navigationActive, reducedMotion = reducedMotion)
    val selectionLayer = shellLayerMotion(active = selectionActive, reducedMotion = reducedMotion)
    val surfaceColor = BeamColors.current.surface
    val navigationBarPx = WindowInsets.navigationBars.getBottom(LocalDensity.current)
    // The tabs keep their height while their layer is unplaced, so the last measured value holds.
    var tabsHeightPx by remember { mutableIntStateOf(0) }
    if (snackbarAnchor != null) {
        DisposableEffect(snackbarAnchor) { onDispose { snackbarAnchor.clearancePx = 0 } }
    }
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
                onTabsHeightChanged = { tabsHeightPx = it },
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
                    val bandTop = navigationBandTop(
                        slotHeight = size.height,
                        navigationBarPx = navigationBarPx.toFloat(),
                        tabsHeightPx = tabsHeightPx.toFloat(),
                        edgesPx = (NavigationBandAboveTabs + NavigationBandBelowTabs).toPx()
                    )
                    drawRect(
                        color = surfaceColor,
                        topLeft = Offset(0f, bandTop),
                        size = Size(size.width, size.height - bandTop),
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
            }
        }
    }
}

internal const val BottomShellTag = "bottom_shell"

/** Band above the tabs; together with the tabs' own padding it frames the selection indicator. */
private val NavigationBandAboveTabs = BeamUi.space8

/** The navigation layer's bottom padding under the tabs, which the band also covers. */
internal val NavigationBandBelowTabs = BeamUi.space4

/**
 * Top of the opaque navigation band in slot pixels: the tabs, their frame and the navigation-bar
 * inset. Before the tabs are first measured the whole slot is the band.
 */
internal fun navigationBandTop(
    slotHeight: Float,
    navigationBarPx: Float,
    tabsHeightPx: Float,
    edgesPx: Float
): Float =
    if (tabsHeightPx <= 0f) 0f
    else (slotHeight - navigationBarPx - tabsHeightPx - edgesPx).coerceAtLeast(0f)

/**
 * What the shell's snackbar host has to clear above the navigation-bar inset: the distance from
 * the slot's bottom to the top of the highest layer on screen, 0 when none is.
 */
@Stable
internal class BottomShellSnackbarAnchor {
    var clearancePx by mutableIntStateOf(0)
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
