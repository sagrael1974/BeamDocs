package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface

/**
 * The one switch of the app's Settings screens (Options in B, P2).
 *
 * A thin wrapper over Material 3's own switch: its geometry is the board's (52 x 32 track, 2 dp
 * outline when off, thumb 24 dp on / 16 dp off), so on and off differ by thumb position and size,
 * not only by colour, and it keeps Material's 48 dp minimum touch target. Only the colours are
 * BeamDocs roles: on = `primary` track and outline with an `onPrimary` thumb; off = the group inset
 * fill with an `outlineStrong` outline and thumb (3:1 against the group card in both modes).
 *
 * [onCheckedChange] `null` leaves the touch to a surrounding `toggleable` row, as Material does.
 */
@Composable
fun BeamSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        colors = beamSwitchColors()
    )
}

@Composable
private fun beamSwitchColors(): SwitchColors {
    val palette = BeamColors.current
    return SwitchDefaults.colors(
        checkedThumbColor = palette.onPrimary,
        checkedTrackColor = palette.primary,
        checkedBorderColor = palette.primary,
        uncheckedThumbColor = palette.outlineStrong,
        uncheckedTrackColor = BeamSurface.groupInset,
        uncheckedBorderColor = palette.outlineStrong
    )
}
