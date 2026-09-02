package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.theme.BackgroundLight
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme

/**
 * Chrome drawn on top of a rendered PDF page bitmap - hints, on-page controls,
 * handles.
 *
 * The page bitmap is white in both themes, so this surface uses
 * [BeamColors.onPaper] and does **not** follow `ThemeMode`. Use it only for
 * chrome that sits on the page itself; chrome over the app container (the page
 * indicator, for example) keeps [BeamColors.current].
 *
 * `#DDE3EA` on white is ~1.15:1, so [BeamElevation.raised] carries the
 * separation and is not decorative. The `#AEB9C6` outline supplies the 3:1
 * boundary WCAG 1.4.11 requires.
 *
 * With [onClick] null the surface is non-clickable: no ripple, no `Role.Button`.
 * Sizing (touch targets included) belongs to the call site via [modifier].
 */
@Composable
fun BeamPageOverlaySurface(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(
        horizontal = BeamUi.space12,
        vertical = BeamUi.space8
    ),
    content: @Composable RowScope.() -> Unit
) {
    val palette = BeamColors.onPaper
    val shape = RoundedCornerShape(BeamRadius.pill)
    val border = BorderStroke(BeamUi.borderThin, palette.outline)

    if (onClick == null) {
        Surface(
            modifier = modifier,
            shape = shape,
            color = palette.surfaceHighest,
            contentColor = palette.text,
            border = border,
            shadowElevation = BeamElevation.raised
        ) {
            OverlayRow(contentPadding = contentPadding, content = content)
        }
    } else {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = palette.surfaceHighest,
            contentColor = palette.text,
            border = border,
            shadowElevation = BeamElevation.raised
        ) {
            OverlayRow(contentPadding = contentPadding, content = content)
        }
    }
}

@Composable
private fun OverlayRow(
    contentPadding: PaddingValues,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = Modifier.padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        content = content
    )
}

/**
 * The two previews must render identically: the surface is paper-locked, so the
 * app theme may not change it. Each shows the surface over a white page bitmap
 * and over the `#F5F7FA` page gutter.
 */
@Preview(name = "Page overlay - light theme", showBackground = true)
@Composable
private fun BeamPageOverlaySurfaceLightPreview() {
    ScannerAppTheme(themeMode = ThemeMode.LIGHT) {
        BeamPageOverlaySurfaceCatalogue()
    }
}

@Preview(name = "Page overlay - dark theme", showBackground = true)
@Composable
private fun BeamPageOverlaySurfaceDarkPreview() {
    ScannerAppTheme(themeMode = ThemeMode.DARK) {
        BeamPageOverlaySurfaceCatalogue()
    }
}

@Composable
private fun BeamPageOverlaySurfaceCatalogue() {
    Column {
        BeamPageOverlaySurfaceSample(background = Color.White)
        BeamPageOverlaySurfaceSample(background = BackgroundLight)
    }
}

@Composable
private fun BeamPageOverlaySurfaceSample(background: Color) {
    Box(
        modifier = Modifier
            .background(background)
            .padding(BeamUi.space16),
        contentAlignment = Alignment.Center
    ) {
        BeamPageOverlaySurface(onClick = {}) {
            // Preview-only label: this sample is reachable from @Preview alone, so it is not localized.
            Text(text = "Go to last page", style = BeamType.chipLabel, maxLines = 1)
        }
    }
}
