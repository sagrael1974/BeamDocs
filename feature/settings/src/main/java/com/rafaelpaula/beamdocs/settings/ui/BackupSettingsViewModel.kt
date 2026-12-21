package com.rafaelpaula.beamdocs.settings.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreSelectedRef
import com.rafaelpaula.beamdocs.backup.domain.BackupErrorType
import com.rafaelpaula.beamdocs.backup.domain.BackupResult
import com.rafaelpaula.beamdocs.backup.domain.EnqueueAutoBackupCatchUpUseCase
import com.rafaelpaula.beamdocs.core.common.suspendRunCatching
import com.rafaelpaula.beamdocs.core.platform.backup.BackupFolderGrant
import com.rafaelpaula.beamdocs.core.platform.backup.BackupRepository
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.core.settings.BackupFolderAccessState
import com.rafaelpaula.beamdocs.core.settings.BackupLastOutcomeState
import com.rafaelpaula.beamdocs.core.settings.BackupSettings
import com.rafaelpaula.beamdocs.core.settings.SettingsRepository
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.settings.ui.backup.AutoRestoreCoordinator
import com.rafaelpaula.beamdocs.settings.ui.backup.EncryptedBackupCoordinator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * State for Settings, Data and Backup.
 *
 * This ViewModel keeps the backup-folder bookkeeping and the manual PDF backup run; the two flows
 * that have their own lifecycle, auto-restore and the encrypted archive, are delegated to
 * coordinators so each one owns its state and its failure branches.
 *
 * All file and SAF work goes through [BackupRepository], which owns the dispatcher it runs on.
 */
