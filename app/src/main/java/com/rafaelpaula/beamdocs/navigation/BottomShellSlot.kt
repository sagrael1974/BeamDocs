package com.rafaelpaula.beamdocs.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import com.rafaelpaula.beamdocs.core.ui.components.BeamNavigationBarContrastOff
import com.rafaelpaula.beamdocs.core.ui.components.stableNavigationBarsPadding
import com.rafaelpaula.beamdocs.core.ui.debug.StartupAnimation
import com.rafaelpaula.beamdocs.core.ui.debug.StartupProbeAnimation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.documents.ui.contract.BulkActionBar
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSelectionChrome

/**
 * The top-level shell owns the one stable bottom footprint shared by the four
 * tabs and document-selection actions. Both layers stay measured so entering
 * selection never changes the slot height or the content bounds it reports.
 *
 * Destinations end above this slot. Since slice 2.3a the band and the tabs render the shell's
 * Redesign B ([ShellTheme]): the band is `bottom-shell-surface` without a line, the tabs a pill
 * (see [BeamDocsBottomNavigation]). Since slice 2.3b the selection bar and its More sheet render it
 * too: a pill on the tabs' line ([BulkActionBar]).
 * Scan is drawn by the shell, not by the slot: beside the pill inside the slot's room, or floating
 * above it ([shellScanPlacement]). The band is painted only while a layer is on screen: a slot
 * with no live layer (search, Detail sliding over, App Lock) keeps its height, so nothing jumps,
 * but shows no band.
 *
 * A layer that has faded out is measured but not placed: an unplaced layer
 * takes no pointer input or focus, so its disabled buttons can never win a
 * touch meant for the live layer.
 *
 * [snackbarAnchor] receives the slot height, how far the top of the highest
 * placed layer sits above the slot's bottom edge, and the bar's one measurement
 * ([ShellBarLayout]), taken as if Scan were shown.
 *
 * With [followsDetail] the tabs leave and return with the list under Detail. They
 * keep the tab that was selected while they leave, and they can be drawn on
 * their way back before [enabled] lets them take a tap.
 */
@Composable
internal fun BottomShellSlot(
    selectedDestination: BottomDestination?,
    selectionChrome: DocumentSelectionChrome?,
    normalShellVisible: Boolean,
    enabled: Boolean,
    onDestinationClick: (String) -> Unit,
    snackbarAnchor: BottomShellSnackbarAnchor? = null,
    followsDetail: DocumentDetailMotion? = null,
    modifier: Modifier = Modifier
) {
    val selectionActive = selectionChrome != null && enabled
    val navigationShown = normalShellVisible && !selectionActive
    val navigationActive = navigationShown && enabled
    val shownDestination = rememberShownDestination(selectedDestination, navigationShown)
    val reducedMotion = rememberShellReducedMotion()
    val navigationLayer = shellLayerMotion(
        active = navigationShown,
        reducedMotion = reducedMotion,
        followsDetail = followsDetail
    )
    val selectionLayer = shellLayerMotion(active = selectionActive, reducedMotion = reducedMotion)
    StartupProbeAnimation(StartupAnimation.TABS) { navigationLayer.alpha.let { it > 0f && it < 1f } }
    BeamNavigationBarContrastOff(
        enabled = BeamColors.current.isDark && (navigationShown || selectionActive)
    )
    if (snackbarAnchor != null) {
        DisposableEffect(snackbarAnchor) {
            onDispose {
                snackbarAnchor.clearancePx = 0
                snackbarAnchor.slotHeightPx = 0
            }
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(BottomShellTag)
            .then(modifier)
    ) {
        val band = Modifier.matchParentSize()
        // The band reaches through the navigation-bar inset; the layers stand above it.
        ShellTheme { ShellBand(alpha = { shellSurfaceAlpha(navigationLayer, selectionLayer) }, modifier = band) }
        BottomShellLayers(
            navigation = {
                ShellTheme {
                    ShellNavigationLayer(
                        selectedDestination = shownDestination,
                        onDestinationClick = onDestinationClick,
                        enabled = navigationActive,
                        snackbarAnchor = snackbarAnchor,
                        modifier = Modifier.shellLayer(navigationLayer, ShellLayerAxis.Vertical)
                    )
                }
            },
            selection = {
                ShellTheme {
                    BulkActionBar(
                        onMoveClick = selectionChrome?.onMove ?: {},
                        onShareClick = selectionChrome?.onShare ?: {},
                        onDeleteClick = selectionChrome?.onDelete ?: {},
                        enabled = selectionActive,
                        modifier = Modifier.shellLayer(selectionLayer, ShellLayerAxis.Vertical)
                    )
                }
            },
            navigationLayer = navigationLayer,
            selectionLayer = selectionLayer,
            snackbarAnchor = snackbarAnchor
        )
    }
}

/**
 * The two layers, both measured, the slot as tall as the taller; only the layers that are placed
 * take input. Placement reports the highest placed layer to [snackbarAnchor].
 */
@Composable
private fun BottomShellLayers(
    navigation: @Composable () -> Unit,
    selection: @Composable () -> Unit,
    navigationLayer: ShellLayerMotion,
    selectionLayer: ShellLayerMotion,
    snackbarAnchor: BottomShellSnackbarAnchor?
) {
    Layout(
        contents = listOf(navigation, selection),
        modifier = Modifier.stableNavigationBarsPadding()
    ) { (navigationMeasurables, selectionMeasurables), constraints ->
        val layerConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val navigation = navigationMeasurables.single().measure(layerConstraints)
        val selection = selectionMeasurables.single().measure(layerConstraints)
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
                // The tabs' layer is measured even while hidden: Scan floats above the pill, not
                // above a taller selection bar.
                if (anchor.navigationHeightPx != navigation.height) anchor.navigationHeightPx = navigation.height
            }
        }
    }
}

