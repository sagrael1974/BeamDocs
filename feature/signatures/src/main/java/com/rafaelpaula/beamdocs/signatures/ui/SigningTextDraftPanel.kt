package com.rafaelpaula.beamdocs.signatures.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDialogAction
import com.rafaelpaula.beamdocs.core.ui.components.BeamDialogFieldInput
import com.rafaelpaula.beamdocs.core.ui.components.BeamDialogTextField
import com.rafaelpaula.beamdocs.core.ui.components.BeamNeutralConfirmButton
import com.rafaelpaula.beamdocs.core.ui.components.BeamNeutralOutlinedButton
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampSpec

/**
 * The card with the text field above the keyboard while a text or date is typed. It takes the place
 * of the context row and the tools, so the page above keeps as much room as the keyboard
 * leaves. Done (or the keyboard's Done) applies the text to the session and saves nothing;
 * Cancel gives up only this field. The page shows the text in place while it is typed.
 *
 * The field keeps its own cursor; the session holds the text, so a rotation reopens the field
 * with what was typed. It declares no autofill hints, and it sits in the activity's secure
 * window like the rest of the editor.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SigningTextDraftPanel(
    draft: SigningTextDraft,
    actions: SigningTextDraftActions,
    modifier: Modifier = Modifier
) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var value by remember(draft.target) {
        mutableStateOf(TextFieldValue(draft.text, TextRange(draft.text.length)))
    }
    val canApply = SigningTextDraft.canApply(value.text)
    val apply = {
        if (canApply) {
            keyboard?.hide()
            actions.onApply()
        }
    }
    LaunchedEffect(draft.target) {
        focusRequester.requestFocus()
        keyboard?.show()
    }

    Column(
        // The room under the card keeps its edge and its shadow off the keyboard.
        modifier = modifier
            .testTag(SigningTextDraftPanelTag)
            .padding(bottom = BeamUi.space8)
            .signingCard()
            .padding(horizontal = BeamUi.space16, vertical = BeamUi.space12)
    ) {
        Text(
            text = stringResource(draftTitle(draft)),
            style = MaterialTheme.typography.titleSmall,
            color = BeamColors.current.text,
            modifier = Modifier.semantics { heading() }
        )
        BeamDialogTextField(
            value = value,
            onValueChange = { next ->
                val capped = TextStampSpec.capLength(next.text)
                value = if (capped == next.text) next else TextFieldValue(capped, TextRange(capped.length))
                actions.onTextChange(capped)
            },
            label = stringResource(R.string.stamp_dialog_field),
            input = BeamDialogFieldInput(
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { apply() }),
                // The heading right above names the field; a second line would cost the page its height.
                showsLabel = false
            ),
            modifier = Modifier
                .padding(top = BeamUi.space6, bottom = BeamUi.space8)
                .focusRequester(focusRequester)
        )
        // Side by side while both labels fit whole; at large text Done goes under Cancel.
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space8, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            BeamNeutralOutlinedButton(
                label = stringResource(R.string.cancel),
                onClick = {
                    keyboard?.hide()
                    actions.onCancel()
                },
                minHeight = BeamUi.minTouchTarget
            )
            BeamNeutralConfirmButton(
                action = BeamDialogAction(stringResource(R.string.fill_sign_done), apply, enabled = canApply),
                minHeight = BeamUi.minTouchTarget
            )
        }
    }
}

private fun draftTitle(draft: SigningTextDraft): Int = when {
    draft.target is SigningTextDraft.Target.Existing -> R.string.stamp_dialog_edit_title
    draft.kind == TextStampKind.Date -> R.string.stamp_dialog_date_title
    else -> R.string.stamp_dialog_text_title
}

internal const val SigningTextDraftPanelTag = "signing_text_draft_panel"
