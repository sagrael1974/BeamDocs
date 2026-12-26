package com.rafaelpaula.beamdocs.signatures.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.SignatureSourceOption
import com.rafaelpaula.beamdocs.core.ui.components.SignatureSourceOptions
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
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
    Column(verticalArrangement = Arrangement.spacedBy(BeamUi.sheetContentSpacing)) {
        Text(
            text = stringResource(
                when {
                    !hasSignature -> R.string.add_signature_prompt
                    foundField -> R.string.signature_field_found
                    else -> R.string.signature_saved_locally
                }
            ),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = stringResource(
                if (hasSignature) R.string.signature_local_private_note else R.string.signature_first_time_body
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = BeamColors.current.textSub
        )
        SignatureSourceOptions(
            options = buildList {
                // Drawing is the zero-friction path (no paper, no camera), so it is the emphasized
                // one; when a signature is already saved, "use saved" is.
                add(
                    SignatureSourceOption(
                        icon = BeamIcons.Edit,
                        label = stringResource(R.string.signature_draw),
                        onClick = onDrawSignature,
                        emphasized = !hasSavedSignature
                    )
                )
                if (hasSavedSignature) {
                    add(
                        SignatureSourceOption(
                            icon = BeamIcons.Check,
                            label = stringResource(R.string.use_saved_signature),
                            onClick = onUseSavedSignature,
                            emphasized = true
                        )
                    )
                }
                // One stable label per action (Scan / Photo), matching the wording elsewhere: the
                // action is the same whether or not a signature is already placed.
                add(SignatureSourceOption(BeamIcons.Scan, stringResource(R.string.scan_signature), onScanSignature))
                add(SignatureSourceOption(BeamIcons.Import, stringResource(R.string.pick_signature), onPickSignature))
            }
        )
    }
}
