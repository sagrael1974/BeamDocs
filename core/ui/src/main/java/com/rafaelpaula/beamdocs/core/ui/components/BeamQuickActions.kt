package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateLayer
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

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
        val policy = BeamUi.adaptivePolicyFor(
            width = maxWidth,
            height = maxHeight,
            fontScale = LocalDensity.current.fontScale
        )
        val columns = policy.actionColumns(
            actionCount = actions.size,
            preferredColumns = preferredColumns
        )

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            if (policy.useSingleColumnActions) {
                actions.forEach { action ->
                    BeamQuickActionListButton(
                        action = action,
                        policy = policy,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                actions.chunked(columns).forEach { rowActions ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
                    ) {
                        rowActions.forEach { action ->
                            BeamQuickActionTile(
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
}

@Composable
private fun BeamQuickActionListButton(
    action: BeamQuickAction,
    policy: BeamUi.AdaptivePolicy,
    modifier: Modifier = Modifier
) {
    BeamQuickActionSurface(
        action = action,
        modifier = modifier.heightIn(min = BeamUi.minTouchTarget)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.space16, vertical = BeamUi.space12),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = action.icon,
                contentDescription = null,
                modifier = Modifier.size(BeamUi.iconLg)
            )
            Spacer(Modifier.width(BeamUi.space12))
            Text(
                text = action.label,
                style = BeamType.actionLabel,
                fontWeight = FontWeight.SemiBold,
                maxLines = if (policy.allowFunctionalTextWrap) 3 else 2,
                overflow = TextOverflow.Clip
            )
        }
    }
}

@Composable
private fun BeamQuickActionTile(
    action: BeamQuickAction,
    modifier: Modifier = Modifier
) {
    BeamQuickActionSurface(
        action = action,
        modifier = modifier.heightIn(min = BeamUi.actionTileMinHeight)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.space8, vertical = BeamUi.space12),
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
                overflow = TextOverflow.Clip,
                textAlign = TextAlign.Center
            )
        }
    }
}


@Composable
private fun BeamQuickActionSurface(
    action: BeamQuickAction,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        onClick = action.onClick,
        enabled = action.enabled,
        modifier = modifier,
        shape = RoundedCornerShape(BeamRadius.md),
        color = action.style.containerColor(),
        contentColor = action.style.contentColor(action.enabled)
    ) {
        content()
    }
}

@Composable
private fun BeamQuickActionStyle.containerColor(): Color {
    val palette = BeamColors.current
    return when (this) {
        BeamQuickActionStyle.Default -> palette.actionDefaultContainer
        BeamQuickActionStyle.Emphasized -> palette.actionEmphasizedContainer
        BeamQuickActionStyle.Destructive -> palette.actionDestructiveContainer
    }
}

@Composable
private fun BeamQuickActionStyle.contentColor(enabled: Boolean): Color {
    val palette = BeamColors.current
    val stateLayer = BeamStateLayer.current
    val color = when (this) {
        BeamQuickActionStyle.Default -> MaterialTheme.colorScheme.onSurfaceVariant
        BeamQuickActionStyle.Emphasized -> MaterialTheme.colorScheme.primary
        BeamQuickActionStyle.Destructive -> MaterialTheme.colorScheme.error
    }
    return if (enabled) color else stateLayer.disabledContent
}
