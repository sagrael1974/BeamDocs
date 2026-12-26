package com.rafaelpaula.beamdocs.settings.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDialogFieldInput
import com.rafaelpaula.beamdocs.core.ui.components.BeamDialogFieldStatus
import com.rafaelpaula.beamdocs.core.ui.components.BeamDialogTextField
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.settings.ui.settingsPalette

/**
 * Which password the shared dialog asks for. Creating asks twice and shows the length hint;
 * restoring asks once and, after a wrong password, shows [Restore.wrongPasswordText] under the field.
 */
internal sealed interface BdbakPasswordPurpose {
    data object Create : BdbakPasswordPurpose

    data class Restore(val wrongPasswordText: String?) : BdbakPasswordPurpose
}

/** The password field and, when creating, its confirmation followed by the length hint. */
@Composable
internal fun EncryptedBackupPasswordFields(
    password: String,
    confirmation: String,
    purpose: BdbakPasswordPurpose,
    showMismatch: Boolean,
    isRunning: Boolean,
    onPasswordChanged: (String) -> Unit,
    onConfirmationChanged: (String) -> Unit
) {
    // The boards leave more room above a field label than the dialog's own step between two texts.
    Column(
        modifier = Modifier.padding(top = BeamUi.space6),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
    ) {
        BdbakPasswordField(
            value = password,
            onValueChange = onPasswordChanged,
            label = stringResource(R.string.encrypted_backup_password_label),
            isRunning = isRunning,
            errorText = (purpose as? BdbakPasswordPurpose.Restore)?.wrongPasswordText,
            // The wrong-password result is no snackbar any more, so the text announces itself.
            announceError = true
        )
        if (purpose == BdbakPasswordPurpose.Create) {
            BdbakPasswordField(
                value = confirmation,
                onValueChange = onConfirmationChanged,
                label = stringResource(R.string.encrypted_backup_password_confirm_label),
                isRunning = isRunning,
                errorText = if (showMismatch) stringResource(R.string.encrypted_backup_password_mismatch) else null
            )
            // The length hint belongs to creating only: restoring takes any password (B4).
            Text(
                text = stringResource(R.string.encrypted_backup_password_hint),
                style = MaterialTheme.typography.bodySmall,
                color = settingsPalette().textSub
            )
        }
    }
}

/**
 * One password field with its own show / hide control. Hidden by default and hidden again
 * whenever the field is composed anew (the dialog reopens, the activity is recreated): the choice
 * is plain `remember`, never saved state. Not offered while the dialog is busy.
 */
@Composable
private fun BdbakPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    isRunning: Boolean,
    errorText: String? = null,
    announceError: Boolean = false
) {
    var shown by remember { mutableStateOf(false) }
    val requester = remember { BringIntoViewRequester() }
    if (announceError && errorText != null) {
        // A result error appears while the field may sit scrolled away at large text:
        // scroll it into view once laid out. No focus request, so no keyboard opens.
        LaunchedEffect(Unit) {
            withFrameNanos { }
            requester.bringIntoView()
        }
    }
    BeamDialogTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        enabled = !isRunning,
        status = BeamDialogFieldStatus(
            errorText = errorText,
            // Only an error that arrives as a result is announced; the create mismatch appears while
            // typing and stays silent.
            errorTextModifier = if (announceError) {
                // Its own merge boundary: merged into the field, the live region would
                // sit on the editable node and could announce while the user types.
                Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            } else {
                Modifier
            }.bringIntoViewRequester(requester)
        ),
        input = BeamDialogFieldInput(
            // Shown or hidden, the keyboard is told this is a password: no suggestions, not learned.
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
            visualTransformation = if (shown) VisualTransformation.None else PasswordVisualTransformation(),
            // The field carries its label as its accessible name; the text above the box is hidden
            // from accessibility services.
            labelAsDescription = true
        ),
        trailingIcon = if (isRunning) {
            null
        } else {
            { PasswordVisibilityButton(shown = shown, onToggle = { shown = !shown }) }
        }
    )
}

/**
 * Its description names the action: "show" while the password is hidden, "hide" while shown.
 * The ink stays the idle field's role also in the mismatch state, where Material would tint it.
 */
@Composable
private fun PasswordVisibilityButton(shown: Boolean, onToggle: () -> Unit) {
    IconButton(onClick = onToggle, modifier = Modifier.size(BeamUi.minTouchTarget)) {
        Icon(
            imageVector = if (shown) BeamIcons.PasswordHide else BeamIcons.PasswordShow,
            contentDescription = stringResource(
                if (shown) R.string.encrypted_backup_password_hide else R.string.encrypted_backup_password_show
            ),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(BeamUi.iconLg)
        )
    }
}
