package com.rafaelpaula.beamdocs.settings.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreErrorType
import com.rafaelpaula.beamdocs.backup.domain.AutoRestorePreview
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreResult
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreSelectedRef
import com.rafaelpaula.beamdocs.backup.domain.BackupErrorType
import com.rafaelpaula.beamdocs.backup.domain.BackupResult
import com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupError
import com.rafaelpaula.beamdocs.backup.domain.EnqueueAutoBackupCatchUpUseCase
import com.rafaelpaula.beamdocs.core.preferences.BackupFolderAccessState
import com.rafaelpaula.beamdocs.core.preferences.BackupLastOutcomeState
import com.rafaelpaula.beamdocs.core.preferences.BackupSettings
import com.rafaelpaula.beamdocs.core.preferences.SettingsRepository
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.billing.ProAccessManager
import com.rafaelpaula.beamdocs.core.billing.ProEntitlementDebugController
import com.rafaelpaula.beamdocs.core.platform.AppVersionInfo
import com.rafaelpaula.beamdocs.core.platform.backup.BackupFolderGrant
import com.rafaelpaula.beamdocs.core.platform.backup.BackupRepository
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.core.platform.signatures.SignatureSource
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingMode
import com.rafaelpaula.beamdocs.settings.usecase.LoadSavedSignatureBitmapUseCase
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository,
    private val proAccessManager: ProAccessManager,
    private val proEntitlementDebugController: ProEntitlementDebugController,
    private val signatureRepository: SavedSignatureRepository,
    private val backupRepository: BackupRepository,
    private val enqueueAutoBackupCatchUp: EnqueueAutoBackupCatchUpUseCase,
    private val loadSavedSignatureBitmap: LoadSavedSignatureBitmapUseCase,
    val appVersion: AppVersionInfo,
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

    val isPro: StateFlow<Boolean> = proAccessManager.isProUnlockedFlow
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

    val documentNamingMode: StateFlow<DocumentNamingMode> = repository.documentNamingModeFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = DocumentNamingMode.PRIVATE
        )

    val backupSettings: StateFlow<BackupSettings> = repository.backupSettingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = BackupSettings()
        )

    /**
     * Only whether a signature exists, never the signature itself: the root Settings row must not
     * pull [signatureSettingsState], which decodes the saved bitmap through
     * [LoadSavedSignatureBitmapUseCase] just to render a subtitle.
     */
    val hasSavedSignature: StateFlow<Boolean> = signatureRepository.savedSignatureFlow
        .map { it != null }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    val generalSettingsState: StateFlow<GeneralSettingsUiState> = combine(
        themeMode,
        language,
        documentNamingMode,
        hasSavedSignature
    ) { themeMode, language, documentNamingMode, hasSavedSignature ->
        GeneralSettingsUiState(
            themeMode = themeMode,
            currentLanguage = language,
            documentNamingMode = documentNamingMode,
            hasSavedSignature = hasSavedSignature
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = GeneralSettingsUiState()
    )

    val backupSettingsState: StateFlow<BackupSettingsUiState> = combine(
        backupSettings,
        isBackupRunning,
        autoRestoreState,
        encryptedBackupState
    ) { backupSettings, isBackupRunning, autoRestoreState, encryptedBackupState ->
        BackupSettingsUiState(
            backupSettings = backupSettings,
            isBackupRunning = isBackupRunning,
            autoRestoreState = autoRestoreState,
            encryptedBackupState = encryptedBackupState
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BackupSettingsUiState()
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

    fun setDocumentNamingMode(mode: DocumentNamingMode) {
        viewModelScope.launch {
            repository.setDocumentNamingMode(mode)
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

    val screenshotsAllowed: StateFlow<Boolean> = repository.screenshotsAllowedFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    val privacySettingsState: StateFlow<PrivacySettingsUiState> = combine(
        appLockEnabled,
        screenshotsAllowed
    ) { appLockEnabled, screenshotsAllowed ->
            PrivacySettingsUiState(
                appLockEnabled = appLockEnabled,
                screenshotsAllowed = screenshotsAllowed
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = PrivacySettingsUiState()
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

    fun setScreenshotsAllowed(enabled: Boolean) {
        viewModelScope.launch {
            repository.setScreenshotsAllowed(enabled)
        }
    }

    val savedSignature: StateFlow<SignatureItem?> = signatureRepository.savedSignatureFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    private val _isImportingSignature = MutableStateFlow(false)

    val signatureSettingsState: StateFlow<SignatureSettingsUiState> = combine(
        savedSignature,
        _isImportingSignature
    ) { item, importing ->
        item to importing
    }
        .map { (item, importing) ->
            val bitmap = loadSavedSignatureBitmap(item)
            SignatureSettingsUiState(
                savedSignature = item,
                signatureBitmap = bitmap,
                isImportingSignature = importing
            )
        }
        .flowOn(Dispatchers.IO)
        .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SignatureSettingsUiState()
    )

    val debugProSettingsState: StateFlow<DebugProSettingsUiState> = combine(
        isPro,
        proEntitlementDebugController.overrideEnabledFlow
    ) { isPro, debugOverrideEnabled ->
        DebugProSettingsUiState(
            isPro = isPro,
            debugOverrideAvailable = proEntitlementDebugController.isAvailable,
            debugOverrideEnabled = debugOverrideEnabled
        )
    }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = DebugProSettingsUiState()
        )

    fun setDebugProOverrideEnabled(enabled: Boolean) {
        proEntitlementDebugController.setOverrideEnabled(enabled)
    }

    fun deleteSignature() {
        viewModelScope.launch {
            signatureRepository.deleteDefaultSignature()
        }
    }

    fun saveSignatureFromImage(uri: OperationalUri) {
        viewModelScope.launch {
            _isImportingSignature.value = true
            try {
                val saved = signatureRepository.saveAsDefault(SignatureSource.Image(uri))
                if (saved == null) {
                    _events.send(SettingsEvent.ShowError(R.string.signature_error_save))
                }
            } finally {
                _isImportingSignature.value = false
            }
        }
    }

    fun saveSignatureFromPdf(uri: OperationalUri) {
        viewModelScope.launch {
            _isImportingSignature.value = true
            try {
                val saved = signatureRepository.saveAsDefault(SignatureSource.Pdf(uri))
                if (saved == null) {
                    _events.send(SettingsEvent.ShowError(R.string.signature_error_save))
                }
            } finally {
                _isImportingSignature.value = false
            }
        }
    }

    /**
     * Takes the raw folder-picker result. Persisting the SAF grant is the repository's job; this
     * only routes the outcome.
     */
    fun onBackupFolderPicked(
        uri: OperationalUri,
        pickerResultFlags: Int,
        intent: BackupFolderSelectionIntent
    ) {
        viewModelScope.launch {
            when (val grant = backupRepository.persistBackupFolderAccess(uri, pickerResultFlags)) {
                BackupFolderGrant.Denied -> _events.send(
                    SettingsEvent.ShowError(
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
        if (intent == BackupFolderSelectionIntent.RestoreAuto) {
            previewAutoRestore(uri, flags, folderDisplayName)
            return
        }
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
            return
        }
        when (intent) {
            BackupFolderSelectionIntent.ManualBackup -> {
                startManualBackup(uri, R.string.backup_folder_saved_backup_started)
            }
            BackupFolderSelectionIntent.AutoBackupEnable -> {
                repository.setAutoBackupEnabled(true)
                enqueueAutoBackupCatchUp()
                _events.send(SettingsEvent.ShowMessage(R.string.backup_folder_saved_auto_enabled))
            }
            BackupFolderSelectionIntent.ChangeFolder -> {
                _events.send(SettingsEvent.ShowMessage(R.string.backup_folder_changed))
            }
            BackupFolderSelectionIntent.RestoreAuto -> Unit
            BackupFolderSelectionIntent.Neutral -> {
                _events.send(SettingsEvent.ShowMessage(R.string.backup_folder_selected))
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
        val uriToken = backupSettings.value.treeUri ?: return
        viewModelScope.launch {
            val state = if (backupRepository.validateBackupFolderAccess(uriToken.asOperationalUri())) {
                BackupFolderAccessState.AVAILABLE
            } else {
                BackupFolderAccessState.ACCESS_LOST
            }
            repository.updateBackupFolderAccessState(state)
        }
    }

    fun runBackupNow() {
        val uriToken = backupSettings.value.treeUri
        if (uriToken == null) {
            viewModelScope.launch {
                _events.send(SettingsEvent.ShowError(R.string.backup_choose_folder_first))
            }
            return
        }
        if (_isBackupRunning.value) return

        startManualBackup(uriToken.asOperationalUri())
    }

    private fun startManualBackup(treeUri: OperationalUri, startedMessageRes: Int? = null) {
        if (_isBackupRunning.value) return
        viewModelScope.launch {
            _isBackupRunning.value = true
            if (startedMessageRes != null) {
                _events.send(SettingsEvent.ShowMessage(startedMessageRes))
            }
            val result = runCatching { backupRepository.runManualBackup(treeUri) }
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

    fun previewAutoRestore(uri: OperationalUri, flags: Int, folderDisplayName: String? = null) {
        viewModelScope.launch {
            _autoRestoreState.value = AutoRestoreUiState(isLoading = true)
            val previews = runCatching { backupRepository.previewAutoRestore(uri) }.getOrDefault(emptyList())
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
            showAutoRestorePreview(previews)
        }
    }

    private suspend fun loadAutoRestorePreview(uri: OperationalUri) {
        _autoRestoreState.value = AutoRestoreUiState(isLoading = true)
        val previews = runCatching { backupRepository.previewAutoRestore(uri) }.getOrDefault(emptyList())
        showAutoRestorePreview(previews)
    }

    private suspend fun showAutoRestorePreview(previews: List<AutoRestorePreview>) {
        _autoRestoreState.value = AutoRestoreUiState(
            isLoading = false,
            previews = previews,
            selectedRef = previews.firstOrNull()?.selectedRef
        )
        if (previews.isEmpty()) {
            _events.send(SettingsEvent.ShowError(R.string.restore_auto_no_manifest))
        }
    }

    fun previewAutoRestoreFromBackupFolder() {
        val settings = backupSettings.value
        val uriToken = settings.treeUri
        if (uriToken == null) {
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
        previewAutoRestore(uriToken.asOperationalUri(), 0)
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
            val result = runCatching { backupRepository.runAutoRestore(selected) }
                .getOrElse { AutoRestoreResult(0, selected.entryCount, 0, AutoRestoreErrorType.IO_FAILURE) }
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

    /**
     * Asks for the backup folder when there is none, instead of opening the password dialog on a
     * backup that has nowhere to land.
     */
    fun requestEncryptedBackup() {
        if (BackupFolderSelectionPolicy.shouldPromptForFolder(backupSettings.value)) {
            viewModelScope.launch {
                _events.send(SettingsEvent.OpenBackupFolderPicker(BackupFolderSelectionIntent.Neutral))
            }
            return
        }
        _encryptedBackupState.value = _encryptedBackupState.value.copy(isPasswordRequested = true)
    }

    fun dismissEncryptedBackupPassword() {
        _encryptedBackupState.value = _encryptedBackupState.value.copy(isPasswordRequested = false)
    }

    /** The destination is the remembered backup folder; the archive names itself inside it. */
    fun createEncryptedBackup(passwordChars: CharArray) {
        val settings = backupSettings.value
        val treeUri = settings.treeUri
        if (treeUri == null || settings.folderAccessState != BackupFolderAccessState.AVAILABLE) {
            passwordChars.fill(Char(0))
            _encryptedBackupState.value = _encryptedBackupState.value.copy(isPasswordRequested = false)
            viewModelScope.launch {
                _events.send(
                    SettingsEvent.ShowError(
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
        if (_encryptedBackupState.value.isCreating || _encryptedBackupState.value.isRestoring) {
            passwordChars.fill('\u0000')
            return
        }
        val password = WipeablePassword.from(passwordChars)
        passwordChars.fill('\u0000')
        viewModelScope.launch {
            _encryptedBackupState.value = _encryptedBackupState.value.copy(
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
                    _encryptedBackupState.value = _encryptedBackupState.value.copy(
                        completedDocuments = completed,
                        totalDocuments = total
                    )
                }
            }.getOrElse {
                password.close()
                null
            }
            _encryptedBackupState.value = _encryptedBackupState.value.copy(
                isCreating = false,
                completedDocuments = 0,
                totalDocuments = 0
            )
            val error = result?.error
            // The last-run line is what the user checks months later, so it is recorded for every
            // outcome — including the failures that leave no file in the folder at all.
            repository.updateEncryptedBackupOutcome(
                outcome = when {
                    result == null || error != null -> BackupLastOutcomeState.FAILED
                    result.hasIssues -> BackupLastOutcomeState.COMPLETED_WITH_ISSUES
                    else -> BackupLastOutcomeState.COMPLETED
                },
                exportedCount = result?.exported ?: 0,
                skippedCount = result?.skipped ?: 0,
                errorType = if (result == null) {
                    EncryptedBackupError.CREATE_FAILED.name
                } else {
                    error?.name
                }
            )
            if (error == EncryptedBackupError.FOLDER_UNAVAILABLE) {
                repository.updateBackupFolderAccessState(BackupFolderAccessState.ACCESS_LOST)
            }
            _events.send(
                SettingsEvent.ShowMessage(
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

    fun restoreEncryptedBackup(source: OperationalUri, passwordChars: CharArray) {
        if (_encryptedBackupState.value.isCreating || _encryptedBackupState.value.isRestoring) {
            passwordChars.fill('\u0000')
            return
        }
        val password = WipeablePassword.from(passwordChars)
        passwordChars.fill('\u0000')
        viewModelScope.launch {
            _encryptedBackupState.value = _encryptedBackupState.value.copy(isRestoring = true)
            val result = runCatching {
                backupRepository.restoreEncryptedBackup(
                    source = source,
                    password = password
                )
            }.getOrElse {
                password.close()
                null
            }
            _encryptedBackupState.value = _encryptedBackupState.value.copy(isRestoring = false)
            val error = result?.error
            _events.send(
                SettingsEvent.ShowMessage(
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
}

data class GeneralSettingsUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val currentLanguage: String = "system",
    val documentNamingMode: DocumentNamingMode = DocumentNamingMode.PRIVATE,
    val hasSavedSignature: Boolean = false
)

data class PrivacySettingsUiState(
    val appLockEnabled: Boolean = false,
    val screenshotsAllowed: Boolean = false
)

data class BackupSettingsUiState(
    val backupSettings: BackupSettings = BackupSettings(),
    val isBackupRunning: Boolean = false,
    val autoRestoreState: AutoRestoreUiState = AutoRestoreUiState(),
    val encryptedBackupState: EncryptedBackupUiState = EncryptedBackupUiState()
)

data class SignatureSettingsUiState(
    val savedSignature: SignatureItem? = null,
    val signatureBitmap: android.graphics.Bitmap? = null,
    // A photo/scan is being processed into the saved signature — drives a spinner so
    // the screen isn't frozen during cleanSignature.
    val isImportingSignature: Boolean = false
)

data class DebugProSettingsUiState(
    val isPro: Boolean = false,
    val debugOverrideAvailable: Boolean = false,
    val debugOverrideEnabled: Boolean = false
)

data class AutoRestoreUiState(
    val isLoading: Boolean = false,
    val isRunning: Boolean = false,
    val previews: List<AutoRestorePreview> = emptyList(),
    val selectedRef: AutoRestoreSelectedRef? = null,
    val lastResult: AutoRestoreResult? = null
)

data class EncryptedBackupUiState(
    // The password dialog is state, not a picker result: the destination is the remembered folder.
    val isPasswordRequested: Boolean = false,
    val isCreating: Boolean = false,
    val isRestoring: Boolean = false,
    // Backup runs in a worker, so leaving Settings no longer cancels it; progress is whatever the
    // worker last reported while the screen was observing.
    val completedDocuments: Int = 0,
    val totalDocuments: Int = 0
)

private fun com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupError.toMessageRes(): Int =
    when (this) {
        com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupError.EMPTY_LIBRARY ->
            R.string.encrypted_backup_no_documents
        com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupError.TOO_MANY_DOCUMENTS ->
            R.string.encrypted_backup_too_many_documents
        com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupError.DOCUMENT_TOO_LARGE ->
            R.string.encrypted_backup_document_too_large
        com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupError.LIBRARY_TOO_LARGE ->
            R.string.encrypted_backup_library_too_large
        com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupError.NOT_ENOUGH_SPACE ->
            R.string.encrypted_backup_not_enough_space
        com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupError.FOLDER_UNAVAILABLE ->
            R.string.encrypted_backup_folder_unavailable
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
