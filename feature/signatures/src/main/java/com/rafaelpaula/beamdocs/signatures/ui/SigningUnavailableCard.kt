package com.rafaelpaula.beamdocs.signatures.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.signatures.domain.model.SigningUnavailableReason

/**
 * Why this document cannot be signed, in place of Save and Cancel. It is decided
 * from the document before anything is placed, so the user never positions a
 * signature for a save that is bound to fail. [onBack] leaves signing.
 */
@Composable
internal fun SigningUnavailableCard(
    reason: SigningUnavailableReason,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val title = when (reason) {
        is SigningUnavailableReason.TooManyPages ->
            stringResource(R.string.signature_unavailable_too_many_pages_title)
        SigningUnavailableReason.TooLarge ->
            stringResource(R.string.signature_unavailable_too_large_title)
        SigningUnavailableReason.Unreadable ->
            stringResource(R.string.signature_preview_unavailable_title)
    }
    val body = when (reason) {
        is SigningUnavailableReason.TooManyPages ->
            pluralStringResource(
                R.plurals.signature_unavailable_too_many_pages_body,
                reason.actual,
                reason.actual,
                reason.limit
            )
        SigningUnavailableReason.TooLarge ->
            stringResource(R.string.signature_unavailable_too_large_body)
        SigningUnavailableReason.Unreadable ->
            stringResource(R.string.signature_preview_unavailable_body)
    }

    Surface(
        shape = RoundedCornerShape(BeamRadius.md),
        color = BeamColors.current.dangerCont,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(BeamUi.space20),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                textAlign = TextAlign.Center
            )
            Button(onClick = onBack) {
                Text(stringResource(R.string.back))
            }
        }
    }
}
