package com.rafaelpaula.beamdocs.signatures.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
internal fun SignatureSaveButton(
    state: SignDocumentUiState,
    onSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onSave,
        enabled = state.signaturePreview != null && state.pageCount > 0 &&
            !state.isSaving && !state.saveCompleted,
        modifier = modifier.heightIn(min = BeamUi.minTouchTarget),
        shape = RoundedCornerShape(BeamUi.dialogButtonRadius)
    ) {
        if (state.isSaving) {
            CircularProgressIndicator(
                modifier = Modifier.size(BeamUi.signatureActionIconSize),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary
            )
        } else {
            Icon(BeamIcons.Check, contentDescription = null, modifier = Modifier.size(BeamUi.signatureActionIconSize))
        }
        Spacer(Modifier.width(BeamUi.space8))
        Text(stringResource(R.string.save_signed_copy))
    }
}
