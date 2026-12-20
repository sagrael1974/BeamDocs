package com.rafaelpaula.beamdocs.settings.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * A heading that shows or hides the content under it.
 *
 * It owns what every Settings disclosure has to say the same way: a button role, the expanded or
 * collapsed state for TalkBack, a 48 dp target and the chevron. The caller draws the label, because
 * a page-level list and a section heading sit at different text levels. Toggling only changes what
 * is shown; it never starts, stops or completes anything. With [chevronOnDisc] the chevron sits in a
 * 48 dp round disc of the group inset fill (the backup card's expand control, B1); the disc is
 * decoration only, the whole row stays the one toggle.
 */
@Composable
internal fun SettingsDisclosureToggle(
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    chevronOnDisc: Boolean = false,
    label: @Composable RowScope.() -> Unit
) {
    val colors = BeamColors.current
    val state = stringResource(
        if (expanded) R.string.settings_disclosure_expanded else R.string.settings_disclosure_collapsed
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.minTouchTarget)
            .clip(RoundedCornerShape(BeamRadius.lg))
            .clickable(role = Role.Button, onClick = onToggle)
            .semantics { stateDescription = state }
            .padding(horizontal = BeamUi.space4),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
        verticalAlignment = Alignment.CenterVertically
    ) {
        label()
        val chevron = @Composable {
            Icon(
                imageVector = if (expanded) BeamIcons.ChevronUp else BeamIcons.ChevronDown,
                contentDescription = null,
                tint = colors.textSub,
                modifier = Modifier.size(BeamUi.iconMd)
            )
        }
        if (chevronOnDisc) {
            Box(
                modifier = Modifier
                    .size(BeamUi.settingsDisclosureDisc)
                    .background(color = BeamSurface.groupInset, shape = CircleShape),
                contentAlignment = Alignment.Center
            ) { chevron() }
        } else {
            chevron()
        }
    }
}
