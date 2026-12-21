package com.rafaelpaula.beamdocs.settings.ui

import android.graphics.Bitmap
import com.rafaelpaula.beamdocs.backup.domain.AutoRestorePreview
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreResult
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreSelectedRef
import com.rafaelpaula.beamdocs.core.settings.BackupSettings
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingMode
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem

/**
 * State and events shared by the Settings routes. Each route has its own ViewModel, so the types
 * here are the contract between them and their screens, not a common state bag: no ViewModel
 * exposes a state class it does not own.
 */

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

data class DebugProSettingsUiState(
    val isPro: Boolean = false,
    val debugOverrideAvailable: Boolean = false,
    val debugOverrideEnabled: Boolean = false
)

data class BackupSettingsUiState(
    val backupSettings: BackupSettings = BackupSettings(),
    val isBackupRunning: Boolean = false,
    val autoRestoreState: AutoRestoreUiState = AutoRestoreUiState(),
    val encryptedBackupState: EncryptedBackupUiState = EncryptedBackupUiState()
)

data class SignatureSettingsUiState(
    val savedSignature: SignatureItem? = null,
    val signatureBitmap: Bitmap? = null,
    // A photo/scan is being processed into the saved signature — drives a spinner so
    // the screen isn't frozen during cleanSignature.
    val isImportingSignature: Boolean = false
)

data class AutoRestoreUiState(
    val isLoading: Boolean = false,
    val isRunning: Boolean = false,
    val previews: List<AutoRestorePreview> = emptyList(),
    val selectedRef: AutoRestoreSelectedRef? = null,
    val lastResult: AutoRestoreResult? = null
)

data class EncryptedBackupUiState(
    // The create dialog is state, not a picker result. It stays shown from its opening until the
    // create ended; while [isCreating] it is busy. Both are cleared together, by one reset.
    val isPasswordRequested: Boolean = false,
    val isCreating: Boolean = false,
    val isRestoring: Boolean = false,
    // The restore dialog is state too (B4): shown from the file pick until a dismiss or a result
    // that closes it, busy while [isRestoring]. A wrong password keeps it shown with the error.
    // The picked file itself stays in the coordinator and never enters this state.
    val isRestoreDialogShown: Boolean = false,
    val isRestorePasswordWrong: Boolean = false,
    // Backup runs in a worker, so leaving Settings no longer cancels it; progress is whatever the
    // worker last reported while the screen was observing.
    val completedDocuments: Int = 0,
    val totalDocuments: Int = 0,
    // Whether the create dialog offers "Include saved signature" (BK2c). The choice itself is not
    // state: it lives in the open dialog and is gone with it.
    val hasSavedSignature: Boolean = false
)

/**
 * Backup is the only Settings route that asks its host to open a picker, so the picker request is
 * part of this event type rather than of a Settings-wide one every route has to branch on.
 */
sealed interface BackupSettingsEvent {
    data class ShowError(val messageRes: Int) : BackupSettingsEvent
    data class ShowMessage(val messageRes: Int) : BackupSettingsEvent
    data class OpenBackupFolderPicker(val intent: BackupFolderSelectionIntent) : BackupSettingsEvent
}

/** The signature route only ever reports a failed import. */
sealed interface SignatureSettingsEvent {
    data class ShowError(val messageRes: Int) : SignatureSettingsEvent
}
