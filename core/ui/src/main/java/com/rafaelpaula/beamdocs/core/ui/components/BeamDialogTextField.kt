package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamDialogTokens
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * What a [BeamDialogTextField] says about its value: an error with an icon and a [counter] at the end.
 *
 * [isError] may be true without an [errorText]: the label, the outline and the counter turn red and
 * nothing explains it. [errorTextModifier] goes to the error text alone, for a caller that announces
 * it or scrolls to it.
 */
@Immutable
data class BeamDialogFieldStatus(
    val errorText: String? = null,
    val isError: Boolean = errorText != null,
    val errorTextModifier: Modifier = Modifier,
    val counter: String? = null
)

/**
 * How a [BeamDialogTextField] takes and shows its text. With [labelAsDescription] the label is the
 * field's content description and the visible label is hidden from accessibility services: for a
 * password, whose text is not read out. The [placeholder] is an example shown while the field is empty.
 * [showsLabel] is false where a heading right above the field already names it: the label is then
 * announced with the field but not drawn.
 */
@Immutable
data class BeamDialogFieldInput(
    val keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    val keyboardActions: KeyboardActions = KeyboardActions.Default,
    val visualTransformation: VisualTransformation = VisualTransformation.None,
    val labelAsDescription: Boolean = false,
    val placeholder: String? = null,
    val showsLabel: Boolean = true
)

/**
 * The one single-line text field of the dialogs, of the new-folder sheet and of the editor's text panel:
 * its label above the box, where it may wrap, and its [status] under it. The label is announced once,
 * with the field: as part of the field's own node beside the typed text, or as
 * [BeamDialogFieldInput.labelAsDescription] says.
 */
@Composable
fun BeamDialogTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    status: BeamDialogFieldStatus = BeamDialogFieldStatus(),
    input: BeamDialogFieldInput = BeamDialogFieldInput(),
    trailingIcon: (@Composable () -> Unit)? = null
) {
    DialogField(value.isEmpty(), label, modifier, enabled, status, input, trailingIcon) { parts ->
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = parts.modifier,
            enabled = enabled,
            textStyle = parts.textStyle,
            keyboardOptions = input.keyboardOptions,
            keyboardActions = input.keyboardActions,
            singleLine = true,
            visualTransformation = input.visualTransformation,
            interactionSource = parts.interactionSource,
            cursorBrush = parts.cursorBrush,
            decorationBox = parts.decorationBox
        )
    }
}

/** The same field for a caller that places the cursor itself, as [TextFieldValue.selection]. */
@Composable
fun BeamDialogTextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    status: BeamDialogFieldStatus = BeamDialogFieldStatus(),
    input: BeamDialogFieldInput = BeamDialogFieldInput(),
    trailingIcon: (@Composable () -> Unit)? = null
) {
    DialogField(value.text.isEmpty(), label, modifier, enabled, status, input, trailingIcon) { parts ->
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = parts.modifier,
            enabled = enabled,
            textStyle = parts.textStyle,
            keyboardOptions = input.keyboardOptions,
            keyboardActions = input.keyboardActions,
            singleLine = true,
            visualTransformation = input.visualTransformation,
            interactionSource = parts.interactionSource,
            cursorBrush = parts.cursorBrush,
            decorationBox = parts.decorationBox
        )
    }
}

/** What [DialogField] hands to the text field inside it, whichever form of the value that field takes. */
private class DialogFieldParts(
    val modifier: Modifier,
    val textStyle: TextStyle,
    val cursorBrush: Brush,
    val interactionSource: MutableInteractionSource,
    val decorationBox: @Composable (innerTextField: @Composable () -> Unit) -> Unit
)

