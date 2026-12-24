package com.rafaelpaula.beamdocs.applock

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.security.AppLockGateMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.layout.wholeWordRoleIndex
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamLockGate
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.navigation.ShellTheme

/**
 * Covers the app while it is locked. [mode] picks the body and the one button: unlock with the
 * device lock, or set a device lock when there is none. The setup button stays enabled, so a setup
 * screen that did not open can be tried again. In a window too low for the content the content
 * scrolls, so the button can always be reached.
 *
 * It wraps itself in the shell's Redesign B, so it looks the same wherever it is called: the
 * `lockGate*` roles, one navy look in light and dark (Options in B, C1). Nothing under it is wrapped.
 */
@Composable
fun AppLockGate(
    isLocked: Boolean,
    mode: AppLockGateMode,
    authenticationPromptPending: Boolean,
    onUnlockClick: () -> Unit,
    onSetDeviceLockClick: () -> Unit
) {
    if (!isLocked) return
    ShellTheme {
        LockGateSurface(
            mode = mode,
            authenticationPromptPending = authenticationPromptPending,
            onUnlockClick = onUnlockClick,
            onSetDeviceLockClick = onSetDeviceLockClick
        )
    }
}

@Composable
private fun LockGateSurface(
    mode: AppLockGateMode,
    authenticationPromptPending: Boolean,
    onUnlockClick: () -> Unit,
    onSetDeviceLockClick: () -> Unit
) {
    // The gate paints its background with a draw modifier and sits outside any Surface, so nothing
    // provides a content color for it. Every element here names its own.
    val palette = BeamColors.current
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .background(palette.lockGateBackground),
        contentAlignment = Alignment.Center
    ) {
        val compact = isCompactGate(maxWidth)
        Column(
            modifier = Modifier
                .padding(
                    horizontal = if (compact) BeamLockGate.sidePaddingCompact else BeamLockGate.sidePadding,
                    vertical = BeamUi.space24
                )
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LockGateTile()
            Spacer(Modifier.height(BeamUi.space24))
            LockGateText(
                text = stringResource(R.string.app_lock_locked_title),
                roles = lockGateTitleRoles(MaterialTheme.typography),
                color = palette.lockGateTitle
            )
            Spacer(Modifier.height(BeamUi.space16))
            LockGateText(
                text = stringResource(
                    when (mode) {
                        AppLockGateMode.Unlock -> R.string.app_lock_locked_body
                        AppLockGateMode.DeviceLockRequired -> R.string.app_lock_device_lock_required
                    }
                ),
                roles = lockGateBodyRoles(MaterialTheme.typography),
                color = palette.lockGateBody,
                modifier = Modifier.widthIn(max = if (compact) Dp.Unspecified else BeamLockGate.bodyMaxWidth)
            )
            Spacer(Modifier.height(BeamUi.space32))
            when (mode) {
                AppLockGateMode.Unlock -> LockGateButton(
                    label = stringResource(R.string.app_lock_unlock_action),
                    compact = compact,
                    enabled = !authenticationPromptPending,
                    onClick = onUnlockClick
                )
                AppLockGateMode.DeviceLockRequired -> LockGateButton(
                    label = stringResource(R.string.app_lock_set_device_lock_action),
                    compact = compact,
                    onClick = onSetDeviceLockClick
                )
            }
        }
    }
}

/** Large text (the shared adaptive policy's decision) or a narrow gate: long words need the room. */
@Composable
private fun isCompactGate(gateWidth: Dp): Boolean =
    gateWidth < BeamLockGate.compactBelowWidth ||
        BeamUi.adaptivePolicyFor(width = gateWidth, fontScale = LocalDensity.current.fontScale).isLargeFontScale

@Composable
private fun LockGateTile() {
    val palette = BeamColors.current
    Box(
        modifier = Modifier
            .size(BeamLockGate.tile)
            .background(color = palette.lockGateTile, shape = MaterialTheme.shapes.extraLarge),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = BeamIcons.Lock,
            contentDescription = null,
            modifier = Modifier.size(BeamLockGate.tileIcon),
            tint = palette.lockGateIcon
        )
    }
}

/**
 * [text] in the largest of [roles] that keeps every word whole in the width it really has; no line
 * limit, so it wraps, and only a word too wide for the last role may break.
 */
@Composable
private fun LockGateText(text: String, roles: List<TextStyle>, color: Color, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier) {
        val measurer = rememberTextMeasurer()
        val available = constraints.maxWidth
        val index = remember(text, roles, available, measurer) {
            measurer.wholeWordRoleIndex(text, roles, available)
        }
        Text(text = text, style = roles[index], color = color, textAlign = TextAlign.Center)
    }
}

/** Existing roles of the theme, largest first: 30, 26, 24, 22 and 19 sp. */
private fun lockGateTitleRoles(typography: Typography): List<TextStyle> = listOf(
    typography.displaySmall,
    typography.headlineLarge,
    typography.headlineMedium,
    typography.headlineSmall,
    typography.titleLarge
)

private fun lockGateBodyRoles(typography: Typography): List<TextStyle> =
    listOf(typography.bodyLarge, typography.bodyMedium)

/** The label steps down in size only: every step keeps the weight of the first. */
private fun lockGateLabelRoles(typography: Typography): List<TextStyle> =
    listOf(typography.titleMedium, typography.labelLarge, typography.labelMedium)
        .map { it.copy(fontWeight = typography.titleMedium.fontWeight) }

/** The gate's one action: Material's pill in the gate's colours; a long label wraps inside it. */
@Composable
private fun LockGateButton(label: String, compact: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    val palette = BeamColors.current
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.heightIn(min = BeamLockGate.buttonMinHeight),
        colors = ButtonDefaults.buttonColors(
            containerColor = palette.lockGateButtonContainer,
            contentColor = palette.lockGateButtonContent,
            disabledContainerColor = palette.lockGateTile,
            disabledContentColor = palette.lockGateDisabledContent
        ),
        contentPadding = PaddingValues(
            horizontal = if (compact) BeamLockGate.buttonPaddingCompact else BeamLockGate.buttonPadding,
            vertical = BeamUi.space8
        )
    ) {
        Icon(
            imageVector = BeamIcons.Lock,
            contentDescription = null,
            modifier = Modifier.size(BeamUi.iconMd)
        )
        Spacer(Modifier.width(BeamLockGate.buttonIconGap))
        LockGateText(
            text = label,
            roles = lockGateLabelRoles(MaterialTheme.typography),
            color = LocalContentColor.current,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}
