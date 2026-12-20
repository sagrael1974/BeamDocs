package com.rafaelpaula.beamdocs.settings.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * Content, not a control. Explanatory blocks must not borrow the navigation-row shape: no ripple,
 * no [Role.Button], no chevron and no divider. TalkBack reads title and body as one node, and the
 * body is never truncated, so large font scales stay readable.
 */
@Composable
internal fun InformationalSettingsRow(
    icon: ImageVector,
    title: String,
    body: String
) {
    val palette = settingsPalette()
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val adaptivePolicy = BeamUi.adaptivePolicyFor(
            width = maxWidth,
            fontScale = LocalDensity.current.fontScale
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = BeamUi.space12)
                .semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
            ) {
                if (!adaptivePolicy.isVeryLargeFontScale) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = palette.iconSecondary,
                        modifier = Modifier.size(BeamUi.iconLg)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.text,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textMuted
            )
        }
    }
}

/** The trust line under the groups: a shield and one sentence (Options in B, P2: icon and type as the board). */
@Composable
internal fun SettingsTrustFooterLargeText() {
    val palette = settingsPalette()
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val adaptivePolicy = BeamUi.adaptivePolicyFor(
            width = maxWidth,
            fontScale = LocalDensity.current.fontScale
        )
        // One localized sentence: the old runtime concatenation produced calques and a separator
        // no locale could adapt.
        val footerText = stringResource(R.string.privacy_trust_footer)
        if (adaptivePolicy.useLargeTextRows) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = BeamUi.space12),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
            ) {
                Icon(
                    imageVector = BeamIcons.Policy,
                    contentDescription = null,
                    tint = palette.textSub,
                    modifier = Modifier.size(BeamUi.iconMd)
                )
                Text(
                    text = footerText,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textSub,
                    textAlign = TextAlign.Center,
                    maxLines = adaptivePolicy.supportingMaxLines,
                    overflow = TextOverflow.Clip
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = BeamUi.space12),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = BeamIcons.Policy,
                    contentDescription = null,
                    tint = palette.textSub,
                    modifier = Modifier.size(BeamUi.iconMd)
                )
                Spacer(Modifier.width(BeamUi.space8))
                Text(
                    text = footerText,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textSub,
                    maxLines = 2,
                    overflow = TextOverflow.Clip
                )
            }
        }
    }
}
