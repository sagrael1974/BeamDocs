package com.rafaelpaula.beamdocs.signatures.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * Placement-phase opt-in to keep the active one-off signature as the saved default.
 * Shown only while a promotable transient is active ([SignDocumentUiState.canPromoteSignature]);
 * the choice is applied when the signed copy is saved. This replaces the old post-save
 * dialog affordance — the decision now lives where the signature is placed.
 */
@Composable
internal fun SignaturePromoteToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(BeamRadius.md))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = BeamUi.space4, horizontal = BeamUi.space4),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Spacer(Modifier.width(BeamUi.space8))
        Text(
            text = stringResource(R.string.signature_save_for_future),
            style = MaterialTheme.typography.bodyMedium,
            color = BeamColors.current.text
        )
    }
}
