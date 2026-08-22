package com.rafaelpaula.beamdocs.settings.ui.welcome

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/** One titled card of the Free/Pro comparison. The rows come from [welcomeFeatureSections]. */
@Composable
internal fun WelcomeFeatureSectionCard(
    section: WelcomeFeatureSection,
    modifier: Modifier = Modifier
) {
    val colors = BeamColors.current
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
    ) {
        Text(
            text = stringResource(section.titleRes),
            style = MaterialTheme.typography.titleSmall,
            color = colors.textMuted,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = BeamUi.space4)
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(BeamRadius.lg),
            color = colors.surface,
            border = BorderStroke(BeamUi.borderHairline, colors.borderSoft)
        ) {
            Column {
                section.rows.forEach { row ->
                    WelcomeFeatureRow(row = row)
                }
            }
        }
    }
}

@Composable
private fun WelcomeFeatureRow(row: WelcomeFeatureRow) {
    val colors = BeamColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.minTouchTarget)
            .padding(horizontal = BeamUi.space16, vertical = BeamUi.space10),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(row.labelRes),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.text,
            modifier = Modifier.weight(1f),
            maxLines = 3,
            overflow = TextOverflow.Clip
        )
        PlanAvailability(
            label = stringResource(row.freeRes),
            available = row.freeAvailable,
            contentDescription = stringResource(
                if (row.freeAvailable) {
                    R.string.welcome_value_cd_available_free
                } else {
                    R.string.welcome_value_cd_limited_free
                }
            )
        )
        PlanAvailability(
            label = stringResource(row.proRes),
            available = row.proAvailable,
            contentDescription = stringResource(R.string.welcome_value_cd_available_pro)
        )
    }
}

@Composable
private fun PlanAvailability(
    label: String,
    available: Boolean,
    contentDescription: String
) {
    val colors = BeamColors.current
    val tint = if (available) colors.primary else colors.textMuted
    Row(
        modifier = Modifier.semantics {
            this.contentDescription = contentDescription
        },
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space4),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = BeamIcons.Check,
            contentDescription = null,
            tint = tint,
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
