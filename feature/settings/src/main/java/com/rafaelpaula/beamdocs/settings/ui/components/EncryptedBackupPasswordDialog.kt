package com.rafaelpaula.beamdocs.settings.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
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
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDialog
import com.rafaelpaula.beamdocs.core.ui.components.BeamDialogAction
import com.rafaelpaula.beamdocs.core.ui.components.BeamDialogMessage
import com.rafaelpaula.beamdocs.core.ui.components.BeamSwitch
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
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
        purpose = BdbakPasswordPurpose.Create,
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
            .heightIn(min = BeamUi.minTouchTarget)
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
 * The restore dialog (B4): stays open and busy while the restore runs; after a wrong password it
 * stays with an empty field and the error under it, for the same picked file. The coordinator
 * decides all of that; this dialog only renders it.
 */
@Composable
internal fun EncryptedBackupRestoreDialog(
    isRunning: Boolean,
    isPasswordWrong: Boolean,
    onConfirm: (CharArray) -> Unit,
    onDismiss: () -> Unit
) {
    val wrongPasswordText = if (isPasswordWrong) stringResource(R.string.encrypted_restore_wrong_password) else null
    EncryptedBackupPasswordDialog(
        title = stringResource(R.string.encrypted_restore_password_title),
        body = stringResource(R.string.encrypted_restore_password_body),
        confirmLabel = stringResource(R.string.encrypted_restore_action),
        isRunning = isRunning,
        purpose = BdbakPasswordPurpose.Restore(wrongPasswordText),
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}

/**
 * Asks for the archive password, for creating as well as for restoring.
 *
 * A mistyped create password produces an archive nobody can ever open, and the mistake only
 * surfaces after a reinstall, so creating asks twice ([purpose]). Restore has no such trap.
 * [extraContent] follows the password fields.
 */
@Composable
internal fun EncryptedBackupPasswordDialog(
    title: String,
    body: String,
    confirmLabel: String,
    isRunning: Boolean,
    purpose: BdbakPasswordPurpose,
    onConfirm: (CharArray) -> Unit,
    onDismiss: () -> Unit,
    extraContent: @Composable () -> Unit = {}
) {
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    val requireConfirmation = purpose == BdbakPasswordPurpose.Create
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
        icon = if (requireConfirmation) BeamIcons.Lock else BeamIcons.Restore,
        onDismissRequest = { if (!isRunning) dismiss() },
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
        // it. The message is therefore not the frame's: it is the first item of this column, so at
        // large font sizes the message, the fields, their error or hint and the extra content all
        // scroll together and the long text cannot squeeze the field out of view.
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            BeamDialogMessage(body)
            EncryptedBackupPasswordFields(
                password = password,
                confirmation = confirmation,
                purpose = purpose,
                showMismatch = showMismatch,
                isRunning = isRunning,
                onPasswordChanged = { password = it },
                onConfirmationChanged = { confirmation = it }
            )
            extraContent()
        }
    }
}
