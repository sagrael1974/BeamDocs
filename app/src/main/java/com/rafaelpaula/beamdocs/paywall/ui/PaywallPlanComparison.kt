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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.ui.R as CoreUiR
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
internal fun PaywallTrustBlock() {
    val palette = BeamColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = palette.surfaceMuted,
        contentColor = palette.text
    ) {
        Column(
            modifier = Modifier.padding(BeamUi.space16),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            Text(
                text = stringResource(CoreUiR.string.paywall_trust_title),
                style = BeamType.cardTitle,
                fontWeight = FontWeight.SemiBold
            )
            Text(text = stringResource(CoreUiR.string.paywall_trust_body), style = BeamType.cardMeta)
        }
    }
}

@Composable
internal fun PaywallPlanComparison() {
    Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space12)) {
        Text(
            text = stringResource(CoreUiR.string.paywall_compare_title),
            style = BeamType.cardTitle,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold
        )
        PaywallPlanCard(
            titleRes = CoreUiR.string.paywall_free_title,
            subtitleRes = R.string.paywall_free_capacity,
            features = listOf(
                R.string.paywall_free_feature_all_tools,
                R.string.paywall_free_feature_organize,
                R.string.paywall_free_feature_smart,
                R.string.paywall_free_feature_sign,
                R.string.paywall_free_feature_private
            ),
            highlighted = false
        )
        PaywallPlanCard(
            titleRes = CoreUiR.string.paywall_pro_title,
            subtitleRes = R.string.paywall_pro_capacity,
            features = listOf(
                R.string.paywall_pro_feature_everything_in_free,
                R.string.paywall_pro_feature_unlimited_documents
            ),
            highlighted = true
        )
    }
}

@Composable
private fun PaywallPlanCard(
    @StringRes titleRes: Int,
    @StringRes subtitleRes: Int,
    features: List<Int>,
    highlighted: Boolean
) {
    val palette = BeamColors.current
    val containerColor = if (highlighted) palette.secondaryCont else BeamSurface.surface
    val contentColor = if (highlighted) palette.onSecondaryCont else MaterialTheme.colorScheme.onSurface
    Card(
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(BeamUi.space16),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(titleRes),
                    style = BeamType.cardTitle,
                    color = contentColor,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                if (highlighted) {
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = palette.secondary,
                        contentColor = palette.onSecondary
                    ) {
                        Text(
                            text = stringResource(CoreUiR.string.paywall_recommended),
                            style = BeamType.caption,
                            modifier = Modifier.padding(horizontal = BeamUi.space8, vertical = BeamUi.space4)
                        )
                    }
                }
            }
            Text(
                text = stringResource(subtitleRes),
                style = BeamType.cardMeta,
                color = if (highlighted) contentColor else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space8)) {
                features.forEach { featureRes ->
                    PaywallFeatureLine(textRes = featureRes, contentColor = contentColor)
                }
            }
        }
    }
}

@Composable
private fun PaywallFeatureLine(@StringRes textRes: Int, contentColor: Color) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Icon(
            imageVector = BeamIcons.Success,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(BeamUi.iconSm)
        )
        Spacer(Modifier.width(BeamUi.space8))
        Text(text = stringResource(textRes), style = BeamType.cardMeta, color = contentColor)
    }
}
