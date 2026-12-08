package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRootControls

/**
 * Label and count of one option (a segment or a chip) as two texts, both visible to tests: the
 * option's own `contentDescription` is the one phrase a screen reader gets. When the pair does not
 * fit one line the count stacks under the label; neither is clipped or ellipsized.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OptionLabelAndCount(
    label: String,
    count: Int?,
    labelStyle: TextStyle,
    labelColor: Color,
    countColor: Color,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(BeamRootControls.optionCountGap, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.Center,
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = labelStyle, color = labelColor)
        if (count != null) {
            Text(text = count.toString(), style = BeamRootControls.optionCount, color = countColor)
        }
    }
}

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
