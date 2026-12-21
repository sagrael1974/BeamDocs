package com.rafaelpaula.beamdocs.settings.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDialog
import com.rafaelpaula.beamdocs.core.ui.components.BeamDialogAction
import com.rafaelpaula.beamdocs.core.ui.components.BeamSwitch
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.settings.ui.backup.BdbakPasswordRules
import com.rafaelpaula.beamdocs.settings.ui.settingsPalette

/**
 * The create dialog (BK2c): the password, a note on what the backup includes and, only when a
 * saved signature exists, a switch to include it. The switch starts off every time the dialog
 * opens and its value leaves with the password; it is never stored.
 */
@Composable
internal fun EncryptedBackupCreateDialog(
    hasSavedSignature: Boolean,
    isRunning: Boolean,
    onConfirm: (password: CharArray, includeSavedSignature: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var includeSignature by remember { mutableStateOf(false) }
    EncryptedBackupPasswordDialog(
        title = stringResource(R.string.encrypted_backup_password_title),
        body = stringResource(R.string.encrypted_backup_password_body),
        confirmLabel = stringResource(R.string.encrypted_backup_create_action),
        isRunning = isRunning,
        requireConfirmation = true,
        onConfirm = { password -> onConfirm(password, hasSavedSignature && includeSignature) },
        onDismiss = onDismiss
    ) {
        Text(
            text = stringResource(R.string.encrypted_backup_scope_note),
            style = MaterialTheme.typography.bodySmall,
            color = settingsPalette().textSub
        )
        if (hasSavedSignature) {
            IncludeSignatureSwitch(
                checked = includeSignature,
                enabled = !isRunning,
                onCheckedChange = { includeSignature = it }
            )
        }
    }
}

@Composable
private fun IncludeSignatureSwitch(checked: Boolean, enabled: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val palette = settingsPalette()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
    ) {
        Text(
            text = stringResource(R.string.encrypted_backup_include_signature),
            style = MaterialTheme.typography.bodyMedium,
            color = palette.text,
            modifier = Modifier.weight(1f)
        )
        BeamSwitch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled
        )
    }
}

/**
 * Asks for the archive password, for creating as well as for restoring.
 *
 * A mistyped create password produces an archive nobody can ever open, and the mistake only
 * surfaces after a reinstall, so creating requires [requireConfirmation]. Restore has no such trap.
 * [extraContent] follows the password fields.
 */
@Composable
internal fun EncryptedBackupPasswordDialog(
    title: String,
    body: String,
    confirmLabel: String,
    isRunning: Boolean,
    requireConfirmation: Boolean,
    onConfirm: (CharArray) -> Unit,
    onDismiss: () -> Unit,
    extraContent: @Composable () -> Unit = {}
) {
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    // The rule is BdbakPasswordRules'; this dialog only says which of its questions applies.
    fun inputAccepted(): Boolean = if (requireConfirmation) {
        BdbakPasswordRules.canCreate(password, confirmation)
    } else {
        BdbakPasswordRules.canRestore(password)
    }
    val showMismatch = requireConfirmation && BdbakPasswordRules.showsMismatch(password, confirmation)
    val canConfirm = inputAccepted() && !isRunning
    val clear = {
        password = ""
        confirmation = ""
    }
    val dismiss = {
        clear()
        onDismiss()
    }
    // Back, a tap outside and Cancel all reach this one guarded lambda, and
    // every path out clears both fields first.
    BeamDialog(
        title = title,
        onDismissRequest = { if (!isRunning) dismiss() },
        message = body,
        confirm = BeamDialogAction(
            label = confirmLabel,
            onClick = {
                // Decided at click time, not only by `enabled`: a second click that lands before
                // recomposition finds the fields already cleared and hands nothing on.
                if (inputAccepted()) {
                    val chars = password.toCharArray()
                    clear()
                    onConfirm(chars)
                }
            },
            enabled = canConfirm,
            // While the work runs the dialog stays, its fields empty and disabled, and the confirm
            // shows that it works instead of looking switched off.
            busy = isRunning
        ),
        dismissEnabled = !isRunning
    ) {
        // The dialog frame keeps its buttons on screen by shrinking the body but does not scroll
        // it; at large font sizes the scope note and the switch need to scroll into view.
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            EncryptedBackupPasswordFields(
                password = password,
                confirmation = confirmation,
                requireConfirmation = requireConfirmation,
                showMismatch = showMismatch,
                isRunning = isRunning,
                onPasswordChanged = { password = it },
                onConfirmationChanged = { confirmation = it }
            )
            extraContent()
        }
    }
}

@Composable
private fun EncryptedBackupPasswordFields(
    password: String,
    confirmation: String,
    requireConfirmation: Boolean,
    showMismatch: Boolean,
    isRunning: Boolean,
    onPasswordChanged: (String) -> Unit,
    onConfirmationChanged: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space12)) {
        OutlinedTextField(
            value = password,
            onValueChange = onPasswordChanged,
            label = { Text(stringResource(R.string.encrypted_backup_password_label)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            enabled = !isRunning,
            modifier = Modifier.fillMaxWidth()
        )
        if (requireConfirmation) {
            OutlinedTextField(
                value = confirmation,
                onValueChange = onConfirmationChanged,
                label = { Text(stringResource(R.string.encrypted_backup_password_confirm_label)) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                enabled = !isRunning,
                isError = showMismatch,
                supportingText = if (showMismatch) {
                    { Text(stringResource(R.string.encrypted_backup_password_mismatch)) }
                } else {
                    null
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
        Text(
            text = stringResource(R.string.encrypted_backup_password_hint),
            style = MaterialTheme.typography.bodySmall,
            color = settingsPalette().textSub
        )
    }
}
