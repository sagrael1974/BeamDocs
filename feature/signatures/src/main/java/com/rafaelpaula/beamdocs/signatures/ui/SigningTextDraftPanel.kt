package com.rafaelpaula.beamdocs.signatures.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampSpec

/**
 * The text field docked above the keyboard while a text or date is typed. It takes the place
 * of the context row and the tools, so the page above keeps as much room as the keyboard
 * leaves. Done (or the keyboard's Done) applies the text to the session and saves nothing;
 * Cancel gives up only this field. The page shows the text in place while it is typed.
 *
 * The field keeps its own cursor; the session holds the text, so a rotation reopens the field
 * with what was typed. It declares no autofill hints, and it sits in the activity's secure
 * window like the rest of the editor.
 */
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
        modifier = modifier.testTag(SigningTextDraftPanelTag),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
    ) {
        Text(
            text = stringResource(draftTitle(draft)),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.semantics { heading() }
        )
        OutlinedTextField(
            value = value,
            onValueChange = { next ->
                val capped = TextStampSpec.capLength(next.text)
                value = if (capped == next.text) next else TextFieldValue(capped, TextRange(capped.length))
                actions.onTextChange(capped)
            },
            label = { Text(stringResource(R.string.stamp_dialog_field)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { apply() }),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space8, Alignment.End)
        ) {
            TextButton(
                onClick = {
                    keyboard?.hide()
                    actions.onCancel()
                },
                modifier = Modifier.heightIn(min = BeamUi.minTouchTarget)
            ) {
                Text(stringResource(R.string.cancel))
            }
            TextButton(
                onClick = apply,
                enabled = canApply,
                modifier = Modifier.heightIn(min = BeamUi.minTouchTarget)
            ) {
                Text(stringResource(R.string.fill_sign_done))
            }
        }
    }
}

private fun draftTitle(draft: SigningTextDraft): Int = when {
    draft.target is SigningTextDraft.Target.Existing -> R.string.stamp_dialog_edit_title
    draft.kind == TextStampKind.Date -> R.string.stamp_dialog_date_title
    else -> R.string.stamp_dialog_text_title
}

internal const val SigningTextDraftPanelTag = "signing_text_draft_panel"
