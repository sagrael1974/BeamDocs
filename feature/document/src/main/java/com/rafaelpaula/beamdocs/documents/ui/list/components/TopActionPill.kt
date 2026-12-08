package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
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
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRootControls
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
 * The icon actions of the Dokumenty root header (S3-B2a, supersedes the bare icons of 2026-09-25 for
 * this header): each one a round [BeamRootControls.roundButtonSize] button on `surface`, no outline
 * and no shadow, with the icon in `iconPrimary`, [BeamRootControls.headerGap] apart.
 */
@Composable
internal fun TopActionPill(
    actions: List<TopActionPillAction>
) {
    if (actions.isEmpty()) return

    val palette = BeamColors.current
    val disabledIconColor = palette.iconPrimary.copy(alpha = BeamStateAlpha.DisabledContent)
    Row(
        horizontalArrangement = Arrangement.spacedBy(BeamRootControls.headerGap),
        verticalAlignment = Alignment.CenterVertically
    ) {
        actions.forEach { action ->
            IconButton(
                onClick = action.onClick,
                enabled = action.enabled,
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = palette.surface,
                    disabledContainerColor = palette.surface
                ),
                modifier = Modifier
                    .size(BeamRootControls.roundButtonSize)
                    .semantics {
                        role = Role.Button
                        action.stateDescription?.let { stateDescription = it }
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = action.icon,
                        contentDescription = action.contentDescription,
                        tint = if (action.enabled) palette.iconPrimary else disabledIconColor,
                        modifier = Modifier.size(BeamRootControls.roundButtonIcon)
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
