package com.rafaelpaula.beamdocs.settings.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.backup.data.AutoRestoreErrorType
import com.rafaelpaula.beamdocs.backup.data.AutoRestorePreview
import com.rafaelpaula.beamdocs.backup.data.AutoRestoreResult
import com.rafaelpaula.beamdocs.backup.data.AutoRestoreSelectedRef
import com.rafaelpaula.beamdocs.backup.data.BackupErrorType
import com.rafaelpaula.beamdocs.backup.data.BackupResult
import com.rafaelpaula.beamdocs.backup.domain.EnqueueAutoBackupCatchUpUseCase
import com.rafaelpaula.beamdocs.backup.domain.PreviewAutoRestoreUseCase
import com.rafaelpaula.beamdocs.backup.domain.RunAutoRestoreUseCase
import com.rafaelpaula.beamdocs.backup.domain.RunEncryptedBackupUseCase
import com.rafaelpaula.beamdocs.backup.domain.RunEncryptedRestoreUseCase
import com.rafaelpaula.beamdocs.backup.domain.RunManualBackupUseCase
import com.rafaelpaula.beamdocs.core.preferences.BackupFolderAccessState
import com.rafaelpaula.beamdocs.core.preferences.BackupLastOutcomeState
import com.rafaelpaula.beamdocs.core.preferences.BackupSettings
import com.rafaelpaula.beamdocs.core.preferences.SettingsRepository
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.billing.PurchaseManager
import com.rafaelpaula.beamdocs.signatures.data.SignatureRepository
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import android.net.Uri
import com.rafaelpaula.beamdocs.backup.data.ExternalPdfBackupWriter
import com.rafaelpaula.beamdocs.backup.data.WipeablePassword
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository,
    private val purchaseManager: PurchaseManager,
    private val signatureRepository: SignatureRepository,
    private val runManualBackup: RunManualBackupUseCase,
    private val enqueueAutoBackupCatchUp: EnqueueAutoBackupCatchUpUseCase,
    private val previewAutoRestoreUseCase: PreviewAutoRestoreUseCase,
    private val runAutoRestoreUseCase: RunAutoRestoreUseCase,
    private val runEncryptedBackupUseCase: RunEncryptedBackupUseCase,
    private val runEncryptedRestoreUseCase: RunEncryptedRestoreUseCase,
    private val externalPdfBackupWriter: ExternalPdfBackupWriter
) : ViewModel() {
    private val _events = Channel<SettingsEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()
    private val _isBackupRunning = MutableStateFlow(false)
    val isBackupRunning = _isBackupRunning.asStateFlow()
    private val _autoRestoreState = MutableStateFlow(AutoRestoreUiState())
    val autoRestoreState = _autoRestoreState.asStateFlow()
    private val _encryptedBackupState = MutableStateFlow(EncryptedBackupUiState())
    val encryptedBackupState = _encryptedBackupState.asStateFlow()

    val themeMode: StateFlow<ThemeMode> = repository.themeModeFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ThemeMode.SYSTEM
        )

    val isPro: StateFlow<Boolean> = purchaseManager.isProUnlockedFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    val language: StateFlow<String> = repository.languageFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = "system"
        )

    val backupSettings: StateFlow<BackupSettings> = repository.backupSettingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = BackupSettings()
        )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }

    fun setLanguage(lang: String) {
        viewModelScope.launch {
            repository.setLanguage(lang)
        }
    }

    fun setProStatus(unlocked: Boolean) {
        viewModelScope.launch {
            purchaseManager.setProStatus(unlocked)
        }
    }

    val analyticsEnabled: StateFlow<Boolean> = repository.analyticsEnabledFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = true
        )

    val appLockEnabled: StateFlow<Boolean> = repository.appLockEnabledFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    fun setAnalyticsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAnalyticsEnabled(enabled)
        }
    }

    fun setAppLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAppLockEnabled(enabled)
        }
    }

    val savedSignature: StateFlow<SignatureItem?> = signatureRepository.savedSignatureFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    fun deleteSignature() {
        viewModelScope.launch {
            signatureRepository.deleteDefaultSignature()
        }
    }

    fun saveSignatureFromImage(uri: Uri) {
        viewModelScope.launch {
            val saved = signatureRepository.saveSignatureFromImage(uri)
            if (saved == null) {
                _events.send(SettingsEvent.ShowError(R.string.signature_error_save))
            }
        }
    }

    fun saveSignatureFromPdf(uri: Uri) {
        viewModelScope.launch {
            val saved = signatureRepository.saveSignatureFromPdf(uri)
            if (saved == null) {
                _events.send(SettingsEvent.ShowError(R.string.signature_error_save))
            }
        }
    }

    fun onBackupFolderSelected(
        uri: Uri,
        flags: Int,
        folderDisplayName: String?,
        intent: BackupFolderSelectionIntent
    ) {
        viewModelScope.launch {
            val saveSucceeded = runCatching {
                repository.saveBackupFolder(
                    uri = uri,
                    persistableFlags = flags,
                    folderDisplayName = folderDisplayName,
                    releasePreviousPermission = intent == BackupFolderSelectionIntent.ChangeFolder
                )
            }.isSuccess
            if (!saveSucceeded) {
                _events.send(
                    SettingsEvent.ShowError(
                        if (intent == BackupFolderSelectionIntent.ChangeFolder) {
                            R.string.backup_change_folder_failed
                        } else {
                            R.string.backup_failed
                        }
                    )
                )
                return@launch
            }
            val operationalUri = OperationalUri.from(uri)
            when (intent) {
                BackupFolderSelectionIntent.ManualBackup -> {
                    startManualBackup(operationalUri, R.string.backup_folder_saved_backup_started)
                }
                BackupFolderSelectionIntent.AutoBackupEnable -> {
                    repository.setAutoBackupEnabled(true)
                    enqueueAutoBackupCatchUp()
                    _events.send(SettingsEvent.ShowMessage(R.string.backup_folder_saved_auto_enabled))
                }
                BackupFolderSelectionIntent.ChangeFolder -> {
                    _events.send(SettingsEvent.ShowMessage(R.string.backup_folder_changed))
                }
                BackupFolderSelectionIntent.Neutral -> {
                    _events.send(SettingsEvent.ShowMessage(R.string.backup_folder_selected))
                }
            }
        }
    }

    fun requestChangeBackupFolder() {
        viewModelScope.launch {
            _events.send(SettingsEvent.OpenBackupFolderPicker(BackupFolderSelectionIntent.ChangeFolder))
        }
    }

    fun requestManualBackup() {
        when (val action = BackupFolderSelectionPolicy.manualBackupAction(backupSettings.value)) {
            is BackupFolderAction.OpenPicker -> viewModelScope.launch {
                _events.send(SettingsEvent.OpenBackupFolderPicker(action.intent))
            }
            BackupFolderAction.RunManualBackup -> runBackupNow()
            is BackupFolderAction.SetAutoBackup -> Unit
        }
    }

    fun requestAutoBackupToggle(enabled: Boolean) {
        when (val action = BackupFolderSelectionPolicy.autoBackupToggleAction(backupSettings.value, enabled)) {
            is BackupFolderAction.OpenPicker -> viewModelScope.launch {
                _events.send(SettingsEvent.OpenBackupFolderPicker(action.intent))
            }
            is BackupFolderAction.SetAutoBackup -> setAutoBackupEnabled(action.enabled)
            BackupFolderAction.RunManualBackup -> Unit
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

    fun refreshBackupFolderAccess() {
        val uriString = backupSettings.value.treeUri ?: return
        viewModelScope.launch {
            val state = if (externalPdfBackupWriter.validateAccess(OperationalUri.fromPersistedSafToken(uriString))) {
                BackupFolderAccessState.AVAILABLE
            } else {
                BackupFolderAccessState.ACCESS_LOST
            }
            repository.updateBackupFolderAccessState(state)
        }
    }

    fun runBackupNow() {
        val uriString = backupSettings.value.treeUri
        if (uriString.isNullOrBlank()) {
            viewModelScope.launch {
                _events.send(SettingsEvent.ShowError(R.string.backup_choose_folder_first))
            }
            return
        }
        if (_isBackupRunning.value) return

        startManualBackup(OperationalUri.fromPersistedSafToken(uriString))
    }

    private fun startManualBackup(treeUri: OperationalUri, startedMessageRes: Int? = null) {
        if (_isBackupRunning.value) return
        viewModelScope.launch {
            _isBackupRunning.value = true
            if (startedMessageRes != null) {
                _events.send(SettingsEvent.ShowMessage(startedMessageRes))
            }
            val result = runCatching { runManualBackup(treeUri) }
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
            _isBackupRunning.value = false
            _events.send(
                SettingsEvent.ShowMessage(
                    if (outcome == BackupLastOutcomeState.FAILED) {
                        R.string.backup_failed
                    } else {
                        R.string.backup_finished
                    }
                )
            )
        }
    }

    fun previewAutoRestore(uri: Uri, flags: Int, folderDisplayName: String? = null) {
        previewAutoRestore(OperationalUri.from(uri), flags, folderDisplayName)
    }

    private fun previewAutoRestore(uri: OperationalUri, flags: Int, folderDisplayName: String? = null) {
        viewModelScope.launch {
            _autoRestoreState.value = AutoRestoreUiState(isLoading = true)
            val previews = runCatching { previewAutoRestoreUseCase(uri) }.getOrDefault(emptyList())
            if (previews.isNotEmpty() && flags != 0) {
                runCatching {
                    repository.saveBackupFolder(
                        uri = uri,
                        persistableFlags = flags,
                        folderDisplayName = folderDisplayName,
                        releasePreviousPermission = false
                    )
                }
            }
            _autoRestoreState.value = AutoRestoreUiState(
                isLoading = false,
                previews = previews,
                selectedRef = previews.firstOrNull()?.selectedRef
            )
            if (previews.isEmpty()) {
                _events.send(SettingsEvent.ShowError(R.string.restore_auto_no_manifest))
            }
        }
    }

    fun previewAutoRestoreFromBackupFolder() {
        val settings = backupSettings.value
        val uriString = settings.treeUri
        if (uriString.isNullOrBlank()) {
            viewModelScope.launch {
                _events.send(SettingsEvent.ShowError(R.string.backup_choose_folder_first))
            }
            return
        }
        if (settings.folderAccessState != BackupFolderAccessState.AVAILABLE) {
            viewModelScope.launch {
                _events.send(SettingsEvent.ShowError(R.string.backup_folder_access_lost))
            }
            return
        }
        previewAutoRestore(OperationalUri.fromPersistedSafToken(uriString), 0)
    }

    fun selectAutoRestorePreview(ref: AutoRestoreSelectedRef) {
        _autoRestoreState.value = _autoRestoreState.value.copy(selectedRef = ref)
    }

    fun dismissAutoRestorePreview() {
        _autoRestoreState.value = AutoRestoreUiState()
    }

    fun runAutoRestore() {
        val selected = autoRestoreState.value.selectedRef ?: return
        if (autoRestoreState.value.isRunning) return
        viewModelScope.launch {
            _autoRestoreState.value = _autoRestoreState.value.copy(isRunning = true)
            val result = runCatching { runAutoRestoreUseCase(selected) }
                .getOrElse { AutoRestoreResult(0, selected.entries.size, 0, AutoRestoreErrorType.IO_FAILURE) }
            _autoRestoreState.value = _autoRestoreState.value.copy(isRunning = false, lastResult = result)
            _events.send(
                SettingsEvent.ShowMessage(
                    when (result.errorType) {
                        AutoRestoreErrorType.MANIFEST_CHANGED -> R.string.restore_auto_refresh_required
                        AutoRestoreErrorType.NO_MANIFEST -> R.string.restore_auto_no_manifest
                        AutoRestoreErrorType.ACCESS_LOST -> R.string.backup_folder_access_lost
                        AutoRestoreErrorType.IO_FAILURE -> R.string.restore_auto_failed
                        null -> if (result.hasIssues) {
                            R.string.restore_auto_finished_with_issues
                        } else {
                            R.string.restore_auto_finished
                        }
                    }
                )
            )
        }
    }

    fun createEncryptedBackup(destination: Uri, passwordChars: CharArray) {
        if (_encryptedBackupState.value.isCreating || _encryptedBackupState.value.isRestoring) {
            passwordChars.fill('\u0000')
            return
        }
        val password = WipeablePassword.from(passwordChars)
        passwordChars.fill('\u0000')
        viewModelScope.launch {
            _encryptedBackupState.value = _encryptedBackupState.value.copy(isCreating = true)
            val result = runCatching {
                runEncryptedBackupUseCase(
                    destination = OperationalUri.from(destination),
                    password = password
                )
            }.getOrElse {
                password.close()
                null
            }
            _encryptedBackupState.value = _encryptedBackupState.value.copy(isCreating = false)
            _events.send(
                SettingsEvent.ShowMessage(
                    when {
                        result == null -> R.string.encrypted_backup_failed
                        result.error != null -> result.error.toMessageRes()
                        result.hasIssues -> R.string.encrypted_backup_finished_with_issues
                        else -> R.string.encrypted_backup_finished
                    }
                )
            )
        }
    }

    fun restoreEncryptedBackup(source: Uri, passwordChars: CharArray) {
        if (_encryptedBackupState.value.isCreating || _encryptedBackupState.value.isRestoring) {
            passwordChars.fill('\u0000')
            return
        }
        val password = WipeablePassword.from(passwordChars)
        passwordChars.fill('\u0000')
        viewModelScope.launch {
            _encryptedBackupState.value = _encryptedBackupState.value.copy(isRestoring = true)
            val result = runCatching {
                runEncryptedRestoreUseCase(
                    source = OperationalUri.from(source),
                    password = password
                )
            }.getOrElse {
                password.close()
                null
            }
            _encryptedBackupState.value = _encryptedBackupState.value.copy(isRestoring = false)
            _events.send(
                SettingsEvent.ShowMessage(
                    when {
                        result == null -> R.string.encrypted_restore_failed
                        result.error != null -> result.error.toMessageRes()
                        result.hasIssues -> R.string.encrypted_restore_finished_with_issues
                        else -> R.string.encrypted_restore_finished
                    }
                )
            )
        }
    }
}

data class AutoRestoreUiState(
    val isLoading: Boolean = false,
    val isRunning: Boolean = false,
    val previews: List<AutoRestorePreview> = emptyList(),
    val selectedRef: AutoRestoreSelectedRef? = null,
    val lastResult: AutoRestoreResult? = null
)

data class EncryptedBackupUiState(
    val isCreating: Boolean = false,
    val isRestoring: Boolean = false
)

private fun com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupError.toMessageRes(): Int =
    when (this) {
        com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupError.EMPTY_LIBRARY ->
            R.string.encrypted_backup_no_documents
        com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupError.CREATE_FAILED,
        com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupError.WRITE_FAILED ->
            R.string.encrypted_backup_failed
    }

private fun com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreError.toMessageRes(): Int =
    when (this) {
        com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreError.WRONG_PASSWORD ->
            R.string.encrypted_restore_wrong_password
        com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreError.EMPTY_ARCHIVE ->
            R.string.encrypted_restore_empty_archive
        com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreError.READ_FAILED,
        com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreError.ARCHIVE_TOO_LARGE,
        com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreError.INVALID_ARCHIVE,
        com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreError.COMMIT_FAILED,
        com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreError.RESTORE_FAILED ->
            R.string.encrypted_restore_failed
    }

sealed interface SettingsEvent {
    data class ShowError(val messageRes: Int) : SettingsEvent
    data class ShowMessage(val messageRes: Int) : SettingsEvent
    data class OpenBackupFolderPicker(val intent: BackupFolderSelectionIntent) : SettingsEvent
}
