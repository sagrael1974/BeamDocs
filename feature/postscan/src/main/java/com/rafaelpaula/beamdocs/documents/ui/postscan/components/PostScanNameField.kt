package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette

/**
 * The one document-name field of the post-scan review, used by the screen and by
 * the suggestion sheet so the two cannot drift into different kinds of input.
 *
 * The label sits above the field. Keyboard Done only leaves the field: in the
 * sheet it must never apply the suggestion, because three actions with different
 * consequences sit below it.
 */
@Composable
internal fun PostScanNameField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    blankIsError: Boolean = true,
    supportingText: String? = null
) {
    val palette = postScanPalette()
    val focusManager = LocalFocusManager.current
    val label = stringResource(R.string.review_document_name_label)
    var focused by remember { mutableStateOf(false) }
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = BeamType.cardMeta,
            color = palette.textMuted
        )
        // The field looks like a field: a boundary that follows focus, and a
        // caret in the primary ink. Same treatment as the inline search row, so
        // the review does not invent a second kind of text input.
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = false,
            maxLines = 2,
            textStyle = BeamType.cardTitle.copy(color = if (enabled) palette.text else palette.textMuted),
            cursorBrush = SolidColor(palette.primary),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = BeamUi.space4)
                .heightIn(min = BeamUi.minTouchTarget)
                .background(palette.surface, RoundedCornerShape(BeamRadius.lg))
                .border(
                    width = BeamUi.borderThin,
                    color = if (focused) palette.focusedBorder else palette.borderSoft,
                    shape = RoundedCornerShape(BeamRadius.lg)
                )
                .padding(horizontal = BeamUi.space12, vertical = BeamUi.space12)
                .onFocusChanged { focused = it.isFocused }
                .semantics { contentDescription = label },
            decorationBox = { innerTextField ->
                if (value.isBlank() && blankIsError) {
                    Text(
                        text = stringResource(R.string.rename_empty_error),
                        style = BeamType.cardTitle,
                        color = palette.danger,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                innerTextField()
            }
        )
        if (supportingText != null) {
            Text(
                text = supportingText,
                style = BeamType.cardMeta,
                color = palette.textMuted,
                modifier = Modifier.padding(top = BeamUi.space4)
            )
        }
    }
}
