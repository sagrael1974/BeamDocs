package com.rafaelpaula.beamdocs.signatures.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamQuickAction
import com.rafaelpaula.beamdocs.core.ui.components.BeamQuickActionStyle
import com.rafaelpaula.beamdocs.core.ui.components.BeamQuickActions
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * Source-picker content (draw / saved / gallery / photo) for the body of the detail
 * screen's in-place source `BeamBottomSheet`. The host owns the sheet, and dismissing
 * it always returns to editing; this only renders the options. Each option reports
 * [onSourceChosen] first, so the sheet is gone before the dialog or picker it opens.
 */
@Composable
internal fun SignatureSourceSheetContent(
    session: SignDocumentSession,
    onSourceChosen: () -> Unit,
    modifier: Modifier = Modifier
) {
    fun chosen(source: () -> Unit): () -> Unit = {
        onSourceChosen()
        source()
    }
    Column(modifier = modifier) {
        SignatureSourcePanel(
            hasSignature = session.hasSignature,
            hasSavedSignature = session.state.hasSavedSignature,
            foundField = session.state.foundSignatureField,
            onDrawSignature = chosen(session.onDrawSignature),
            onUseSavedSignature = chosen(session.onUseSavedSignature),
            onScanSignature = chosen(session.onScanSignature),
            onPickSignature = chosen(session.onPickSignature)
        )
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