/** The drawing of both forms of [BeamDialogTextField]; [field] is only the text itself. */
@Composable
private fun DialogField(
    isEmpty: Boolean,
    label: String,
    modifier: Modifier,
    enabled: Boolean,
    status: BeamDialogFieldStatus,
    input: BeamDialogFieldInput,
    trailingIcon: (@Composable () -> Unit)?,
    field: @Composable (DialogFieldParts) -> Unit
) {
    val palette = BeamColors.current
    val isError = status.isError
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val invalidInput = stringResource(androidx.compose.ui.R.string.default_error_message)
    val labelGap = Arrangement.spacedBy(BeamDialogTokens.fieldGap)
    val parts = DialogFieldParts(
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                if (isError) error(invalidInput)
                if (input.labelAsDescription) contentDescription = label
            },
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = if (enabled) palette.text else palette.textSub),
        cursorBrush = SolidColor(if (isError) palette.error else palette.primary),
        interactionSource = interactionSource
    ) { innerTextField ->
        Column(verticalArrangement = labelGap) {
            if (!input.labelAsDescription && input.showsLabel) FieldLabel(label, isError)
            FieldBox(enabled = enabled, focused = focused, isError = isError, trailingIcon = trailingIcon) {
                // Not drawn, but still part of the field's own node, as the visible label is.
                if (!input.showsLabel) Box(Modifier.semantics { text = AnnotatedString(label) })
                if (isEmpty) input.placeholder?.let { text -> FieldPlaceholder(text) }
                innerTextField()
            }
            if (status.errorText != null || status.counter != null) FieldSupport(status)
        }
    }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = labelGap) {
        if (input.labelAsDescription) FieldLabel(label, isError, Modifier.semantics { hideFromAccessibility() })
        field(parts)
    }
}

@Composable
private fun FieldLabel(text: String, isError: Boolean, modifier: Modifier = Modifier) {
    val palette = BeamColors.current
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.labelLarge,
        color = if (isError) palette.error else palette.textSub
    )
}

@Composable
private fun FieldPlaceholder(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodyLarge, color = BeamColors.current.textSub)
}

@Composable
private fun FieldBox(
    enabled: Boolean,
    focused: Boolean,
    isError: Boolean,
    trailingIcon: (@Composable () -> Unit)?,
    innerTextField: @Composable () -> Unit
) {
    val palette = BeamColors.current
    val shape = RoundedCornerShape(BeamDialogTokens.fieldRadius)
    val (width, line) = when {
        !enabled -> BeamDialogTokens.fieldBorder to palette.borderSoft
        isError -> BeamDialogTokens.fieldBorderStrong to palette.error
        focused -> BeamDialogTokens.fieldBorderStrong to palette.focusedBorder
        else -> BeamDialogTokens.fieldBorder to palette.outlineStrong
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = BeamDialogTokens.fieldMinHeight)
            .background(if (enabled) BeamDialogTokens.container else palette.bg, shape)
            .border(width, line, shape)
            .padding(
                start = BeamDialogTokens.fieldPaddingHorizontal,
                end = if (trailingIcon == null) BeamDialogTokens.fieldPaddingHorizontal else BeamDialogTokens.fieldTrailingInset
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.weight(1f).padding(vertical = BeamDialogTokens.fieldPaddingVertical)) { innerTextField() }
        trailingIcon?.invoke()
    }
}

@Composable
private fun FieldSupport(status: BeamDialogFieldStatus) {
    val palette = BeamColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space6)
    ) {
        if (status.errorText != null) {
            // As high as one line of the text, so the icon stays beside the first line at large text.
            val lineHeight = with(LocalDensity.current) { MaterialTheme.typography.labelMedium.lineHeight.toDp() }
            Box(Modifier.height(lineHeight), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = BeamIcons.Info,
                    contentDescription = null,
                    modifier = Modifier.size(BeamUi.iconSm),
                    tint = palette.error
                )
            }
            Text(
                text = status.errorText,
                // The modifier sits inside the weight, so the caller's node is as wide as the text's place.
                modifier = Modifier.weight(1f).then(status.errorTextModifier),
                style = MaterialTheme.typography.labelMedium,
                color = palette.error
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
        status.counter?.let { text ->
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = if (status.isError) palette.error else palette.textSub
            )
        }
    }
}
