package com.rafaelpaula.beamdocs.settings.ui.welcome

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * The one place the plans are compared. They differ only in capacity, so the comparison is the two
 * limits, and [isPro] states which plan is active so the comparison is not read as an offer.
 */
@Composable
internal fun WelcomePlanComparison(
    isPro: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = BeamColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(BeamRadius.lg),
        color = colors.surfaceLow
    ) {
        Column(
            modifier = Modifier.padding(BeamUi.space16),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            Text(
                text = stringResource(R.string.welcome_value_feature_saved_documents),
                style = MaterialTheme.typography.titleMedium,
                color = colors.text,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = stringResource(R.string.welcome_value_plans_caption),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSub
            )
            welcomePlanCapacities().forEach { capacity ->
                PlanCapacityRow(capacity = capacity)
            }
            Text(
                text = stringResource(
                    if (isPro) {
                        R.string.welcome_value_status_pro_title
                    } else {
                        R.string.welcome_value_status_free_title
                    }
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSub,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

/** Plan and limit are one fact, so TalkBack reads them together. */
@Composable
private fun PlanCapacityRow(capacity: WelcomePlanCapacity) {
    val colors = BeamColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(capacity.planRes),
            style = MaterialTheme.typography.bodyLarge,
            color = colors.text,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = stringResource(capacity.limitRes),
            style = MaterialTheme.typography.bodyLarge,
            color = colors.text,
            textAlign = TextAlign.End
        )
    }
}
