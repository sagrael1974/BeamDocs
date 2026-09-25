package com.rafaelpaula.beamdocs.documents.ui.postscan.sheets

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors

@Composable
internal fun PostScanSmartFolderOptionRow(
    label: String,
    supportingText: String?,
    icon: ImageVector,
    selected: Boolean,
    colors: ListItemColors,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val palette = BeamColors.current
    Surface(
        modifier = Modifier.fillMaxWidth().semantics { this.selected = selected },
        onClick = onClick,
        enabled = enabled,
        color = if (selected) palette.secondaryCont else Color.Transparent
    ) {
        ListItem(
            headlineContent = {
                Text(
                    text = label,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                )
            },
            // The sheet scrolls as a whole, so an option's explanation wraps in
            // full instead of being cut at large text or in a narrow window.
            supportingContent = supportingText?.let { value -> { Text(text = value) } },
            leadingContent = {
                Icon(icon, contentDescription = null, tint = if (selected) palette.secondary else palette.textSub)
            },
            trailingContent = {
                RadioButton(selected = selected, onClick = onClick, enabled = enabled)
            },
            colors = colors
        )
    }
}
