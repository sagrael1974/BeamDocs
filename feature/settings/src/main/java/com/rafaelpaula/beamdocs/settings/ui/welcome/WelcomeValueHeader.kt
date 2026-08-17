package com.rafaelpaula.beamdocs.settings.ui.welcome

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * The title block. The caller resolves the title, because it is the caller that knows whether the
 * screen opened on first run or from Settings; the close affordance is absent on first run.
 */
@Composable
internal fun WelcomeHero(
    titleRes: Int,
    onClose: (() -> Unit)?
) {
    val colors = BeamColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space16),
        verticalAlignment = Alignment.Top
    ) {
        Surface(
            modifier = Modifier.size(BeamUi.space48),
            shape = RoundedCornerShape(BeamRadius.lg),
            color = colors.primaryCont
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = BeamIcons.Document,
                    contentDescription = null,
                    tint = colors.onPrimaryCont,
                    modifier = Modifier.size(BeamUi.iconLg)
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.headlineMedium,
                color = colors.text,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = stringResource(R.string.welcome_value_body),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textSub
            )
        }
        if (onClose != null) {
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = BeamIcons.Close,
                    contentDescription = stringResource(R.string.close),
                    tint = colors.textSub
                )
            }
        }
    }
}

/** The three privacy claims the app can keep without an account, wrapping at large font scales. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WelcomeTrustChips(modifier: Modifier = Modifier) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
    ) {
        WelcomeTrustChip(
            icon = BeamIcons.Lock,
            label = stringResource(R.string.welcome_value_chip_no_account)
        )
        WelcomeTrustChip(
            icon = BeamIcons.Document,
            label = stringResource(R.string.welcome_value_chip_local_device)
        )
        WelcomeTrustChip(
            icon = BeamIcons.Backup,
            label = stringResource(R.string.welcome_value_chip_encrypted_storage)
        )
    }
}

@Composable
private fun WelcomeTrustChip(
    icon: ImageVector,
    label: String
) {
    val colors = BeamColors.current
    Surface(
        shape = RoundedCornerShape(BeamRadius.pill),
        color = colors.surfaceMuted,
        border = BorderStroke(BeamUi.borderHairline, colors.borderSoft)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space6),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.textSub,
                modifier = Modifier.size(BeamUi.iconSm)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSub,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Clip
            )
        }
    }
}

@Composable
internal fun WelcomePrivacyPanel(modifier: Modifier = Modifier) {
    val colors = BeamColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(BeamRadius.xl),
        color = colors.surface,
        border = BorderStroke(BeamUi.borderHairline, colors.borderSoft)
    ) {
        Row(
            modifier = Modifier.padding(BeamUi.space16),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = BeamIcons.Lock,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(BeamUi.iconMd)
            )
            Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space4)) {
                Text(
                    text = stringResource(R.string.welcome_value_privacy_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.text,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.welcome_value_privacy_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSub
                )
            }
        }
    }
}
