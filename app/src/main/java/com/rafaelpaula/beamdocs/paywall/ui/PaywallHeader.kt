package com.rafaelpaula.beamdocs.paywall.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamIconButton
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
internal fun PaywallTopBar(onCloseClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = BeamUi.space12),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.paywall_pro_title),
            style = BeamType.cardTitle,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        BeamIconButton(
            imageVector = BeamIcons.Close,
            contentDescription = stringResource(R.string.cd_paywall_close),
            onClick = onCloseClick
        )
    }
}

@Composable
internal fun PaywallHero(content: PaywallContent) {
    Card(
        colors = CardDefaults.cardColors(containerColor = BeamSurface.surface),
        shape = MaterialTheme.shapes.extraLarge,
        elevation = CardDefaults.cardElevation(defaultElevation = BeamElevation.raised),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(BeamUi.space20),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
        ) {
            PaywallContextChip(labelRes = content.contextLabelRes)
            Text(
                text = stringResource(content.titleRes),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(content.bodyRes),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            PaywallPurchaseNote()
        }
    }
}

@Composable
private fun PaywallContextChip(@StringRes labelRes: Int) {
    val palette = BeamColors.current
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = palette.secondaryCont,
        contentColor = palette.onSecondaryCont
    ) {
        Row(
            modifier = Modifier.padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = BeamIcons.Sparkle,
                contentDescription = null,
                modifier = Modifier.size(BeamUi.iconSm)
            )
            Spacer(Modifier.width(BeamUi.space8))
            Text(
                text = stringResource(labelRes),
                style = BeamType.chipLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PaywallPurchaseNote() {
    val palette = BeamColors.current
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = BeamIcons.Success,
            contentDescription = null,
            tint = palette.success,
            modifier = Modifier.size(BeamUi.iconMd)
        )
        Spacer(Modifier.width(BeamUi.space8))
        Text(
            text = stringResource(R.string.paywall_purchase_note),
            style = BeamType.cardMeta,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
    }
}
