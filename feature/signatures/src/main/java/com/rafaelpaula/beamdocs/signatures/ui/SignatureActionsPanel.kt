package com.rafaelpaula.beamdocs.signatures.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * Docked bottom action bar for the in-place placement phase: Save (primary) +
 * Cancel, plus the "original stays unchanged" reassurance. Save is disabled until a
 * signature is placed and after a completed save (terminal).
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
            // Text, dates and check marks complement a signature, so Add appears with it.
            if (session.hasSignature && !session.state.saveCompleted) {
                SigningAddElementAction(
                    canAdd = session.state.canAddElement,
                    enabled = !session.state.isSaving,
                    onOpenTextDialog = session.elements.onOpenTextDialog,
                    onAddCheckMark = session.elements.onAddCheckMark,
                    modifier = Modifier.fillMaxWidth()
                )
            }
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
