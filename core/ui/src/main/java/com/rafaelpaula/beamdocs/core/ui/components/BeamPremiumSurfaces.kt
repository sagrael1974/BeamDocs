package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.tooling.preview.Preview
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateLayer
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme

/** Shared light/dark surface for saved-document cards. Interaction remains owned by card content. */
@Composable
fun PremiumContentCard(
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    pressed: Boolean = false,
    focused: Boolean = false,
    enabled: Boolean = true,
    containerColor: Color? = null,
    borderColor: Color? = null,
    content: @Composable () -> Unit
) {
    val palette = BeamColors.current
    val stateLayer = BeamStateLayer.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(BeamRadius.xl),
        color = containerColor ?: when {
            !enabled -> palette.surfaceMuted
            selected -> stateLayer.selectedContainer
            pressed -> stateLayer.pressedContainer
            else -> palette.surface
        },
        contentColor = if (enabled) palette.text else stateLayer.disabledContent,
        tonalElevation = BeamElevation.none,
        shadowElevation = if (selected || palette.isDark) {
            BeamElevation.none
        } else {
            BeamUi.documentCardShadowElevation
        },
        border = if (!focused && !selected) {
            null
        } else {
            BorderStroke(
                if (selected) BeamUi.documentCardSelectedBorderWidth else BeamUi.borderThin,
                borderColor ?: when {
                    focused -> stateLayer.focusedBorder
                    selected -> stateLayer.selectedBorder
                    else -> palette.borderSoft
                }
            )
        },
        content = content
    )
}

/** Shared surface for dense folder/list rows. Rows deliberately stay shadow-free. */
@Composable
fun PremiumRow(
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    pressed: Boolean = false,
    focused: Boolean = false,
    enabled: Boolean = true,
    shape: RoundedCornerShape = RoundedCornerShape(BeamRadius.lg),
    containerColor: Color? = null,
    borderColor: Color? = null,
    shadowElevation: Dp = BeamElevation.none,
    content: @Composable () -> Unit
) {
    val palette = BeamColors.current
    val stateLayer = BeamStateLayer.current
    Surface(
        modifier = modifier,
        shape = shape,
        color = containerColor ?: when {
            !enabled -> palette.surfaceMuted
            selected -> stateLayer.selectedContainer
            pressed -> stateLayer.pressedContainer
            else -> palette.surface
        },
        contentColor = if (enabled) palette.text else stateLayer.disabledContent,
        tonalElevation = BeamElevation.none,
        shadowElevation = if (selected) BeamElevation.none else shadowElevation,
        border = if (palette.isDark && !focused && !selected) {
            null
        } else {
            BorderStroke(
                BeamUi.borderThin,
                borderColor ?: when {
                    focused -> stateLayer.focusedBorder
                    selected -> stateLayer.selectedBorder
                    else -> palette.borderSoft
                }
            )
        },
        content = content
    )
}

@Composable
fun TonalSurface(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(BeamRadius.lg),
    selected: Boolean = false,
    content: @Composable () -> Unit
) {
    val palette = BeamColors.current
    val stateLayer = BeamStateLayer.current
    Surface(
        modifier = modifier,
        shape = shape,
        color = if (selected) stateLayer.selectedContainer else palette.surfaceMuted,
        contentColor = palette.text,
        tonalElevation = BeamElevation.none,
        shadowElevation = BeamElevation.none,
        content = content
    )
}

/** 48 dp touch target with the 40 dp outlined search affordance defined for top-level screens. */
@Composable
fun SearchIconButton(
    imageVector: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    touchTargetSize: Dp = BeamUi.minTouchTarget,
    visualSize: Dp = BeamUi.searchIconButtonVisualSize,
    iconSize: Dp = BeamUi.iconMd,
    borderWidth: Dp = BeamUi.borderThin
) {
    val palette = BeamColors.current
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(touchTargetSize)
    ) {
        Box(
            modifier = Modifier
                .size(visualSize)
                .background(
                    color = if (palette.isDark) palette.surfaceMuted else palette.surface,
                    shape = CircleShape
                )
                .then(
                    if (palette.isDark) Modifier else Modifier.border(
                        borderWidth,
                        palette.borderSoft,
                        CircleShape
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = imageVector,
                contentDescription = contentDescription,
                tint = palette.textSub,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

/**
 * Compact visual pill wrapped in a 48 dp target. The caller owns its meaning and content.
 */
@Composable
fun CompactPillControl(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
    pressedOverride: Boolean = false,
    focused: Boolean = false,
    visualHeight: Dp = BeamUi.compactPillVisualHeight,
    description: String? = null,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    content: @Composable RowScope.() -> Unit
) {
    val palette = BeamColors.current
    val stateLayer = BeamStateLayer.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val containerColor by animateColorAsState(
        targetValue = when {
            !enabled -> palette.surfaceMuted
            selected -> stateLayer.selectedContainer
            pressedOverride || pressed -> stateLayer.pressedContainer
            else -> palette.surface
        },
        animationSpec = BeamMotion.fast(),
        label = "compact_pill_container"
    )
    val outlineColor by animateColorAsState(
        targetValue = when {
            !enabled -> palette.borderSoft
            focused -> stateLayer.focusedBorder
            selected -> stateLayer.selectedBorder
            else -> palette.borderSoft
        },
        animationSpec = BeamMotion.fast(),
        label = "compact_pill_outline"
    )
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = BeamUi.minTouchTarget)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                if (description != null) contentDescription = description
            }
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.heightIn(min = visualHeight),
            shape = RoundedCornerShape(BeamRadius.pill),
            color = containerColor,
            contentColor = if (enabled) palette.textSub else stateLayer.disabledContent,
            border = BorderStroke(BeamUi.borderThin, outlineColor),
            content = {
                Row(
                    modifier = Modifier.padding(horizontal = BeamUi.space12),
                    horizontalArrangement = horizontalArrangement,
                    verticalAlignment = Alignment.CenterVertically,
                    content = content
                )
            }
        )
    }
}

@Preview(name = "Light premium primitives", showBackground = true)
@Composable
private fun LightPremiumPrimitivesPreview() {
    ScannerAppTheme(themeMode = ThemeMode.LIGHT) { PremiumPrimitivesCatalogue() }
}

@Preview(name = "Dark premium primitives", showBackground = true)
@Composable
private fun DarkPremiumPrimitivesPreview() {
    ScannerAppTheme(themeMode = ThemeMode.DARK) { PremiumPrimitivesCatalogue() }
}

@Composable
private fun PremiumPrimitivesCatalogue() {
    val palette = BeamColors.current
    Surface(color = palette.bg) {
        Column(
            modifier = Modifier.padding(BeamUi.space16),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            PremiumContentCard { Text("Default card", Modifier.padding(BeamUi.space16)) }
            PremiumRow(selected = true) { Text("Selected row", Modifier.padding(BeamUi.space16)) }
            PremiumRow(pressed = true) { Text("Pressed row", Modifier.padding(BeamUi.space16)) }
            PremiumRow(focused = true) { Text("Focused row", Modifier.padding(BeamUi.space16)) }
            PremiumRow(enabled = false) { Text("Disabled row", Modifier.padding(BeamUi.space16)) }
            CompactPillControl(onClick = {}, selected = true) { Text("Selected pill") }
            CompactPillControl(onClick = {}, pressedOverride = true) { Text("Pressed pill") }
            CompactPillControl(onClick = {}, focused = true) { Text("Focused pill") }
            CompactPillControl(onClick = {}, enabled = false) { Text("Disabled pill") }
        }
    }
}
