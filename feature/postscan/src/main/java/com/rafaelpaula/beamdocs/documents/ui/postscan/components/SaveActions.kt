package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
internal fun SaveActions(
    isNameValid: Boolean,
    isSaving: Boolean = false,
    onSave: () -> Unit,
    onDiscard: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(
            onClick = onDiscard,
            enabled = !isSaving,
            modifier = Modifier
                .weight(0.32f)
                .heightIn(min = BeamUi.minTouchTarget)
        ) {
            Text(
                text = stringResource(R.string.post_scan_action_discard),
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Button(
            onClick = onSave,
            enabled = isNameValid && !isSaving,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = BeamUi.minTouchTarget),
            shape = RoundedCornerShape(BeamRadius.pill)
        ) {
            if (isSaving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(BeamUi.iconMd),
                    strokeWidth = BeamUi.borderThin * 2,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            } else {
                Icon(Icons.Default.Save, contentDescription = null)
            }
            Spacer(Modifier.width(BeamUi.space8))
            Text(
                text = stringResource(if (isSaving) R.string.saving else R.string.post_scan_save),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
