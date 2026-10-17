package com.rafaelpaula.beamdocs.signatures.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * Cancel and Save: side by side while both labels fit their share of the row
 * ([signatureActionsFitOneRow]), stacked when one would wrap or when
 * [useStackedActions] - the adaptive font-scale policy - asks for it. The row width
 * is measured here, inside whatever margins the host put around the bar.
 */
@Composable
internal fun SignatureBottomActions(
    state: SignDocumentUiState,
    useStackedActions: Boolean,
    onCancel: () -> Unit,
    onCancelSave: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    // While saving, the Cancel button aborts the in-flight save instead of navigating
    // back — so a long save is always cancellable, and stays enabled.
    val cancelClick = if (state.isSaving) onCancelSave else onCancel
    val labelWidths = rememberSignatureActionLabelWidths()
    BoxWithConstraints(modifier = modifier) {
        val stacked = useStackedActions || !signatureActionsFitOneRow(
            rowWidth = maxWidth,
            cancelLabelWidth = labelWidths.cancel,
            saveContentWidth = labelWidths.saveContent
        )
        if (stacked) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
            ) {
                SignatureSaveButton(
                    state = state,
                    onSave = onSave,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = cancelClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = BeamUi.minTouchTarget),
                    shape = RoundedCornerShape(BeamUi.dialogButtonRadius)
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SignatureActionRowGap)
            ) {
                OutlinedButton(
                    onClick = cancelClick,
                    modifier = Modifier
                        .weight(SignatureCancelActionWeight.toFloat())
                        .heightIn(min = BeamUi.minTouchTarget),
                    shape = RoundedCornerShape(BeamUi.dialogButtonRadius)
                ) {
                    Text(stringResource(R.string.cancel))
                }
                SignatureSaveButton(
                    state = state,
                    onSave = onSave,
                    modifier = Modifier.weight(SignatureSaveActionWeight.toFloat())
                )
            }
        }
    }
}

private data class SignatureActionLabelWidths(val cancel: Dp, val saveContent: Dp)

/**
 * Measures the labels as the buttons draw them. Save's content is its icon, the
 * gap and the label, and the label does not change while saving - only the icon
 * turns into a spinner of the same size - so the row cannot flip mid-save.
 */
@Composable
private fun rememberSignatureActionLabelWidths(): SignatureActionLabelWidths {
    val density = LocalDensity.current
    val style = MaterialTheme.typography.labelLarge
    val cancel = stringResource(R.string.cancel)
    val save = stringResource(R.string.save_signed_copy)
    val textMeasurer = rememberTextMeasurer()
    return remember(cancel, save, density, style) {
        fun widthOf(label: String): Dp = with(density) {
            textMeasurer.measure(
                text = AnnotatedString(label),
                style = style,
                maxLines = 1,
                softWrap = false
            ).size.width.toDp()
        }
        SignatureActionLabelWidths(
            cancel = widthOf(cancel),
            saveContent = BeamUi.signatureActionIconSize + BeamUi.space8 + widthOf(save)
        )
    }
}
