package com.rafaelpaula.beamdocs.settings.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.settings.ui.settingsPalette

/** The password field and, when creating, its confirmation, followed by the hint. */
@Composable
internal fun EncryptedBackupPasswordFields(
    password: String,
    confirmation: String,
    requireConfirmation: Boolean,
    showMismatch: Boolean,
    isRunning: Boolean,
    onPasswordChanged: (String) -> Unit,
    onConfirmationChanged: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space12)) {
        BdbakPasswordField(
            value = password,
            onValueChange = onPasswordChanged,
            label = stringResource(R.string.encrypted_backup_password_label),
            isRunning = isRunning
        )
        if (requireConfirmation) {
            BdbakPasswordField(
                value = confirmation,
                onValueChange = onConfirmationChanged,
                label = stringResource(R.string.encrypted_backup_password_confirm_label),
                isRunning = isRunning,
                errorText = if (showMismatch) stringResource(R.string.encrypted_backup_password_mismatch) else null
            )
        }
        Text(
            text = stringResource(R.string.encrypted_backup_password_hint),
            style = MaterialTheme.typography.bodySmall,
            color = settingsPalette().textSub
        )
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
    errorText: String? = null
) {
    var shown by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = if (shown) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = if (isRunning) {
            null
        } else {
            { PasswordVisibilityButton(shown = shown, onToggle = { shown = !shown }) }
        },
        enabled = !isRunning,
        isError = errorText != null,
        supportingText = errorText?.let { text -> { Text(text) } },
        modifier = Modifier.fillMaxWidth()
    )
}

/** Its description names the action: "show" while the password is hidden, "hide" while shown. */
@Composable
private fun PasswordVisibilityButton(shown: Boolean, onToggle: () -> Unit) {
    IconButton(onClick = onToggle, modifier = Modifier.size(BeamUi.minTouchTarget)) {
        Icon(
            imageVector = if (shown) BeamIcons.PasswordHide else BeamIcons.PasswordShow,
            contentDescription = stringResource(
                if (shown) R.string.encrypted_backup_password_hide else R.string.encrypted_backup_password_show
            ),
            modifier = Modifier.size(BeamUi.iconLg)
        )
    }
}
