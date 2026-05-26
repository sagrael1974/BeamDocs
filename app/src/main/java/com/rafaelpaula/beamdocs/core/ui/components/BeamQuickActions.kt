package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import kotlin.math.min

data class BeamQuickAction(
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
    val style: BeamQuickActionStyle = BeamQuickActionStyle.Default,
    val enabled: Boolean = true
)

enum class BeamQuickActionStyle {
    Default,
    Emphasized,
    Destructive
}

@Composable
fun BeamQuickActions(
    actions: List<BeamQuickAction>,
    modifier: Modifier = Modifier,
    preferredColumns: Int = 4
) {
    if (actions.isEmpty()) return

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val columns = rememberBeamQuickActionColumns(
            actionCount = actions.size,
            maxWidthDp = maxWidth.value,
            preferredColumns = preferredColumns
        )

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            actions.chunked(columns).forEach { rowActions ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
                ) {
                    rowActions.forEach { action ->
                        BeamQuickActionButton(
                            action = action,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(columns - rowActions.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberBeamQuickActionColumns(
    actionCount: Int,
    maxWidthDp: Float,
    preferredColumns: Int
): Int {
    val fontScale = LocalDensity.current.fontScale
    val columns = when {
        actionCount <= 1 -> 1
        fontScale >= 1.7f -> 1
        fontScale >= 1.3f -> 2
        maxWidthDp < 320f -> 1
        maxWidthDp < 520f -> 2
        else -> preferredColumns
    }
    return min(columns, min(actionCount, preferredColumns)).coerceAtLeast(1)
}

@Composable
private fun BeamQuickActionButton(
    action: BeamQuickAction,
    modifier: Modifier = Modifier
) {
    val contentColor = action.style.contentColor()
    TextButton(
        onClick = action.onClick,
        enabled = action.enabled,
        modifier = modifier.heightIn(min = BeamUi.actionTileMinHeight),
        colors = ButtonDefaults.textButtonColors(contentColor = contentColor)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            Icon(
                imageVector = action.icon,
                contentDescription = null,
                modifier = Modifier.size(BeamUi.iconLg)
            )
            Text(
                text = action.label,
                style = BeamType.actionLabel,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun BeamQuickActionStyle.contentColor(): Color {
    return when (this) {
        BeamQuickActionStyle.Default -> MaterialTheme.colorScheme.onSurfaceVariant
        BeamQuickActionStyle.Emphasized -> MaterialTheme.colorScheme.primary
        BeamQuickActionStyle.Destructive -> MaterialTheme.colorScheme.error
    }
}