@HiltViewModel
class BackupSettingsViewModel @Inject constructor(
    private val repository: SettingsRepository,
    private val backupRepository: BackupRepository,
    private val enqueueAutoBackupCatchUp: EnqueueAutoBackupCatchUpUseCase,
    savedSignatureRepository: SavedSignatureRepository,
) : ViewModel() {
    private val _events = Channel<BackupSettingsEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()
    private val _isBackupRunning = MutableStateFlow(false)

    // Folder saves, counted on the main thread: a save bumps the generation when it starts and
    // when it ends, so an access check that saw neither can tell its answer is still current.
    private var folderSaveGeneration = 0
    private var folderSavesInFlight = 0

    private val autoRestore = AutoRestoreCoordinator(
        scope = viewModelScope,
        repository = repository,
        backupRepository = backupRepository,
        emitEvent = _events::send
    )
    private val encryptedBackup = EncryptedBackupCoordinator(
        scope = viewModelScope,
        repository = repository,
        backupRepository = backupRepository,
        emitEvent = _events::send
    )

    val backupSettings: StateFlow<BackupSettings> = repository.backupSettingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = BackupSettings()
        )

    // Only whether a saved signature exists reaches this screen: it decides if the create dialog
    // offers to include it (BK2c). The repository owns the IO dispatcher of this flow.
    private val hasSavedSignature = savedSignatureRepository.savedSignatureFlow
        .map { signature -> signature != null }
        .distinctUntilChanged()

    val backupSettingsState: StateFlow<BackupSettingsUiState> = combine(
        backupSettings,
        _isBackupRunning,
        autoRestore.state,
        encryptedBackup.state,
        hasSavedSignature
    ) { backupSettings, isBackupRunning, autoRestoreState, encryptedBackupState, hasSavedSignature ->
        BackupSettingsUiState(
            backupSettings = backupSettings,
            isBackupRunning = isBackupRunning,
            autoRestoreState = autoRestoreState,
            encryptedBackupState = encryptedBackupState.copy(hasSavedSignature = hasSavedSignature)
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BackupSettingsUiState()
    )

    /**
     * Takes the raw folder-picker result. Persisting the SAF grant is the repository's job; this
     * only routes the outcome.
     */
    fun onBackupFolderPicked(
        uri: OperationalUri,
        pickerResultFlags: Int,
        intent: BackupFolderSelectionIntent
    ) {
        // The newest pick for the archive decides its destination, also when it is then refused.
        if (intent == BackupFolderSelectionIntent.CreateEncryptedBackup) {
            encryptedBackup.discardPendingDestination()
        }
        viewModelScope.launch {
            when (val grant = backupRepository.persistBackupFolderAccess(uri, pickerResultFlags)) {
                BackupFolderGrant.Denied -> _events.send(
                    BackupSettingsEvent.ShowError(
                        if (intent == BackupFolderSelectionIntent.RestoreAuto) {
                            R.string.restore_auto_failed
                        } else {
                            R.string.backup_failed
                        }
                    )
                )
                is BackupFolderGrant.Granted -> onBackupFolderSelected(
                    uri = grant.treeUri,
                    flags = grant.persistedFlags,
                    folderDisplayName = grant.folderDisplayName,
                    intent = intent
                )
            }
        }
    }

    private suspend fun onBackupFolderSelected(
        uri: OperationalUri,
        flags: Int,
        folderDisplayName: String?,
        intent: BackupFolderSelectionIntent
    ) {
        // A restore picker is also the shared backup-folder picker, but do not replace a
        // working folder until the selected location actually contains a restorable backup.
        // The preview saves the folder when it holds backups, so it counts as a folder save too.
        if (intent == BackupFolderSelectionIntent.RestoreAuto) {
            trackingFolderSave { autoRestore.previewNow(uri, flags, folderDisplayName) }
            return
        }
        val saveSucceeded = trackingFolderSave {
            suspendRunCatching {
                repository.saveBackupFolder(
                    uri = uri,
                    persistableFlags = flags,
                    folderDisplayName = folderDisplayName,
                    releasePreviousPermission = intent == BackupFolderSelectionIntent.ChangeFolder
                )
            }.isSuccess
        }
        if (!saveSucceeded) {
            _events.send(
                BackupSettingsEvent.ShowError(
                    if (intent == BackupFolderSelectionIntent.ChangeFolder) {
                        R.string.backup_change_folder_failed
                    } else {
                        R.string.backup_failed
                    }
                )
            )
            return
        }
        when (intent) {
            BackupFolderSelectionIntent.ManualBackup -> {
                startManualBackup(uri, R.string.backup_folder_saved_backup_started)
            }
            BackupFolderSelectionIntent.AutoBackupEnable -> {
                repository.setAutoBackupEnabled(true)
                enqueueAutoBackupCatchUp()
                _events.send(BackupSettingsEvent.ShowMessage(R.string.backup_folder_saved_auto_enabled))
            }
            BackupFolderSelectionIntent.ChangeFolder -> {
                _events.send(BackupSettingsEvent.ShowMessage(R.string.backup_folder_changed))
            }
            BackupFolderSelectionIntent.RestoreAuto -> Unit
            BackupFolderSelectionIntent.Neutral -> {
                _events.send(BackupSettingsEvent.ShowMessage(R.string.backup_folder_selected))
            }
            // No "folder saved" message: the password dialog is the answer to the tap.
            BackupFolderSelectionIntent.CreateEncryptedBackup -> encryptedBackup.requestPasswordFor(uri)
        }
    }

    fun requestChangeBackupFolder() {
        viewModelScope.launch {
            _events.send(BackupSettingsEvent.OpenBackupFolderPicker(BackupFolderSelectionIntent.ChangeFolder))
        }
    }

    fun requestManualBackup() {
        when (val action = BackupFolderSelectionPolicy.manualBackupAction(backupSettings.value)) {
            is BackupFolderAction.OpenPicker -> openPicker(action.intent)
            BackupFolderAction.RunManualBackup -> runBackupNow()
            is BackupFolderAction.SetAutoBackup,
            BackupFolderAction.RequestBackupPassword -> Unit
        }
    }

    fun requestAutoBackupToggle(enabled: Boolean) {
        when (val action = BackupFolderSelectionPolicy.autoBackupToggleAction(backupSettings.value, enabled)) {
            is BackupFolderAction.OpenPicker -> openPicker(action.intent)
            is BackupFolderAction.SetAutoBackup -> setAutoBackupEnabled(action.enabled)
            BackupFolderAction.RunManualBackup,
            BackupFolderAction.RequestBackupPassword -> Unit
        }
    }

    /**
     * Re-checks the remembered folder, driven by the route coming back to the foreground.
     *
     * The write paths flip the state to lost when they fail, but only this check can flip it back:
     * a folder whose grant survived a transient failure would otherwise keep asking to be picked
     * again. Both decisions — what to check, and what the answer means — belong to
     * [BackupFolderSelectionPolicy]; this method only carries the value across the Android
     * boundary in between.
     *
     * The stored state carries no token, so an answer may only be written while it still belongs
     * to the stored folder: coming back from the picker starts a check of the previous folder, and
     * its late answer must not land on the folder that pick saved. The answer is dropped when a
     * folder save started or finished since this call, or is still running; the next resume checks
     * again. The target is read from the repository, not from [backupSettings], which lags behind
     * a finished save.
     */
    fun refreshBackupFolderAccess() {
        val startedAtGeneration = folderSaveGeneration
        viewModelScope.launch {
            val uriToken = BackupFolderSelectionPolicy.refreshTarget(repository.backupSettingsFlow.first())
                ?: return@launch
            val hasAccess = backupRepository.validateBackupFolderAccess(uriToken.asOperationalUri())
            if (folderSaveGeneration != startedAtGeneration || folderSavesInFlight > 0) return@launch
            repository.updateBackupFolderAccessState(
                BackupFolderSelectionPolicy.accessStateFor(hasAccess)
            )
        }
    }

    /** Marks [block] as a possible folder save, so a resume check running across it drops its answer. */
    private inline fun <T> trackingFolderSave(block: () -> T): T {
        folderSaveGeneration++
        folderSavesInFlight++
        try {
            return block()
        } finally {
            folderSavesInFlight--
            folderSaveGeneration++
        }
    }

    fun runBackupNow() {
        val uriToken = backupSettings.value.treeUri
        if (uriToken == null) {
            viewModelScope.launch {
                _events.send(BackupSettingsEvent.ShowError(R.string.backup_choose_folder_first))
            }
            return
        }
        if (_isBackupRunning.value) return

        startManualBackup(uriToken.asOperationalUri())
    }

    fun previewAutoRestoreFromBackupFolder() = autoRestore.previewFromBackupFolder(backupSettings.value)

    fun selectAutoRestorePreview(ref: AutoRestoreSelectedRef) = autoRestore.select(ref)

    fun dismissAutoRestorePreview() = autoRestore.dismiss()

    fun runAutoRestore() = autoRestore.run()

    fun requestEncryptedBackup() = encryptedBackup.requestBackup(backupSettings.value)

    fun dismissEncryptedBackupPassword() = encryptedBackup.dismissPassword()

    fun createEncryptedBackup(passwordChars: CharArray, includeSavedSignature: Boolean) =
        encryptedBackup.create(backupSettings.value, passwordChars, includeSavedSignature)

    fun pickEncryptedRestoreSource(source: OperationalUri) = encryptedBackup.pickRestoreSource(source)

    fun restoreEncryptedBackup(passwordChars: CharArray) = encryptedBackup.restore(passwordChars)

    fun dismissEncryptedRestore() = encryptedBackup.dismissRestore()

    private fun openPicker(intent: BackupFolderSelectionIntent) {
        viewModelScope.launch {
            _events.send(BackupSettingsEvent.OpenBackupFolderPicker(intent))
        }
    }

    private fun setAutoBackupEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoBackupEnabled(enabled)
            if (enabled &&
                backupSettings.value.treeUri != null &&
                backupSettings.value.folderAccessState == BackupFolderAccessState.AVAILABLE
            ) {
                enqueueAutoBackupCatchUp()
            }
        }
    }

    private fun startManualBackup(treeUri: OperationalUri, startedMessageRes: Int? = null) {
        if (_isBackupRunning.value) return
        viewModelScope.launch {
            _isBackupRunning.value = true
            val outcome = try {
                if (startedMessageRes != null) {
                    _events.send(BackupSettingsEvent.ShowMessage(startedMessageRes))
                }
                val result = suspendRunCatching { backupRepository.runManualBackup(treeUri) }
                    .getOrElse { BackupResult(0, 0, 0, BackupErrorType.IO_FAILURE) }
                val outcome = when {
                    result.errorType != null && result.exported == 0 -> BackupLastOutcomeState.FAILED
                    result.hasIssues -> BackupLastOutcomeState.COMPLETED_WITH_ISSUES
                    else -> BackupLastOutcomeState.COMPLETED
                }
                if (result.errorType == BackupErrorType.ACCESS_LOST) {
                    repository.updateBackupFolderAccessState(BackupFolderAccessState.ACCESS_LOST)
                }
                repository.updateBackupOutcome(
                    outcome = outcome,
                    exportedCount = result.exported,
                    skippedCount = result.skipped,
                    failedCount = result.failed,
                    errorType = result.errorType?.name,
                    initialFullBackupCompleted = outcome != BackupLastOutcomeState.FAILED
                )
                outcome
            } finally {
                // The one reset, before the result message: once it runs a newer backup may start, and
                // nothing of this run may touch the flag after that. A cancelled run ends here, silent.
                _isBackupRunning.value = false
            }
            _events.send(
                BackupSettingsEvent.ShowMessage(
                    if (outcome == BackupLastOutcomeState.FAILED) {
                        R.string.backup_failed
                    } else {
                        R.string.backup_finished
                    }
                )
            )
        }
    }
}
