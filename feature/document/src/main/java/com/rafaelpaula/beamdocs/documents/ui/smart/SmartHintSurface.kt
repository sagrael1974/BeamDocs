package com.rafaelpaula.beamdocs.documents.ui.smart

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
fun SmartHintSurface(
    primaryText: String,
    secondaryText: String?,
    actionLabel: String?,
    onAction: (() -> Unit)?,
    icon: ImageVector = Icons.Default.AutoAwesome
) {
    val palette = BeamColors.current
    Surface(
        color = palette.primary.copy(alpha = 0.06f),
        shape = RoundedCornerShape(BeamRadius.md),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = BeamUi.smartHintCompactPaddingHorizontal,
                    vertical = BeamUi.smartHintCompactPaddingVertical
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.primary,
                modifier = Modifier.size(BeamUi.smartHintCompactIconSize)
            )
            Spacer(Modifier.width(BeamUi.smartHintCompactPaddingHorizontal))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = primaryText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!secondaryText.isNullOrBlank()) {
                    Text(
                        text = secondaryText,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.width(BeamUi.smartHintCompactPaddingVertical))
                TextButton(
                    onClick = onAction,
                    contentPadding = PaddingValues(
                        horizontal = BeamUi.space8,
                        vertical = BeamUi.space4
                    ),
                    modifier = Modifier.heightIn(min = BeamUi.smartHintCompactActionMinHeight)
                ) {
                    Text(actionLabel, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
