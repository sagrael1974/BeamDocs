package com.rafaelpaula.beamdocs.settings.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.settings.ui.settingsPalette

/** The archive password is only ever held in memory here, and cleared as soon as it is handed on. */
private const val MIN_BDBAK_PASSWORD_LENGTH = 8

/**
 * Asks for the archive password, for creating as well as for restoring.
 *
 * A mistyped create password produces an archive nobody can ever open, and the mistake only
 * surfaces after a reinstall, so creating requires [requireConfirmation]. Restore has no such trap.
 */
@Composable
internal fun EncryptedBackupPasswordDialog(
    title: String,
    body: String,
    confirmLabel: String,
    isRunning: Boolean,
    requireConfirmation: Boolean,
    onConfirm: (CharArray) -> Unit,
    onDismiss: () -> Unit
) {
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    val matches = !requireConfirmation || confirmation == password
    // The mismatch is only reported once the user has actually typed into the second field, not
    // while it is still empty by definition.
    val showMismatch = requireConfirmation && confirmation.isNotEmpty() && !matches
    val canConfirm = password.length >= MIN_BDBAK_PASSWORD_LENGTH && matches && !isRunning
    val clear = {
        password = ""
        confirmation = ""
    }
    val dismiss = {
        clear()
        onDismiss()
    }
    AlertDialog(
        onDismissRequest = { if (!isRunning) dismiss() },
        title = { Text(title) },
        text = {
            EncryptedBackupPasswordFields(
                body = body,
                password = password,
                confirmation = confirmation,
                requireConfirmation = requireConfirmation,
                showMismatch = showMismatch,
                isRunning = isRunning,
                onPasswordChanged = { password = it },
                onConfirmationChanged = { confirmation = it }
            )
        },
        confirmButton = {
            TextButton(
                enabled = canConfirm,
                onClick = {
                    val chars = password.toCharArray()
                    clear()
                    onConfirm(chars)
                }
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(enabled = !isRunning, onClick = dismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
private fun EncryptedBackupPasswordFields(
    body: String,
    password: String,
    confirmation: String,
    requireConfirmation: Boolean,
    showMismatch: Boolean,
    isRunning: Boolean,
    onPasswordChanged: (String) -> Unit,
    onConfirmationChanged: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space12)) {
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium
        )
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
