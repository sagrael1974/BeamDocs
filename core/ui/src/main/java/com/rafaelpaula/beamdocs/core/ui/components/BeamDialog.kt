package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamDialogTokens
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateAlpha
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * A dialog's confirm button: its label, what it does and whether it can be pressed now.
 *
 * [busy] is opt-in and is not [enabled] = false: the work the button started is running, so it
 * cannot be pressed, keeps its fill and label colour and shows a spinner before the label. Only
 * [BeamNeutralConfirmButton] shows it.
 */
data class BeamDialogAction(
    val label: String,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
    val busy: Boolean = false
)

/** Test tag of the spinner a busy confirm button shows. */
const val BEAM_DIALOG_CONFIRM_SPINNER_TAG = "beam_dialog_confirm_spinner"

/**
 * A non-destructive decision or short input: consent, a name, a password, a
 * choice from a list. A name or password goes into a [BeamDialogTextField].
 *
 * The frame belongs to [BeamDialogFrame]; the plain Cancel, the filled confirm and the tile are
 * decided here. An irreversible action uses [BeamDestructiveConfirmDialog]
 * instead. Cancel always calls [onDismissRequest], so a dialog that must stay
 * open while it works passes `dismissEnabled = false` and guards the lambda.
 *
 * [icon] draws a decorative tile above the title while the window has room for it
 * ([BeamDialogTokens.tileMinHeight], growing with the text size).
 */
@Composable
fun BeamDialog(
    title: String,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    message: String? = null,
    confirm: BeamDialogAction? = null,
    dismissEnabled: Boolean = true,
    content: (@Composable ColumnScope.() -> Unit)? = null
) {
    BeamDialogFrame(
        title = title,
        message = message,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        header = icon?.let { vector -> { NeutralTile(vector) } },
        fit = BeamDialogFrameFit(headerMinHeight = BeamDialogTokens.tileMinHeight, aboveKeyboard = true),
        buttons = {
            // Centred on each other: beside a confirm that wraps, Cancel stays in the middle.
            BeamNeutralCancelButton(
                onClick = onDismissRequest,
                enabled = dismissEnabled,
                modifier = Modifier.align(Alignment.CenterVertically)
            )
            confirm?.let { action ->
                BeamNeutralConfirmButton(action = action, modifier = Modifier.align(Alignment.CenterVertically))
            }
        },
        content = content
    )
}

/** Decoration: the title names the dialog, so the tile has no label of its own. */
@Composable
private fun NeutralTile(icon: ImageVector) {
    val palette = BeamColors.current
    Box(
        modifier = Modifier
            .size(BeamDialogTokens.tile)
            .background(palette.primaryCont, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(BeamDialogTokens.tileIcon),
            tint = palette.onPrimaryCont
        )
    }
}

/** The plain Cancel of a neutral dialog, and of a sheet that asks for a short input the same way. */
@Composable
fun BeamNeutralCancelButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val palette = BeamColors.current
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = BeamUi.minTouchTarget),
        shape = RoundedCornerShape(BeamRadius.pill),
        colors = ButtonDefaults.textButtonColors(
            contentColor = palette.primaryLabel,
            disabledContentColor = palette.disabledContent
        ),
        contentPadding = PaddingValues(
            horizontal = BeamDialogTokens.cancelPadding,
            vertical = BeamDialogTokens.destructiveButtonPaddingVertical
        )
    ) {
        NeutralButtonLabel(stringResource(R.string.cancel))
    }
}

/**
 * The outlined way out beside [BeamNeutralConfirmButton], where a plain label would not read as a button:
 * the exit question's Keep editing and Cancel of the editor's text panel. The outline is `outline-strong`
 * in both themes, so it reaches 3:1.
 */
@Composable
fun BeamNeutralOutlinedButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    minHeight: Dp = BeamDialogTokens.confirmMinHeight
) {
    val palette = BeamColors.current
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = minHeight),
        shape = RoundedCornerShape(BeamRadius.pill),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.text),
        border = BorderStroke(BeamDialogTokens.fieldBorder, palette.outlineStrong),
        contentPadding = PaddingValues(
            horizontal = BeamDialogTokens.cancelPadding,
            vertical = BeamDialogTokens.destructiveButtonPaddingVertical
        )
    ) {
        NeutralButtonLabel(label)
    }
}

/** The filled confirm beside [BeamNeutralCancelButton] or [BeamNeutralOutlinedButton]. */
@Composable
fun BeamNeutralConfirmButton(
    action: BeamDialogAction,
    modifier: Modifier = Modifier,
    minHeight: Dp = BeamDialogTokens.confirmMinHeight
) {
    val palette = BeamColors.current
    Button(
        onClick = action.onClick,
        enabled = action.enabled && !action.busy,
        modifier = modifier.heightIn(min = minHeight),
        shape = RoundedCornerShape(BeamRadius.pill),
        // Busy is not disabled: the button cannot be pressed (and says so to accessibility, beside
        // the spinner's progress), but it keeps its colours while its work runs.
        colors = ButtonDefaults.buttonColors(
            containerColor = palette.primary,
            contentColor = palette.onPrimary,
            disabledContainerColor = if (action.busy) {
                palette.primary
            } else {
                palette.text.copy(alpha = BeamStateAlpha.DisabledContainer)
            },
            disabledContentColor = if (action.busy) palette.onPrimary else palette.disabledContent
        ),
        contentPadding = PaddingValues(
            horizontal = BeamDialogTokens.confirmPadding,
            vertical = BeamDialogTokens.destructiveButtonPaddingVertical
        )
    ) {
        if (action.busy) {
            CircularProgressIndicator(
                modifier = Modifier
                    .size(BeamDialogTokens.confirmSpinner)
                    .testTag(BEAM_DIALOG_CONFIRM_SPINNER_TAG),
                color = palette.onPrimary,
                strokeWidth = BeamDialogTokens.confirmSpinnerStroke,
                trackColor = palette.onPrimary.copy(alpha = BeamDialogTokens.confirmSpinnerTrackAlpha)
            )
            Spacer(Modifier.width(BeamUi.space10))
        }
        NeutralButtonLabel(action.label)
    }
}

@Composable
internal fun NeutralButtonLabel(text: String) {
    Text(text = text, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
}
