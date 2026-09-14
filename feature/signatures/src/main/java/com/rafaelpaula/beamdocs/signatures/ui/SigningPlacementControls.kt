package com.rafaelpaula.beamdocs.signatures.ui

import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.signatures.policy.SignatureScalePolicy
import com.rafaelpaula.beamdocs.core.ui.components.BeamPageOverlaySurface

/**
 * −/+ resize handles for the selected signature, tethered to its selection frame
 * (WCAG 2.2 SC 2.5.7 non-drag alternative for resizing). Move-by-tap for
 * sighted-motor users is intentionally dropped here per product decision;
 * TalkBack still exposes move actions on the overlay, and moving is done by
 * dragging the signature body.
 *
 * These are **not** zoom controls — page zoom is off in signing mode — so they
 * belong to the object, not to the screen. Positioning is the call site's job.
 */
@Composable
internal fun SignatureHandleBar(
    onResize: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    BeamPageOverlaySurface(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = BeamUi.space4)
    ) {
        SignatureHandleButton(
            icon = BeamIcons.Minus,
            actionLabel = stringResource(R.string.signature_shrink)
        ) { onResize(-SignatureScalePolicy.RESIZE_STEP_PERCENT) }
        SignatureHandleButton(
            icon = BeamIcons.Add,
            actionLabel = stringResource(R.string.signature_grow)
        ) { onResize(SignatureScalePolicy.RESIZE_STEP_PERCENT) }
    }
}

/**
 * 48dp target on the paper-locked surface: the tint comes from the surface's
 * content colour, never from `colorScheme`, because the page bitmap stays white
 * in dark mode.
 */
@Composable
internal fun SignatureHandleButton(
    icon: ImageVector,
    actionLabel: String,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(BeamUi.minTouchTarget)
            .semantics { contentDescription = actionLabel }
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(BeamUi.iconMd)
        )
    }
}
