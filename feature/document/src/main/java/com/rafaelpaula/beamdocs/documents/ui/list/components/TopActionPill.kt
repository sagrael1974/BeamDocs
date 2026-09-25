package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateAlpha
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * One icon action inside [TopActionPill]. Screens declare which actions they expose,
 * so the pill has no per-screen knowledge of import, search or filter.
 */
@Immutable
internal data class TopActionPillAction(
    val icon: ImageVector,
    val contentDescription: String,
    val enabled: Boolean = true,
    /** Sage dot marking that the action currently deviates from its default state. */
    val showActiveDot: Boolean = false,
    /** TalkBack equivalent of [showActiveDot]; the dot itself stays out of semantics. */
    val stateDescription: String? = null,
    val onClick: () -> Unit
)

/**
 * [Pill] groups the actions on a shared tonal capsule. [Bare] drops the capsule and keeps the
 * same padding, so the buttons sit where they would on the pill and keep their 48 dp targets.
 */
internal enum class TopActionPillPresentation { Pill, Bare }

@Composable
internal fun TopActionPill(
    actions: List<TopActionPillAction>,
    presentation: TopActionPillPresentation = TopActionPillPresentation.Pill
) {
    if (actions.isEmpty()) return

    val palette = BeamColors.current
    val iconColor = palette.textSub
    val disabledIconColor = iconColor.copy(alpha = BeamStateAlpha.DisabledContent)
    val capsule = if (presentation == TopActionPillPresentation.Pill) {
        Modifier
            .clip(RoundedCornerShape(BeamRadius.pill))
            .background(if (palette.isDark) palette.surfaceMuted else palette.surfaceHigh)
    } else {
        Modifier
    }
    Row(
        modifier = capsule.padding(horizontal = BeamUi.space4, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        actions.forEach { action ->
            IconButton(
                onClick = action.onClick,
                enabled = action.enabled,
                modifier = Modifier
                    .size(BeamUi.minTouchTarget)
                    .semantics {
                        role = Role.Button
                        action.stateDescription?.let { stateDescription = it }
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = action.icon,
                        contentDescription = action.contentDescription,
                        tint = if (action.enabled) iconColor else disabledIconColor,
                        modifier = Modifier.size(BeamUi.iconMd)
                    )
                    if (action.showActiveDot) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(
                                    x = BeamUi.attentionDotOffset,
                                    y = -BeamUi.attentionDotOffset
                                )
                                .size(BeamUi.attentionDot)
                                .clip(RoundedCornerShape(BeamRadius.pill))
                                .background(palette.primary)
                                .clearAndSetSemantics {}
                        )
                    }
                }
            }
        }
    }
}
