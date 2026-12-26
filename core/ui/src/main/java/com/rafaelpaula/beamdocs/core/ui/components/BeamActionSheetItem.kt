package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSheetTokens

/**
 * One action of a bottom sheet (board B-Akcje). It spans the sheet and keeps its own side inset, so the
 * caller adds no horizontal padding. A dropdown menu uses [BeamMenuRow] instead.
 */
@Composable
fun BeamActionSheetItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isDestructive: Boolean = false
) {
    val palette = BeamColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = BeamSheetTokens.actionMinHeight)
            .clickable(onClick = onClick)
            .padding(horizontal = BeamSheetTokens.contentInset, vertical = BeamSheetTokens.rowPaddingVertical),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BeamSheetTokens.rowGap)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(BeamSheetTokens.actionIcon),
            tint = if (isDestructive) palette.error else palette.textSub
        )
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (isDestructive) palette.error else palette.text
        )
    }
}
