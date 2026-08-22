package com.rafaelpaula.beamdocs.settings.ui.backup

import com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupError
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreError
import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import com.rafaelpaula.beamdocs.core.platform.backup.BackupRepository
import com.rafaelpaula.beamdocs.core.preferences.BackupFolderAccessState
import com.rafaelpaula.beamdocs.core.preferences.BackupLastOutcomeState
import com.rafaelpaula.beamdocs.core.preferences.BackupSettings
import com.rafaelpaula.beamdocs.core.preferences.SettingsRepository
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.settings.ui.BackupFolderSelectionIntent
import com.rafaelpaula.beamdocs.settings.ui.BackupFolderSelectionPolicy
import com.rafaelpaula.beamdocs.settings.ui.BackupSettingsEvent
import com.rafaelpaula.beamdocs.settings.ui.EncryptedBackupUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Owns the password-protected archive flow for Settings, Data and Backup.
 *
 * The password never outlives the call that needs it: every exit wipes the incoming char array,
 * and [WipeablePassword] is closed by the repository or by the failure branch here.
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
     * Asks for the backup folder when there is none, instead of opening the password dialog on a
     * backup that has nowhere to land.
     */
    fun requestBackup(settings: BackupSettings) {
        if (BackupFolderSelectionPolicy.shouldPromptForFolder(settings)) {
            scope.launch {
                emitEvent(BackupSettingsEvent.OpenBackupFolderPicker(BackupFolderSelectionIntent.Neutral))
            }
            return
        }
        _state.value = _state.value.copy(isPasswordRequested = true)
    }

    fun dismissPassword() {
        _state.value = _state.value.copy(isPasswordRequested = false)
    }

    /** The destination is the remembered backup folder; the archive names itself inside it. */
    fun create(settings: BackupSettings, passwordChars: CharArray) {
        val treeUri = settings.treeUri
        if (treeUri == null || settings.folderAccessState != BackupFolderAccessState.AVAILABLE) {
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
        if (isBusy()) {
            passwordChars.fill(Char(0))
            return
        }
        val password = WipeablePassword.from(passwordChars)
        passwordChars.fill(Char(0))
        scope.launch {
            _state.value = _state.value.copy(
                isCreating = true,
                isPasswordRequested = false,
                completedDocuments = 0,
                totalDocuments = 0
            )
            val result = runCatching {
                backupRepository.createEncryptedBackup(
                    treeUri = treeUri.asOperationalUri(),
                    password = password
                ) { completed, total ->
                    _state.value = _state.value.copy(
                        completedDocuments = completed,
                        totalDocuments = total
                    )
                }
            }.getOrElse {
                password.close()
                null
            }
            _state.value = _state.value.copy(
                isCreating = false,
                completedDocuments = 0,
                totalDocuments = 0
            )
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
                        result.hasIssues -> R.string.encrypted_backup_finished_with_issues
                        else -> R.string.encrypted_backup_finished
                    }
                )
            )
        }
    }

    fun restore(source: OperationalUri, passwordChars: CharArray) {
        if (isBusy()) {
            passwordChars.fill(Char(0))
            return
        }
        val password = WipeablePassword.from(passwordChars)
        passwordChars.fill(Char(0))
        scope.launch {
            _state.value = _state.value.copy(isRestoring = true)
            val result = runCatching {
                backupRepository.restoreEncryptedBackup(source = source, password = password)
            }.getOrElse {
                password.close()
                null
            }
            _state.value = _state.value.copy(isRestoring = false)
            val error = result?.error
            emitEvent(
                BackupSettingsEvent.ShowMessage(
                    when {
                        result == null -> R.string.encrypted_restore_failed
                        error != null -> error.toMessageRes()
                        result.hasIssues -> R.string.encrypted_restore_finished_with_issues
                        else -> R.string.encrypted_restore_finished
                    }
                )
            )
        }
    }

    private fun isBusy(): Boolean = _state.value.isCreating || _state.value.isRestoring
}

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
    EncryptedRestoreError.EMPTY_ARCHIVE -> R.string.encrypted_restore_empty_archive
    EncryptedRestoreError.READ_FAILED,
    EncryptedRestoreError.ARCHIVE_TOO_LARGE,
    EncryptedRestoreError.INVALID_ARCHIVE,
    EncryptedRestoreError.COMMIT_FAILED,
    EncryptedRestoreError.RESTORE_FAILED -> R.string.encrypted_restore_failed
}
