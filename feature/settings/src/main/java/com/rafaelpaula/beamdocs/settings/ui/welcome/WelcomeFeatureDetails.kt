package com.rafaelpaula.beamdocs.settings.ui.welcome

import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * The labelled disclosure in front of the full feature list. It only shows or hides the list;
 * expanding it completes nothing, so first run still ends only on the explicit Continue.
 */
@Composable
internal fun WelcomeDetailsToggle(
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = BeamColors.current
    val state = stringResource(
        if (expanded) R.string.welcome_value_details_expanded else R.string.welcome_value_details_collapsed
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
        Text(
            text = stringResource(R.string.welcome_value_details_toggle),
            style = MaterialTheme.typography.titleMedium,
            color = colors.text,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = if (expanded) BeamIcons.ChevronUp else BeamIcons.ChevronDown,
            contentDescription = null,
            tint = colors.textSub,
            modifier = Modifier.size(BeamUi.iconMd)
        )
    }
}

/** One group of the feature list. Every feature is in both plans, so a row is just its name. */
@Composable
internal fun WelcomeFeatureSectionList(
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
            color = colors.textSub,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .padding(horizontal = BeamUi.space4)
                .semantics { heading() }
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(BeamRadius.lg),
            color = colors.surfaceLow
        ) {
            Column(modifier = Modifier.padding(vertical = BeamUi.space8)) {
                section.featureRes.forEach { featureRes ->
                    Text(
                        text = stringResource(featureRes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.text,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = BeamUi.space16, vertical = BeamUi.space8)
                    )
                }
            }
        }
    }
}
