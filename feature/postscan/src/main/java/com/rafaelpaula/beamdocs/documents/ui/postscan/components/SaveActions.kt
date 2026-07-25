package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val policy = BeamUi.adaptivePolicyFor(
            width = maxWidth,
            fontScale = LocalDensity.current.fontScale
        )
        if (policy.useStackedActionCta) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
            ) {
                SaveButton(
                    isNameValid = isNameValid,
                    isSaving = isSaving,
                    onSave = onSave,
                    modifier = Modifier.fillMaxWidth()
                )
                DiscardButton(
                    isSaving = isSaving,
                    onDiscard = onDiscard,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            return@BoxWithConstraints
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DiscardButton(
                isSaving = isSaving,
                onDiscard = onDiscard,
                modifier = Modifier.weight(0.46f)
            )
            SaveButton(
                isNameValid = isNameValid,
                isSaving = isSaving,
                onSave = onSave,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun DiscardButton(
    isSaving: Boolean,
    onDiscard: () -> Unit,
    modifier: Modifier = Modifier
) {
    TextButton(
        onClick = onDiscard,
        enabled = !isSaving,
        modifier = modifier.heightIn(min = BeamUi.minTouchTarget)
    ) {
        Text(
            text = stringResource(R.string.post_scan_action_discard),
            color = MaterialTheme.colorScheme.error,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun SaveButton(
    isNameValid: Boolean,
    isSaving: Boolean,
    onSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onSave,
        enabled = isNameValid && !isSaving,
        modifier = modifier.heightIn(min = BeamUi.minTouchTarget),
        shape = RoundedCornerShape(BeamRadius.pill)
    ) {
        if (isSaving) {
            CircularProgressIndicator(
                modifier = Modifier.size(BeamUi.iconMd),
                strokeWidth = BeamUi.borderThin * 2,
                color = MaterialTheme.colorScheme.onPrimary
            )
        } else {
            Icon(BeamIcons.Check, contentDescription = null)
        }
        Spacer(Modifier.width(BeamUi.space8))
        Text(
            text = stringResource(if (isSaving) R.string.saving else R.string.post_scan_save),
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}
