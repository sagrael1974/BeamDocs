package com.rafaelpaula.beamdocs.signatures.ui

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.signatures.domain.model.StampLimits
import com.rafaelpaula.beamdocs.signing.ui.SigningAddKind

/**
 * The editor's word on the session, above the host's tool bar: what the selected
 * element offers, the "keep this signature" opt-in while a one-off is active, and why
 * the tools are off once [StampLimits] is reached. With nothing to say it is empty.
 * While a text is typed it is the keyboard field instead, and the host hides its tools.
 * Close, Save and the tools are the host's chrome, so none of them is here.
 */
@Composable
internal fun SigningContextRow(
    session: SignDocumentSession,
    onChangeSignature: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state = session.state
    state.textDraft?.let { draft ->
        SigningTextDraftPanel(draft = draft, actions = session.elements.textDraft, modifier = modifier)
        return
    }
    val selected = state.elements.firstOrNull { it.id == state.selectedElementId }
    val limitReached = !state.isLoading && state.opened != null && !state.canAddElement && state.armedTool == null
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
    ) {
        if (selected != null && !state.isSaving && !state.saveCompleted) {
            SigningSelectionRow(
                element = selected,
                reach = SigningElementsReducer.resizeReach(selected, state.currentPageAspectRatio),
                elements = session.elements,
                onChangeSignature = onChangeSignature,
                modifier = Modifier.fillMaxWidth()
            )
        }
        state.armedTool?.let { armed -> SigningContextNote(text = armedToolPrompt(armed)) }
        if (state.canPromoteSignature) {
            SignaturePromoteToggle(
                checked = state.promoteSignatureOnSave,
                onCheckedChange = session.onSetPromoteOnSave,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (limitReached) {
            SigningContextNote(
                text = stringResource(
                    R.string.stamp_limit_reached,
                    StampLimits.MAX_ADDED_PER_PAGE,
                    StampLimits.MAX_ADDED_PER_DOCUMENT
                )
            )
        }
    }
}

/** Where the armed tool adds: the page and the context row say the same. */
@Composable
internal fun armedToolPrompt(kind: SigningAddKind): String = stringResource(
    when (kind) {
        SigningAddKind.Text -> R.string.fill_sign_hint_text
        SigningAddKind.Date -> R.string.fill_sign_hint_date
        SigningAddKind.CheckMark -> R.string.fill_sign_hint_check
    }
)

@Composable
private fun SigningContextNote(text: String) {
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
            text = text,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = BeamColors.current.textSub
        )
    }
}
