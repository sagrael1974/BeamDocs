package com.rafaelpaula.beamdocs.settings.ui.backup

import com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupError
import com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupResult
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreError
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreSignatureOutcome
import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import com.rafaelpaula.beamdocs.core.common.suspendRunCatching
import com.rafaelpaula.beamdocs.core.platform.backup.BackupRepository
import com.rafaelpaula.beamdocs.core.settings.BackupFolderAccessState
import com.rafaelpaula.beamdocs.core.settings.BackupLastOutcomeState
import com.rafaelpaula.beamdocs.core.settings.BackupSettings
import com.rafaelpaula.beamdocs.core.settings.SettingsRepository
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.settings.ui.BackupFolderAction
import com.rafaelpaula.beamdocs.settings.ui.BackupFolderSelectionPolicy
import com.rafaelpaula.beamdocs.settings.ui.BackupSettingsEvent
import com.rafaelpaula.beamdocs.settings.ui.EncryptedBackupUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Owns the password-protected archive flow for Settings, Data and Backup.
 *
 * The password never outlives the call that needs it. This coordinator owns only the typed
 * characters: it wipes them on every exit, including a launch that never runs, and builds the
 * [WipeablePassword] in the very call that hands it to [BackupRepository]. From then on the
 * repository, and after it the backup worker, own and close it; leaving Settings must not wipe a
 * password the worker still needs.
 *
 * All file work is delegated to [BackupRepository], which owns its dispatcher.
 */
internal class EncryptedBackupCoordinator(
    private val scope: CoroutineScope,
    private val repository: SettingsRepository,
    private val backupRepository: BackupRepository,
    private val emitEvent: suspend (BackupSettingsEvent) -> Unit,
) {
    private val _state = MutableStateFlow(EncryptedBackupUiState())
    val state: StateFlow<EncryptedBackupUiState> = _state.asStateFlow()

    /**
     * The folder granted and saved by a pick made for this archive, while its password dialog is
     * open. The settings flow lags behind that save, so the create that follows must not read the
     * folder back from it. Cleared on dismiss, when the create starts and when a newer pick for
     * this purpose arrives.
     */
    private var pendingDestination: OperationalUri? = null

    /**
     * Asks for the backup folder when there is none, instead of opening the password dialog on a
     * backup that has nowhere to land. [BackupFolderSelectionPolicy] decides which.
     */
    fun requestBackup(settings: BackupSettings) {
        when (val action = BackupFolderSelectionPolicy.encryptedBackupAction(settings)) {
            is BackupFolderAction.OpenPicker -> scope.launch {
                emitEvent(BackupSettingsEvent.OpenBackupFolderPicker(action.intent))
            }
            BackupFolderAction.RequestBackupPassword ->
                _state.value = _state.value.copy(isPasswordRequested = true)
            is BackupFolderAction.SetAutoBackup,
            BackupFolderAction.RunManualBackup -> Unit
        }
    }

    /** A newer pick for this archive arrived: the older one no longer decides the destination. */
    fun discardPendingDestination() {
        pendingDestination = null
    }

    /**
     * Called only after the pick made for this archive was granted AND saved: opens the password
     * dialog for exactly that folder.
     */
    fun requestPasswordFor(pickedFolder: OperationalUri) {
        pendingDestination = pickedFolder
        _state.value = _state.value.copy(isPasswordRequested = true)
    }

    fun dismissPassword() {
        // A dismiss in the confirm's own frame reaches here before the dialog recomposes as busy.
        if (_state.value.isCreating) return
        pendingDestination = null
        _state.value = _state.value.copy(isPasswordRequested = false)
    }

    /**
     * The destination is the folder of the pick that opened the dialog, else the remembered backup
     * folder; the archive names itself inside it. [includeSavedSignature] is this run's choice from
     * the dialog and is not stored anywhere.
     */
    fun create(settings: BackupSettings, passwordChars: CharArray, includeSavedSignature: Boolean) {
        // A create that does not start changes nothing: it keeps the picked folder and the dialog.
        if (isBusy()) {
            passwordChars.fill(Char(0))
            return
        }
        val pickedFolder = pendingDestination
        val treeUri = settings.treeUri
        val storedFolder = treeUri?.takeIf { settings.folderAccessState == BackupFolderAccessState.AVAILABLE }
        if (pickedFolder == null && storedFolder == null) {
            passwordChars.fill(Char(0))
            _state.value = _state.value.copy(isPasswordRequested = false)
            scope.launch {
                emitEvent(
                    BackupSettingsEvent.ShowError(
                        if (treeUri == null) {
                            R.string.backup_choose_folder_first
                        } else {
                            R.string.backup_folder_access_lost
                        }
                    )
                )
            }
            return
        }
        pendingDestination = null
        // Busy from this call on, not from the launch: a second confirm that arrives before the
        // launch runs is refused above. The dialog stays open, busy, until the one reset below.
        _state.update { it.copy(isCreating = true, completedDocuments = 0, totalDocuments = 0) }
        var started = false
        scope.launch {
            started = true
            val result = try {
                suspendRunCatching {
                    backupRepository.createEncryptedBackup(
                        // Resolved first: a folder that fails to resolve never receives a password.
                        treeUri = pickedFolder ?: requireNotNull(storedFolder).asOperationalUri(),
                        password = handOver(passwordChars),
                        includeSavedSignature = includeSavedSignature
                    ) { completed, total ->
                        _state.value = _state.value.copy(
                            completedDocuments = completed,
                            totalDocuments = total
                        )
                    }
                }.getOrNull()
            } finally {
                // The one reset, before reporting: once it runs a newer backup may start, and nothing
                // of this run may touch the state after that. A cancelled run ends here, unreported.
                stopCreating()
            }
            reportCreated(result)
        }.invokeOnCompletion {
            passwordChars.fill(Char(0))
            // A launch that never ran never reached its reset; nothing newer could start meanwhile,
            // because this create held the busy state.
            if (!started) stopCreating()
        }
    }

    fun restore(source: OperationalUri, passwordChars: CharArray) {
        if (isBusy()) {
            passwordChars.fill(Char(0))
            return
        }
        scope.launch {
            _state.value = _state.value.copy(isRestoring = true)
            val result = try {
                suspendRunCatching {
                    backupRepository.restoreEncryptedBackup(source = source, password = handOver(passwordChars))
                }.getOrNull()
            } finally {
                // The one reset, before reporting; see create().
                _state.value = _state.value.copy(isRestoring = false)
            }
            val error = result?.error
            // Priority: error, then failed documents, then the saved signature, then success.
            emitEvent(
                BackupSettingsEvent.ShowMessage(
                    when {
                        result == null -> R.string.encrypted_restore_failed
                        error != null -> error.toMessageRes()
                        result.hasIssues -> R.string.encrypted_restore_finished_with_issues
                        result.savedSignature == EncryptedRestoreSignatureOutcome.KEPT_LOCAL ->
                            R.string.encrypted_restore_signature_kept_local
                        result.savedSignature == EncryptedRestoreSignatureOutcome.FAILED ->
                            R.string.encrypted_restore_signature_failed
                        else -> R.string.encrypted_restore_finished
                    }
                )
            )
        }.invokeOnCompletion { passwordChars.fill(Char(0)) }
    }

    private suspend fun reportCreated(result: EncryptedBackupResult?) {
        val error = result?.error
        // The last-run line is what the user checks months later, so it is recorded for every
        // outcome, including the failures that leave no file in the folder at all.
        repository.updateEncryptedBackupOutcome(
            outcome = when {
                result == null || error != null -> BackupLastOutcomeState.FAILED
                result.hasIssues -> BackupLastOutcomeState.COMPLETED_WITH_ISSUES
                else -> BackupLastOutcomeState.COMPLETED
            },
            exportedCount = result?.exported ?: 0,
            skippedCount = result?.skipped ?: 0,
            signatureSkipped = error == null && result?.signatureSkipped == true,
            errorType = if (result == null) EncryptedBackupError.CREATE_FAILED.name else error?.name
        )
        if (error == EncryptedBackupError.FOLDER_UNAVAILABLE) {
            repository.updateBackupFolderAccessState(BackupFolderAccessState.ACCESS_LOST)
        }
        emitEvent(
            BackupSettingsEvent.ShowMessage(
                when {
                    result == null -> R.string.encrypted_backup_failed
                    error != null -> error.toMessageRes()
                    // Each skipped part is named; no outcome hides another.
                    result.skipped > 0 && result.signatureSkipped ->
                        R.string.encrypted_backup_finished_pdfs_and_signature_skipped
                    result.skipped > 0 -> R.string.encrypted_backup_finished_with_issues
                    result.signatureSkipped -> R.string.encrypted_backup_finished_signature_skipped
                    else -> R.string.encrypted_backup_finished
                }
            )
        )
    }

    /** Ends a create, whatever its result: the dialog closes and stops being busy in one write. */
    private fun stopCreating() {
        _state.update {
            it.copy(isCreating = false, isPasswordRequested = false, completedDocuments = 0, totalDocuments = 0)
        }
    }

    private fun isBusy(): Boolean = _state.value.isCreating || _state.value.isRestoring
}

