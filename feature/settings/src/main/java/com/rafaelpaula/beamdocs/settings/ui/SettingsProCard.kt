package com.rafaelpaula.beamdocs.settings.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
internal fun SettingsProCard(
    adaptivePolicy: BeamUi.AdaptivePolicy,
    onUpgradeClick: () -> Unit
) {
    val palette = settingsPalette()
    val stackCta = adaptivePolicy.isLargeFontScale ||
        adaptivePolicy.widthClass == BeamUi.WidthClass.Compact
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onUpgradeClick),
        // The same group surface and outline as the sections below; the Pro pair on the icon and
        // the filled action are what mark it. Copy, action and behaviour are unchanged.
        shape = RoundedCornerShape(BeamRadius.lg),
        color = BeamSurface.groupContainer,
        border = BeamSurface.groupBorder
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = BeamUi.settingsProCardPadding,
                vertical = BeamUi.space12
            ),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(BeamUi.settingsProCardRowSpacing)
            ) {
                Surface(
                    modifier = Modifier.size(BeamUi.settingsRowIconContainer),
                    shape = RoundedCornerShape(BeamRadius.md),
                    color = palette.proCont
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = BeamIcons.Sparkle,
                            contentDescription = null,
                            tint = palette.onPro,
                            modifier = Modifier.size(BeamUi.iconMd)
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
                ) {
                    Text(
                        text = stringResource(R.string.premium_free),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.pro,
                        fontWeight = FontWeight.Bold,
                        maxLines = if (adaptivePolicy.allowFunctionalTextWrap) 2 else 1,
                        overflow = TextOverflow.Clip
                    )
                    Text(
                        text = stringResource(R.string.upgrade_to_pro),
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.text,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Clip
                    )
                    Text(
                        text = stringResource(R.string.upgrade_to_pro_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSub,
                        maxLines = if (adaptivePolicy.isVeryLargeFontScale) 4 else 3,
                        overflow = TextOverflow.Clip
                    )
                }
                if (!stackCta) {
                    SettingsProCta(palette = palette)
                }
            }
            if (stackCta) {
                SettingsProCta(
                    palette = palette,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

    }
}

@Composable
private fun SettingsProCta(
    palette: SettingsPalette,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(BeamRadius.pill),
        color = palette.primary,
        modifier = modifier.heightIn(min = BeamUi.settingsProCtaMinHeight)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = stringResource(R.string.upsell_snackbar_action),
                style = MaterialTheme.typography.labelLarge,
                color = palette.onPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Clip
            )
        }
    }
}
