package com.rafaelpaula.beamdocs.settings.ui.welcome

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/** States which plan the user is on right now, so the comparison above is not read as an offer. */
@Composable
internal fun WelcomePlanStatusPanel(
    isPro: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = BeamColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(BeamRadius.lg),
        color = colors.secondaryCont,
        border = BorderStroke(BeamUi.borderHairline, colors.secondary.copy(alpha = 0.42f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(BeamUi.space16),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                modifier = Modifier.size(BeamUi.space32),
                shape = CircleShape,
                color = colors.surface
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = BeamIcons.Sparkle,
                        contentDescription = null,
                        tint = colors.secondary,
                        modifier = Modifier.size(BeamUi.iconSm)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space4)) {
                Text(
                    text = stringResource(
                        if (isPro) {
                            R.string.welcome_value_status_pro_title
                        } else {
                            R.string.welcome_value_status_free_title
                        }
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.onSecondaryCont,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(
                        if (isPro) {
                            R.string.welcome_value_status_pro_body
                        } else {
                            R.string.welcome_value_status_free_body
                        }
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSecondaryCont
                )
            }
        }
    }
}
