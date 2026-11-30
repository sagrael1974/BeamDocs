package com.rafaelpaula.beamdocs.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import com.rafaelpaula.beamdocs.core.ui.debug.StartupAnimation
import com.rafaelpaula.beamdocs.core.ui.debug.StartupProbeAnimation
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * Scan, drawn by the shell beside the pill or floating above it ([shellScanPlacement]). Where it
 * floats, lists may scroll under it and end with the shell's list end padding, which lets their
 * last item clear it. It is only composed while [visible], so a hidden Scan takes no touch, focus or
 * accessibility; the import menu closes whenever Scan hides, is disabled or [importMenuDismissKey]
 * changes. Its measured height goes to [snackbarAnchor] so messages sit above it. With
 * [followsDetail] it leaves and returns with the list under Detail, like the tabs; returning, it
 * looks as it will once live, but takes nothing until [touchable].
 */
@Composable
internal fun ShellScanFloatingAction(
    visible: Boolean,
    enabled: Boolean,
    actions: BottomNavActions,
    importMenuDismissKey: Any? = Unit,
    snackbarAnchor: BottomShellSnackbarAnchor? = null,
    followsDetail: DocumentDetailMotion? = null,
    touchable: Boolean = true,
    modifier: Modifier = Modifier
) {
    val importMenu = rememberScanImportMenu(
        visible = visible,
        enabled = enabled,
        importMenuDismissKey = importMenuDismissKey
    )
    val reducedMotion = rememberShellReducedMotion()
    AnimatedVisibility(
        visible = visible,
        enter = if (reducedMotion) EnterTransition.None else followsDetail?.listSideEnter() ?: fadeIn(),
        exit = if (reducedMotion) ExitTransition.None else followsDetail?.listSideExit() ?: fadeOut(),
        modifier = modifier.takesNoInputUnless(touchable)
    ) {
        StartupProbeAnimation(StartupAnimation.SCAN) { transition.isRunning }
        if (snackbarAnchor != null) {
            DisposableEffect(snackbarAnchor) { onDispose { snackbarAnchor.scanActionPx = 0 } }
        }
        ShellScanActionWithMenu(
            importMenu = importMenu,
            actions = actions,
            // A fading Scan is already on its way out and must not start a scan.
            enabled = enabled && visible,
            presentation = ScanActionPresentation.Fab,
            modifier = Modifier.onSizeChanged { snackbarAnchor?.scanActionPx = it.height }
        )
    }
}

/**
 * The floating Scan's face in Redesign B: a [BeamUi.shellScanFabSize] circle in `fab-container`
 * with the [BeamUi.shellScanIconSize] icon in `fab-content` and no visible text; the frame carries
 * the touch, the `Role.Button` and the `cd_scan_fab` description. The rail's faces stay in
 * `BottomNavScanAction.kt`.
 */
@Composable
internal fun ShellScanFabFace(frame: ScanActionFrame, iconTint: Color) {
    Box(
        modifier = Modifier
            .size(BeamUi.shellScanFabSize)
            .then(frame.container)
            .then(frame.interaction)
            .then(frame.fill),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = BeamIcons.Scan,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(BeamUi.shellScanIconSize)
        )
    }
}
