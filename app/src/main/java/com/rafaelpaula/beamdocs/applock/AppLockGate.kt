package com.rafaelpaula.beamdocs.applock

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.security.AppLockGateMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.layout.wholeWordRoleIndex
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamLockGate
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.LightStatusBarIcons
import com.rafaelpaula.beamdocs.navigation.ShellTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Covers the app while it is locked. [mode] picks the body and the one button: unlock with the
 * device lock, or set a device lock when there is none. The setup button stays enabled, so a setup
 * screen that did not open can be tried again. In a window too low for the content the content
 * scrolls, so the button can always be reached.
 *
 * It wraps itself in the shell's Redesign B, so it looks the same wherever it is called: the
 * `lockGate*` roles, one navy look in light and dark. Nothing under it is wrapped.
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
    LightStatusBarIcons()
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
            .background(palette.lockGateBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.BottomCenter
    ) {
        val compact = isCompactGate(maxWidth)
        Column(
            modifier = Modifier
                .padding(horizontal = if (compact) BeamLockGate.sidePaddingCompact else BeamLockGate.sidePadding)
                .widthIn(max = BeamLockGate.columnMaxWidth)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(vertical = BeamUi.space32)
        ) {
            // Only the artwork takes spare height. In a short window it gives way to the action.
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val diameter = minOf(maxWidth, maxHeight, BeamLockGate.sealMaxSize)
                if (diameter >= BeamUi.space48) LockGateEngraving(diameter)
            }
            Spacer(Modifier.height(BeamUi.space32))
            LockGateText(
                text = stringResource(R.string.app_lock_locked_title),
                roles = lockGateTitleRoles(MaterialTheme.typography),
                color = palette.lockGateTitle,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(Modifier.height(BeamUi.space12))
            LockGateText(
                text = stringResource(
                    when (mode) {
                        AppLockGateMode.Unlock -> R.string.app_lock_locked_body
                        AppLockGateMode.DeviceLockRequired -> R.string.app_lock_device_lock_required
                    }
                ),
                roles = lockGateBodyRoles(MaterialTheme.typography),
                color = palette.lockGateBody
            )
            Spacer(Modifier.height(BeamUi.space32))
            when (mode) {
                AppLockGateMode.Unlock -> LockGateButton(
                    label = stringResource(R.string.app_lock_unlock_action),
                    enabled = !authenticationPromptPending,
                    onClick = onUnlockClick
                )
                AppLockGateMode.DeviceLockRequired -> LockGateButton(
                    label = stringResource(R.string.app_lock_set_device_lock_action),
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

private const val SealLoops = 72
private const val InnerRadiusFraction = 0.39f
private const val TangentLengthFraction = 0.51f
private const val StrokeRadiusFraction = 0.0045f
private const val LockDiameterFraction = 0.23f

@Composable
private fun LockGateEngraving(diameter: Dp) {
    val palette = BeamColors.current
    Box(
        modifier = Modifier
            .size(diameter)
            .drawWithCache {
                // Interlaced ellipses like the guilloche on security paper. Cache the linework
                // at the measured size, with a clear centre for the lock.
                val radius = size.minDimension / 2f
                val lines = Path()
                repeat(SealLoops) { index ->
                    val angle = index * 2 * PI / SealLoops
                    val axis = Offset(cos(angle).toFloat(), sin(angle).toFloat()) * radius
                    val cross = Offset(-axis.y, axis.x)
                    val near = size.center + axis * InnerRadiusFraction
                    val far = size.center + axis
                    val tangent = cross * TangentLengthFraction
                    lines.moveTo(near.x, near.y)
                    lines.cubicTo(
                        near.x + tangent.x, near.y + tangent.y,
                        far.x + tangent.x, far.y + tangent.y, far.x, far.y
                    )
                    lines.cubicTo(
                        far.x - tangent.x, far.y - tangent.y,
                        near.x - tangent.x, near.y - tangent.y, near.x, near.y
                    )
                }
                val ink = Brush.linearGradient(
                    listOf(palette.lockGateTile, palette.lockGateIcon, palette.lockGateTile, palette.lockGateIcon)
                )
                val stroke = Stroke(width = radius * StrokeRadiusFraction)
                onDrawBehind { drawPath(lines, ink, style = stroke) }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = BeamIcons.Lock,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(LockDiameterFraction),
            tint = palette.lockGateIcon
        )
    }
}

/**
 * [text] in the largest of [roles] that keeps every word whole in the width it really has; no line
 * limit, so it wraps, and only a word too wide for the last role may break.
 */
@Composable
private fun LockGateText(
    text: String,
    roles: List<TextStyle>,
    color: Color,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Start
) {
    BoxWithConstraints {
        val measurer = rememberTextMeasurer()
        val available = constraints.maxWidth
        val index = remember(text, roles, available, measurer) {
            measurer.wholeWordRoleIndex(text, roles, available)
        }
        Text(text = text, modifier = modifier, style = roles[index], color = color, textAlign = textAlign)
    }
}

/** Existing roles of the theme, largest first. */
private fun lockGateTitleRoles(typography: Typography): List<TextStyle> = listOf(
    typography.displayMedium,
    typography.displaySmall,
    typography.headlineLarge,
    typography.headlineMedium,
    typography.headlineSmall,
    typography.titleLarge
)

private fun lockGateBodyRoles(typography: Typography): List<TextStyle> =
    listOf(typography.bodyLarge, typography.bodyMedium)
        .map { it.copy(lineBreak = LineBreak.Heading) }

/** The label steps down in size only: every step keeps the weight of the first. */
private fun lockGateLabelRoles(typography: Typography): List<TextStyle> =
    listOf(typography.titleMedium, typography.labelLarge, typography.labelMedium)
        .map { it.copy(fontWeight = typography.titleMedium.fontWeight) }

/** The gate's one action shares the text column's edges and grows around a long label. */
@Composable
private fun LockGateButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    val palette = BeamColors.current
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = BeamLockGate.buttonMinHeight),
        shape = MaterialTheme.shapes.large,
        colors = ButtonDefaults.buttonColors(
            containerColor = palette.lockGateButtonContainer,
            contentColor = palette.lockGateButtonContent,
            disabledContainerColor = palette.lockGateTile,
            disabledContentColor = palette.lockGateDisabledContent
        ),
        contentPadding = PaddingValues(
            horizontal = BeamLockGate.buttonPadding,
            vertical = BeamUi.space8
        )
    ) {
        LockGateText(
            text = label,
            roles = lockGateLabelRoles(MaterialTheme.typography),
            color = LocalContentColor.current,
            textAlign = TextAlign.Center
        )
    }
}
