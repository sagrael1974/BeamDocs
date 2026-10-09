package com.rafaelpaula.beamdocs.navigation

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.BottomShellSurfaceDark
import com.rafaelpaula.beamdocs.core.ui.theme.rememberBeamReducedMotionEnabled
import com.rafaelpaula.beamdocs.documents.ui.contract.BulkActionBar
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSelectionChrome

/**
 * The top-level shell owns the one stable bottom footprint shared by the four
 * tabs and document-selection actions. Both layers stay measured so entering
 * selection never changes the slot height or the content bounds it reports.
 *
 * Destinations end above this slot. Light mode sits on the page background with a
 * top hairline; dark mode uses its own graphite surface without a line. Scan
 * is not part of the slot: it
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
    val reducedMotion = rememberBeamReducedMotionEnabled()
    val navigationLayer = shellLayerMotion(
        active = navigationShown,
        reducedMotion = reducedMotion,
        followsDetail = followsDetail
    )
    val selectionLayer = shellLayerMotion(active = selectionActive, reducedMotion = reducedMotion)
    val isDark = BeamColors.current.isDark
    val surfaceColor = if (isDark) BottomShellSurfaceDark else MaterialTheme.colorScheme.background
    val lineColor = BeamColors.current.bottomNavBorder
    val view = LocalView.current
    // Three-button navigation otherwise adds a system contrast scrim over the graphite inset.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && isDark && (navigationShown || selectionActive)) {
        DisposableEffect(view) {
            val window = (view.context as Activity).window
            val wasEnforced = window.isNavigationBarContrastEnforced
            window.isNavigationBarContrastEnforced = false
            onDispose { window.isNavigationBarContrastEnforced = wasEnforced }
        }
    }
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
                selectedDestination = shownDestination,
                onDestinationClick = onDestinationClick,
                enabled = navigationActive,
                modifier = Modifier.shellLayer(navigationLayer, ShellLayerAxis.Vertical)
            )
            BulkActionBar(
                onMoveClick = selectionChrome?.onMove ?: {},
                onShareClick = selectionChrome?.onShare ?: {},
                onDeleteClick = selectionChrome?.onDelete ?: {},
                enabled = selectionActive,
                modifier = Modifier.shellLayer(selectionLayer, ShellLayerAxis.Vertical)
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
                    if (!isDark) {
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
 * What the shell's snackbar host has to clear above the navigation-bar inset: the slot layer on
 * screen ([clearancePx], 0 when none is) or, while Scan floats above the slot, the slot height
 * plus the Scan action ([scanActionPx], 0 when Scan is not shown). In a window with the navigation
 * rail there is no slot; the host clears the rail instead ([railWidthPx], 0 without a rail).
 */
@Stable
internal class BottomShellSnackbarAnchor {
    var clearancePx by mutableIntStateOf(0)
    var slotHeightPx by mutableIntStateOf(0)
    var scanActionPx by mutableIntStateOf(0)
    var railWidthPx by mutableIntStateOf(0)
}
