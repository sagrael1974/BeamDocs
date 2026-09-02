package com.rafaelpaula.beamdocs.paywall.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
internal fun PaywallBottomBar(
    @StringRes ctaRes: Int,
    onUnlockClick: () -> Unit,
    allowExtraFooterLine: Boolean
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = BeamSurface.background,
        shadowElevation = BeamUi.stickyBottomElevation
    ) {
        Column(
            modifier = Modifier.padding(vertical = BeamUi.space16),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space8),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Button(
                onClick = onUnlockClick,
                modifier = Modifier.fillMaxWidth().heightIn(min = BeamUi.buttonHeight),
                shape = MaterialTheme.shapes.extraLarge,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(
                    text = stringResource(ctaRes),
                    style = BeamType.buttonLabel,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = stringResource(R.string.paywall_footer_v6),
                style = BeamType.caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = if (allowExtraFooterLine) 3 else 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
