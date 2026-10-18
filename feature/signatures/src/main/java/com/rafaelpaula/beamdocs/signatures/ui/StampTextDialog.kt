package com.rafaelpaula.beamdocs.signatures.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDialog
import com.rafaelpaula.beamdocs.core.ui.components.BeamDialogAction
import com.rafaelpaula.beamdocs.signatures.domain.model.DateStampFormat
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampSpec
import java.time.Clock
import java.time.ZoneId

/**
 * Why the text dialog is open. [Edit] carries only the id: the text is document content
 * and is read from the signing state when the dialog opens, never kept in the request.
 * An addition carries the point the user tapped, or none to stack it as before.
 */
internal sealed interface StampTextRequest {
    data class AddText(val at: PagePoint? = null) : StampTextRequest
    data class AddDate(val at: PagePoint? = null) : StampTextRequest
    data class Edit(val id: Long) : StampTextRequest
}

/**
 * Opens [StampTextDialog] for [request] and hands the confirmed text on:
 * a new text or date element, or the edited text of an existing one (a date edited by
 * hand stays a date). A date starts from today in the app language's format.
 */
@Composable
internal fun StampTextDialogHost(
    request: StampTextRequest,
    state: SignDocumentUiState,
    onAddText: (String, TextStampKind, PagePoint?) -> Unit,
    onEditText: (Long, String) -> Unit,
    onClose: () -> Unit
) {
    val locale = LocalConfiguration.current.locales[0]
    val initialText = remember(request) {
        when (request) {
            is StampTextRequest.AddText -> ""
            is StampTextRequest.AddDate -> DateStampFormat.today(locale, Clock.systemUTC(), ZoneId.systemDefault())
            is StampTextRequest.Edit -> state.elements
                .firstOrNull { it.id == request.id }
                ?.let { (it.content as? StampContent.Text)?.text }
        }
    }
    // The element went away while the dialog was being opened: nothing left to edit.
    if (initialText == null) {
        LaunchedEffect(request) { onClose() }
        return
    }
    StampTextDialog(
        title = stringResource(
            when (request) {
                is StampTextRequest.AddText -> R.string.stamp_dialog_text_title
                is StampTextRequest.AddDate -> R.string.stamp_dialog_date_title
                is StampTextRequest.Edit -> R.string.stamp_dialog_edit_title
            }
        ),
        initialText = initialText,
        onConfirm = { text ->
            onClose()
            when (request) {
                is StampTextRequest.AddText -> onAddText(text, TextStampKind.Text, request.at)
                is StampTextRequest.AddDate -> onAddText(text, TextStampKind.Date, request.at)
                is StampTextRequest.Edit -> onEditText(request.id, text)
            }
        },
        onDismiss = onClose
    )
}

/**
 * One line of text for a stamp, following `DetailRenameDialog`: the field, Cancel and
 * OK, OK disabled while the text would place nothing. Input is capped at the stamp
 * limit as it is typed; [TextStampSpec] normalizes it again when it is placed. The
 * field declares no autofill hints, and the dialog inherits the activity's secure
 * window like every `BeamDialog`.
 */
@Composable
internal fun StampTextDialog(
    title: String,
    initialText: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(initialText) }
    val isValid = TextStampSpec.normalize(text).isNotEmpty()
    val confirm = { if (isValid) onConfirm(text) }

    BeamDialog(
        title = title,
        onDismissRequest = onDismiss,
        confirm = BeamDialogAction(
            label = stringResource(R.string.stamp_dialog_confirm),
            onClick = confirm,
            enabled = isValid
        )
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = TextStampSpec.capLength(it) },
            label = { Text(stringResource(R.string.stamp_dialog_field)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { confirm() }),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
