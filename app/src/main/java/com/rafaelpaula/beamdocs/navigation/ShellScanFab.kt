package com.rafaelpaula.beamdocs.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import com.rafaelpaula.beamdocs.core.ui.debug.StartupAnimation
import com.rafaelpaula.beamdocs.core.ui.debug.StartupProbeAnimation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * Scan floating above the right side of the tabs, the shell Scaffold's floating action. Lists may
 * scroll under it and end with [BeamUi.topLevelBottomShellListPadding], which lets their last item
 * clear it. It is only composed while [visible], so a hidden Scan takes no touch, focus or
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
            presentation = ScanActionPresentation.Extended,
            modifier = Modifier
                .heightIn(min = BeamUi.bottomNavScanActionHeight)
                .onSizeChanged { snackbarAnchor?.scanActionPx = it.height }
        )
    }
}

/** The floating Scan's own face; the rail's faces stay in `BottomNavScanAction.kt`. */
@Composable
internal fun ShellScanFabFace(label: String, frame: ScanActionFrame, iconTint: Color) {
    Box(
        modifier = Modifier
            .heightIn(min = BeamUi.bottomNavScanActionHeight)
            .then(frame.container)
            .then(frame.interaction)
            .then(frame.fill),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.padding(horizontal = BeamUi.space12),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ScanIcon(tint = iconTint)
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = iconTint
            )
        }
    }
}
