package com.rafaelpaula.beamdocs.navigation

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.zIndex
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.rememberBeamReducedMotionEnabled
import com.rafaelpaula.beamdocs.documents.ui.contract.BulkActionBar
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSelectionChrome

/**
 * The top-level shell owns the one stable bottom footprint shared by navigation
 * and document-selection actions. Both layers stay measured so entering
 * selection never changes the content bounds above this slot.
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
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bottom_shell")
            .navigationBarsPadding()
            .then(modifier),
        contentAlignment = Alignment.Center
    ) {
        BeamDocsBottomNavigation(
            selectedDestination = selectedDestination,
            actions = actions,
            gating = BottomNavGating(
                enabled = navigationActive,
                scanEnabled = navigationActive && gating.scanEnabled,
                // Keep the same measured footprint under selection mode. The
                // whole inactive layer has no touch or accessibility focus via
                // selectionLayer, while its Scan slot prevents list jumps.
                showScanAction = gating.showScanAction
            ),
            importMenuDismissKey = importMenuDismissKey,
            modifier = Modifier.selectionLayer(
                active = navigationActive,
                reducedMotion = reducedMotion
            )
        )
        BulkActionBar(
            onMoveClick = selectionChrome?.onMove ?: {},
            onShareClick = selectionChrome?.onShare ?: {},
            onDeleteClick = selectionChrome?.onDelete ?: {},
            enabled = selectionActive,
            modifier = Modifier.selectionLayer(
                active = selectionActive,
                reducedMotion = reducedMotion
            )
        )
    }
}

/**
 * Crossfades one bottom-shell layer. The layers stay measured, so the shift is
 * a draw-time translation and can never move the content above the slot.
 * Reduced motion keeps the swap instant instead of sliding it.
 */
@Composable
private fun Modifier.selectionLayer(active: Boolean, reducedMotion: Boolean): Modifier {
    val spec = if (reducedMotion) {
        snap<Float>()
    } else {
        tween(
            durationMillis = BeamMotion.durationSelectionSwap,
            easing = BeamMotion.easingStandard
        )
    }
    val layerAlpha by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = spec,
        label = "bottomShellLayerAlpha"
    )
    val hiddenShiftPx = with(LocalDensity.current) { BeamUi.space8.toPx() }
    val layerShift by animateFloatAsState(
        targetValue = if (active) 0f else hiddenShiftPx,
        animationSpec = spec,
        label = "bottomShellLayerShift"
    )
    return graphicsLayer {
        alpha = layerAlpha
        translationY = if (reducedMotion) 0f else layerShift
    }
        .zIndex(if (active) 1f else 0f)
        .focusProperties { canFocus = active }
        .semantics {
            if (!active) hideFromAccessibility()
        }
}
