package com.rafaelpaula.beamdocs.signatures.ui

import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.components.BeamQuickAction
import com.rafaelpaula.beamdocs.core.ui.components.BeamQuickActionStyle
import com.rafaelpaula.beamdocs.core.ui.components.BeamQuickActions

/**
 * Source-picker content (draw / saved / gallery / photo) for the body of a source
 * `BeamBottomSheet` — the detail screen's in-place sheet and the standalone signing
 * screen's sheet alike. The host owns the sheet and its "two-close rule" (dismiss =
 * exit signing when no signature yet, else back to placement); this only renders the
 * options.
 */
@Composable
internal fun SignatureSourceSheetContent(
    session: SignDocumentSession,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        SignatureSourcePanel(
            hasSignature = session.hasSignature,
            hasSavedSignature = session.state.hasSavedSignature,
            foundField = session.state.foundSignatureField,
            onDrawSignature = session.onDrawSignature,
            onUseSavedSignature = session.onUseSavedSignature,
            onScanSignature = session.onScanSignature,
            onPickSignature = session.onPickSignature
        )
    }
}

/**
 * Docked bottom action bar for the in-place placement phase: Save (primary) +
 * Cancel, plus the "original stays unchanged" reassurance. Save is disabled until a
 * signature is placed and after a completed save (terminal), matching the standalone
 * screen.
 */
@Composable
internal fun SignatureActionBar(
    session: SignDocumentSession,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    // Deliberately not BeamAdaptiveContent here: that fills max height, which would
    // starve the weight(1f) viewer above to zero. This bar must wrap its content
    // height so the shared document keeps the space. We still read the adaptive
    // policy for the stacked-CTA decision without filling.
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val policy = BeamUi.layoutFor(
            width = maxWidth,
            height = maxHeight,
            fontScale = LocalDensity.current.fontScale
        ).adaptivePolicy
        Column(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            if (session.state.canPromoteSignature) {
                SignaturePromoteToggle(
                    checked = session.state.promoteSignatureOnSave,
                    onCheckedChange = session.onSetPromoteOnSave,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            SignatureBottomActions(
                state = session.state,
                useStackedActions = policy.useStackedActionCta || policy.isLargeFontScale,
                onCancel = session.onCancel,
                onCancelSave = session.onCancelSave,
                onSave = session.onSave,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    BeamIcons.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(BeamUi.iconSm)
                )
                Spacer(Modifier.width(BeamUi.space8))
                Text(
                    text = stringResource(R.string.signing_trust_original_stays),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSub
                )
            }
        }
    }
}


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

@Composable
internal fun SignatureSourcePanel(
    hasSignature: Boolean,
    hasSavedSignature: Boolean,
    foundField: Boolean,
    onDrawSignature: () -> Unit,
    onUseSavedSignature: () -> Unit,
    onScanSignature: () -> Unit,
    onPickSignature: () -> Unit
) {
    val palette = BeamColors.current
    Surface(
        shape = RoundedCornerShape(BeamRadius.md),
        color = palette.actionDefaultContainer
    ) {
        Column(
            modifier = Modifier.padding(BeamUi.space16),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    BeamIcons.Signature,
                    contentDescription = null,
                    tint = if (hasSignature) palette.success else palette.secondary
                )
                Spacer(Modifier.width(BeamUi.space8))
                Text(
                    text = if (hasSignature) {
                        if (foundField) {
                            stringResource(R.string.signature_field_found)
                        } else {
                            stringResource(R.string.signature_saved_locally)
                        }
                    } else {
                        stringResource(R.string.add_signature_prompt)
                    },
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = if (hasSignature) {
                    stringResource(R.string.signature_local_private_note)
                } else {
                    stringResource(R.string.signature_first_time_body)
                },
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSub
            )

            BeamQuickActions(
                actions = buildList {
                    // Drawing is the zero-friction path (no paper, no camera), so it leads
                    // the empty state; when a signature is already saved, "use saved" leads.
                    add(
                        BeamQuickAction(
                            label = stringResource(R.string.signature_draw),
                            icon = BeamIcons.Edit,
                            onClick = onDrawSignature,
                            style = if (hasSavedSignature) {
                                BeamQuickActionStyle.Default
                            } else {
                                BeamQuickActionStyle.Emphasized
                            }
                        )
                    )
                    if (hasSavedSignature) {
                        add(
                            BeamQuickAction(
                                label = stringResource(R.string.use_saved_signature),
                                icon = BeamIcons.Check,
                                onClick = onUseSavedSignature,
                                style = BeamQuickActionStyle.Emphasized
                            )
                        )
                    }
                    add(
                        BeamQuickAction(
                            // One stable label per action (Scan / Photo), matching the
                            // wording elsewhere — the action is the same whether or not a
                            // signature is already placed.
                            label = stringResource(R.string.scan_signature),
                            icon = BeamIcons.Scan,
                            onClick = onScanSignature,
                            style = BeamQuickActionStyle.Default
                        )
                    )
                    add(
                        BeamQuickAction(
                            label = stringResource(R.string.pick_signature),
                            icon = BeamIcons.Import,
                            onClick = onPickSignature
                        )
                    )
                }
            )
        }
    }
}