internal const val BottomShellTag = "bottom_shell"

/** The band behind the slot's layers: `bottom-shell-surface`, no line, at the layers' [alpha]. */
@Composable
private fun ShellBand(alpha: () -> Float, modifier: Modifier) {
    val color = BeamColors.current.bottomShellSurface
    Spacer(
        modifier = modifier.drawBehind {
            val shown = alpha()
            if (shown > 0f) drawRect(color = color, alpha = shown)
        }
    )
}

/**
 * The tabs' layer with the shell's one measurement: the slot's width, the font scale and every
 * label at its widest pick the [ShellBarLayout], which goes to [snackbarAnchor] for Scan, the list
 * end and the snackbar.
 */
@Composable
private fun ShellNavigationLayer(
    selectedDestination: BottomDestination?,
    onDestinationClick: (String) -> Unit,
    enabled: Boolean,
    snackbarAnchor: BottomShellSnackbarAnchor?,
    modifier: Modifier
) {
    val labelWidths = rememberShellNavLabelWidths()
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier = modifier) {
        val barLayout = remember(maxWidth, fontScale, labelWidths) {
            shellBarLayoutFor(widthDp = maxWidth.value, fontScale = fontScale, labelWidthsDp = labelWidths)
        }
        if (snackbarAnchor != null) {
            SideEffect { if (snackbarAnchor.barLayout != barLayout) snackbarAnchor.barLayout = barLayout }
        }
        BeamDocsBottomNavigation(
            selectedDestination = selectedDestination,
            onDestinationClick = onDestinationClick,
            variant = barLayout.variant,
            enabled = enabled
        )
    }
}

/**
 * The selected tab while the tabs are shown, and the last one while they fade out: a hidden
 * shell has no selection, and the indicator must not leave ahead of the tabs it belongs to.
 */
@Composable
private fun rememberShownDestination(
    selectedDestination: BottomDestination?,
    shown: Boolean
): BottomDestination? {
    val held = remember { HeldDestination() }
    if (shown) held.value = selectedDestination
    return if (shown) selectedDestination else held.value
}

/** Plain holder, not state: it only remembers what the last shown frame selected. */
private class HeldDestination {
    var value: BottomDestination? = null
}

/**
 * What the bottom shell measured, for Scan, the list end and the snackbar host: the bar's
 * [barLayout] (null until the slot first measures; it is kept while the slot is away), the slot
 * height without the inset, the tabs' layer height ([navigationHeightPx], the pill plus its
 * bottom margin, measured even while hidden), the slot layer on screen ([clearancePx], 0 when none is) and Scan's
 * height ([scanActionPx], 0 when Scan is not shown). The host clears the layer, or Scan while it
 * floats above the slot. In a window with the navigation rail there is no slot; the host clears
 * the rail instead ([railWidthPx], 0 without a rail).
 */
@Stable
internal class BottomShellSnackbarAnchor {
    var clearancePx by mutableIntStateOf(0)
    var slotHeightPx by mutableIntStateOf(0)
    var scanActionPx by mutableIntStateOf(0)
    var railWidthPx by mutableIntStateOf(0)
    var navigationHeightPx by mutableIntStateOf(0)
    var barLayout by mutableStateOf<ShellBarLayout?>(null)
}
