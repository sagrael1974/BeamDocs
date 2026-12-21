package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRootControls

/**
 * The star of the `Ważne` chip, decorative (no node of its own). Idle: the filled glyph in the
 * fill role under the outline glyph, as the document star draws it; selected: the filled glyph alone
 * in [selectedColor], because the gold star fails 3:1 on `primary`; disabled: one disabled colour.
 */
@Composable
internal fun ImportantChipStar(
    selected: Boolean,
    enabled: Boolean,
    selectedColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    Box(modifier = modifier.size(BeamRootControls.chipStar)) {
        when {
            selected -> Icon(BeamIcons.FavoriteFilled, null, Modifier.fillMaxSize(), tint = selectedColor)
            !enabled -> Icon(BeamIcons.FavoriteFilled, null, Modifier.fillMaxSize(), tint = palette.disabledContent)
            else -> {
                Icon(BeamIcons.FavoriteFilled, null, Modifier.fillMaxSize(), tint = palette.favoriteStarFill)
                Icon(BeamIcons.Favorite, null, Modifier.fillMaxSize(), tint = palette.favoriteStarOutline)
            }
        }
    }
}
