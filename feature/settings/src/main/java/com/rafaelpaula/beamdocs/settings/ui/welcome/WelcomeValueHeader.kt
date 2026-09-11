package com.rafaelpaula.beamdocs.settings.ui.welcome

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDocsWordmark
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * The title block. First run introduces the app under its wordmark; opened from Settings the screen
 * is the plan information page, so it carries that title and a close button instead.
 */
@Composable
internal fun WelcomeHeader(
    firstRun: Boolean,
    onClose: () -> Unit
) {
    if (firstRun) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            BeamDocsWordmark()
            WelcomeTitle(titleRes = R.string.welcome_value_title)
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
            verticalAlignment = Alignment.Top
        ) {
            WelcomeTitle(
                titleRes = R.string.welcome_value_settings_title,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = BeamIcons.Close,
                    contentDescription = stringResource(R.string.close),
                    tint = BeamColors.current.textSub
                )
            }
        }
    }
}

@Composable
private fun WelcomeTitle(
    titleRes: Int,
    modifier: Modifier = Modifier
) {
    Text(
        text = stringResource(titleRes),
        style = MaterialTheme.typography.headlineMedium,
        color = BeamColors.current.text,
        fontWeight = FontWeight.Bold,
        modifier = modifier.semantics { heading() }
    )
}

@Composable
internal fun WelcomeBenefitList(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
    ) {
        WelcomeBenefit.entries.forEach { benefit ->
            WelcomeBenefitRow(benefit = benefit)
        }
    }
}

/** One benefit, read by TalkBack as a single item. The icon only repeats the title, so it is silent. */
@Composable
private fun WelcomeBenefitRow(benefit: WelcomeBenefit) {
    val colors = BeamColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = benefit.icon(),
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(BeamUi.iconMd)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
        ) {
            Text(
                text = stringResource(benefit.titleRes),
                style = MaterialTheme.typography.titleMedium,
                color = colors.text,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(benefit.bodyRes),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSub
            )
        }
    }
}

private fun WelcomeBenefit.icon(): ImageVector = when (this) {
    WelcomeBenefit.ScanOrImport -> BeamIcons.Scan
    WelcomeBenefit.Organize -> BeamIcons.Search
    WelcomeBenefit.Local -> BeamIcons.Lock
}
