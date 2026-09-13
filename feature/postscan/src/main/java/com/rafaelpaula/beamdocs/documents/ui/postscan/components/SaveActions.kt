package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.layout.BeamLabelledBarLayout
import com.rafaelpaula.beamdocs.core.ui.layout.beamLabelledBarLayoutFor
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
internal fun SaveActions(
    isNameValid: Boolean,
    isSaving: Boolean = false,
    onSave: () -> Unit,
    onDiscard: () -> Unit
) {
    val labelWidths = rememberSaveActionLabelWidths()
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val policy = BeamUi.adaptivePolicyFor(
            width = maxWidth,
            fontScale = LocalDensity.current.fontScale
        )
        val stacked = postScanActionsStacked(
            policyStacksActions = policy.useStackedActionCta,
            rowWidth = maxWidth,
            discardLabelWidth = labelWidths.discard,
            saveLabelWidth = labelWidths.save
        )
        if (stacked) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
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
            // Equal geometry, unequal emphasis: Save carries the only filled
            // surface, Discard is legible red text on the canvas. Equal widths
            // are what keep Discard from reading as a second primary action.
            DiscardButton(
                isSaving = isSaving,
                onDiscard = onDiscard,
                modifier = Modifier.weight(1f)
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
    ) {
        Text(
            text = stringResource(if (isSaving) R.string.saving else R.string.post_scan_save),
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Save and Discard share one row only while both labels fit their half on a
 * single line. A wrapped label makes the two buttons unequal in height, so the
 * actions stack instead - the measured rule the navigation bar and the Detail
 * dock already use. The font-scale policy still stacks on its own.
 */
internal fun postScanActionsStacked(
    policyStacksActions: Boolean,
    rowWidth: Dp,
    discardLabelWidth: Dp,
    saveLabelWidth: Dp
): Boolean = policyStacksActions ||
    beamLabelledBarLayoutFor(
        barInnerWidth = rowWidth - BeamUi.space12,
        labelWidths = listOf(discardLabelWidth, saveLabelWidth),
        itemHorizontalPadding = SaveActionLabelPadding
    ) != BeamLabelledBarLayout.SingleRow

/** The filled button's horizontal content padding, the wider of the two buttons. */
private val SaveActionLabelPadding = BeamUi.space24

private data class SaveActionLabelWidths(val discard: Dp, val save: Dp)

/**
 * Measures the labels as the buttons draw them. Save is measured with its busy
 * label too, so the row does not flip to a stack while saving.
 */
@Composable
private fun rememberSaveActionLabelWidths(): SaveActionLabelWidths {
    val density = LocalDensity.current
    val style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
    val discard = stringResource(R.string.post_scan_action_discard)
    val save = stringResource(R.string.post_scan_save)
    val saving = stringResource(R.string.saving)
    val textMeasurer = rememberTextMeasurer()
    return remember(discard, save, saving, density, style) {
        fun widthOf(label: String): Dp = with(density) {
            textMeasurer.measure(
                text = AnnotatedString(label),
                style = style,
                maxLines = 1,
                softWrap = false
            ).size.width.toDp()
        }
        SaveActionLabelWidths(
            discard = widthOf(discard),
            save = maxOf(widthOf(save), widthOf(saving))
        )
    }
}