/** Copies the typed characters into the password the callee will own, and wipes them at once. */
private fun handOver(passwordChars: CharArray): WipeablePassword =
    WipeablePassword.from(passwordChars).also { passwordChars.fill(Char(0)) }

private fun EncryptedBackupError.toMessageRes(): Int = when (this) {
    EncryptedBackupError.EMPTY_LIBRARY -> R.string.encrypted_backup_no_documents
    EncryptedBackupError.TOO_MANY_DOCUMENTS -> R.string.encrypted_backup_too_many_documents
    EncryptedBackupError.DOCUMENT_TOO_LARGE -> R.string.encrypted_backup_document_too_large
    EncryptedBackupError.LIBRARY_TOO_LARGE -> R.string.encrypted_backup_library_too_large
    EncryptedBackupError.NOT_ENOUGH_SPACE -> R.string.encrypted_backup_not_enough_space
    EncryptedBackupError.FOLDER_UNAVAILABLE -> R.string.encrypted_backup_folder_unavailable
    EncryptedBackupError.CREATE_FAILED,
    EncryptedBackupError.WRITE_FAILED -> R.string.encrypted_backup_failed
}

private fun EncryptedRestoreError.toMessageRes(): Int = when (this) {
    EncryptedRestoreError.WRONG_PASSWORD -> R.string.encrypted_restore_wrong_password
    EncryptedRestoreError.DAMAGED_ARCHIVE -> R.string.encrypted_restore_damaged_archive
    EncryptedRestoreError.EMPTY_ARCHIVE -> R.string.encrypted_restore_empty_archive
    EncryptedRestoreError.READ_FAILED,
    EncryptedRestoreError.ARCHIVE_TOO_LARGE,
    EncryptedRestoreError.INVALID_ARCHIVE,
    EncryptedRestoreError.COMMIT_FAILED,
    EncryptedRestoreError.RESTORE_FAILED -> R.string.encrypted_restore_failed
}
