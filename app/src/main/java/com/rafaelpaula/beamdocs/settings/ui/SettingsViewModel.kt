package com.rafaelpaula.beamdocs.settings.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.backup.data.BackupErrorType
import com.rafaelpaula.beamdocs.backup.data.BackupResult
import com.rafaelpaula.beamdocs.backup.domain.RunManualBackupUseCase
import com.rafaelpaula.beamdocs.core.preferences.BackupFolderAccessState
import com.rafaelpaula.beamdocs.core.preferences.BackupLastOutcomeState
import com.rafaelpaula.beamdocs.core.preferences.BackupSettings
import com.rafaelpaula.beamdocs.core.preferences.SettingsRepository
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.billing.PurchaseManager
import com.rafaelpaula.beamdocs.signatures.data.SignatureRepository
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import android.net.Uri
import com.rafaelpaula.beamdocs.backup.data.ExternalPdfBackupWriter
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
    private val externalPdfBackupWriter: ExternalPdfBackupWriter
) : ViewModel() {
    private val _events = Channel<SettingsEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()
    private val _isBackupRunning = MutableStateFlow(false)
    val isBackupRunning = _isBackupRunning.asStateFlow()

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

    fun setAnalyticsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAnalyticsEnabled(enabled)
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

    fun onBackupFolderSelected(uri: Uri, flags: Int) {
        viewModelScope.launch {
            repository.saveBackupFolder(uri, flags)
        }
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoBackupEnabled(enabled)
        }
    }

    fun refreshBackupFolderAccess() {
        val uriString = backupSettings.value.treeUri ?: return
        viewModelScope.launch {
            val state = if (externalPdfBackupWriter.validateAccess(Uri.parse(uriString))) {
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

        viewModelScope.launch {
            _isBackupRunning.value = true
            val result = runCatching { runManualBackup(Uri.parse(uriString)) }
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
}

sealed interface SettingsEvent {
    data class ShowError(val messageRes: Int) : SettingsEvent
    data class ShowMessage(val messageRes: Int) : SettingsEvent
}
