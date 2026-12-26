package com.rafaelpaula.beamdocs.signatures.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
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
    val palette = BeamColors.current
    Row(
        modifier = modifier
            .signingCard()
            .clip(SigningCardShape)
            .clickable { onCheckedChange(!checked) }
            .heightIn(min = BeamUi.minTouchTarget)
            .padding(start = BeamUi.space4, end = BeamUi.space20),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(
                checkedColor = palette.primary,
                checkmarkColor = palette.onPrimary,
                uncheckedColor = palette.outlineStrong
            )
        )
        Spacer(Modifier.width(BeamUi.space4))
        Text(
            text = stringResource(R.string.signature_save_for_future),
            modifier = Modifier.padding(vertical = BeamUi.space6),
            style = MaterialTheme.typography.bodyMedium,
            color = palette.text
        )
    }
}
