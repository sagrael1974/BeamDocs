package com.rafaelpaula.beamdocs.paywall.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi.WidthClass

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PaywallValueGrid(benefits: List<PaywallBenefit>, widthClass: WidthClass) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space12),
        maxItemsInEachRow = if (widthClass == WidthClass.Compact) 1 else 2
    ) {
        benefits.forEach { benefit ->
            PaywallValueCard(
                benefit = benefit,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = BeamUi.listRowMinHeight)
            )
        }
    }
}

@Composable
private fun PaywallValueCard(benefit: PaywallBenefit, modifier: Modifier = Modifier) {
    val palette = BeamColors.current
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = BeamSurface.surfaceRaised),
        shape = MaterialTheme.shapes.large
    ) {
        Row(
            modifier = Modifier.padding(BeamUi.space16),
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = palette.secondaryCont,
                contentColor = palette.onSecondaryCont
            ) {
                Icon(
                    imageVector = benefit.kind.icon,
                    contentDescription = null,
                    modifier = Modifier.padding(BeamUi.space8).size(BeamUi.iconMd)
                )
            }
            Spacer(Modifier.width(BeamUi.space12))
            Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space4)) {
                Text(
                    text = stringResource(benefit.titleRes),
                    style = BeamType.cardTitle,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(benefit.bodyRes),
                    style = BeamType.cardMeta,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
