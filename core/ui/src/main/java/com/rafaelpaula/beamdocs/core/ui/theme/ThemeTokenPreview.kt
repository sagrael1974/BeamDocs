package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode

/**
 * Design-time catalogue for the semantic roles introduced by Color Migration Slice 1.
 * It is intentionally preview-only: production surfaces consume [BeamColors].
 */
@Preview(name = "Light semantic tokens", showBackground = true)
@Composable
private fun LightThemeTokenPreview() {
    ScannerAppTheme(themeMode = ThemeMode.LIGHT) {
        ThemeTokenCatalogue()
    }
}

@Preview(name = "Dark semantic tokens", showBackground = true)
@Composable
private fun DarkThemeTokenPreview() {
    ScannerAppTheme(themeMode = ThemeMode.DARK) {
        ThemeTokenCatalogue()
    }
}

@Composable
private fun ThemeTokenCatalogue() {
    val palette = BeamColors.current
    val shape = RoundedCornerShape(BeamRadius.md)

    Surface(color = palette.bg) {
        Column(
            modifier = Modifier.padding(BeamUi.space16),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            Text("Semantic tokens", style = MaterialTheme.typography.titleMedium, color = palette.text)
            ThemeTokenRow("Surface lowest", palette.surfaceLowest, palette.text, palette.borderSoft, shape)
            ThemeTokenRow("Surface low", palette.surfaceLow, palette.text, palette.borderSoft, shape)
            ThemeTokenRow("Surface", palette.surface, palette.text, palette.borderSoft, shape)
            ThemeTokenRow("Surface high", palette.surfaceHigh, palette.text, palette.outlineStrong, shape)
            ThemeTokenRow("Surface highest", palette.surfaceHighest, palette.text, palette.outlineStrong, shape)
            ThemeTokenRow("Selected", palette.selectedSurface, palette.onPrimaryCont, palette.focusedBorder, shape)
            ThemeTokenRow("Pressed", palette.pressedSurface, palette.text, palette.borderSoft, shape)
            ThemeTokenRow("Primary", palette.primary, palette.onPrimary, palette.primary, shape)
            ThemeTokenRow("Secondary", palette.secondary, palette.onSecondary, palette.secondary, shape)
            ThemeTokenRow("Success", palette.successCont, palette.onSuccessCont, palette.success, shape)
            ThemeTokenRow("Warning", palette.warningCont, palette.onWarningCont, palette.warning, shape)
            ThemeTokenRow("Error", palette.errorCont, palette.onErrorCont, palette.error, shape)
            ThemeTokenRow("Tertiary neutral", palette.tertiaryCont, palette.onTertiaryCont, palette.tertiary, shape)
            ThemeTokenRow("Inverse", palette.inverseSurface, palette.inverseOnSurface, palette.inversePrimary, shape)
        }
    }
}

@Composable
private fun ThemeTokenRow(
    label: String,
    color: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    borderColor: androidx.compose.ui.graphics.Color,
    shape: RoundedCornerShape
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = color,
        contentColor = contentColor,
        shape = shape,
        border = BorderStroke(BeamUi.borderThin, borderColor)
    ) {
        Row(
            modifier = Modifier
                .height(BeamUi.minTouchTarget)
                .padding(horizontal = BeamUi.space16),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Surface(
                modifier = Modifier.width(BeamUi.space20),
                color = borderColor,
                shape = RoundedCornerShape(BeamRadius.pill)
            ) {}
        }
    }
}
