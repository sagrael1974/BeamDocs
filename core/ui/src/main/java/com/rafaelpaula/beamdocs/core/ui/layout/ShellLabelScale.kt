package com.rafaelpaula.beamdocs.core.ui.layout

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * [base] as the bottom shell draws its labels (`docs/design.md` -> Large font, `navigation-labels`):
 * the size and line height grow with the font scale up to [BeamUi.shellNavLabelMaxScale] of their
 * value at 100% and no further. Capped in pixels, so non-linear font scaling (Android 14+) is capped
 * the same way. The one implementation of that cap: the shell's tabs and the selection bar call it.
 */
@Composable
fun cappedShellLabelStyle(base: TextStyle): TextStyle {
    val density = LocalDensity.current
    return remember(base, density) {
        base.copy(fontSize = density.cappedShellLabel(base.fontSize), lineHeight = density.cappedShellLabel(base.lineHeight))
    }
}

private fun Density.cappedShellLabel(size: TextUnit): TextUnit {
    if (!size.isSp) return size
    val natural = size.toDp()
    val cap = (size.value * BeamUi.shellNavLabelMaxScale).dp
    return minOf(natural, cap).toSp()
}
