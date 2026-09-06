package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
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
            selected -> stateLayer.selectedContainerSoft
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
        }
    }
}
