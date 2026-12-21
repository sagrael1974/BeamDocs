package com.rafaelpaula.beamdocs.settings.ui

import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreSelectedRef
import com.rafaelpaula.beamdocs.core.settings.BackupSettings
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri

/**
 * What the Backup screen renders, grouped by the flow that owns it.
 *
 * The screen used to take these as twenty-three separate parameters, which is why neither of its
 * two sections could be extracted without inheriting an argument list of its own. [settings] stays
 * at the top because both sections and every subtitle read from the same stored preferences.
 */
data class BackupSettingsBinding(
    val settings: BackupSettings,
    val folder: BackupFolderBinding,
    val encrypted: BackupEncryptedBinding,
    val pdfCopies: BackupPdfCopiesBinding,
    val autoRestore: BackupAutoRestoreBinding,
)

/**
 * The shared destination folder.
 *
 * [pendingIntent] is a request from the ViewModel to open the system picker; the screen consumes it
 * exactly once and reports the raw pick back through [onFolderPicked]. Persisting the grant and
 * reading the folder name are SAF work and stay behind the backup repository.
 */
data class BackupFolderBinding(
    val pendingIntent: BackupFolderSelectionIntent?,
    val onPickerConsumed: () -> Unit,
    val onFolderPicked: (OperationalUri, Int, BackupFolderSelectionIntent) -> Unit,
    val onChangeFolder: () -> Unit,
)

/** The recommended encrypted archive: create into the remembered folder, restore from a file. */
data class BackupEncryptedBinding(
    val state: EncryptedBackupUiState,
    val onRequestBackup: () -> Unit,
    val onDismissPassword: () -> Unit,
    /** The password and this run's "Include saved signature" choice. */
    val onCreate: (CharArray, Boolean) -> Unit,
    /** A file picked for restoring opens the restore dialog for it. */
    val onRestoreSourcePicked: (OperationalUri) -> Unit,
    /** The password for the picked file; the coordinator keeps the file between tries. */
    val onRestore: (CharArray) -> Unit,
    val onDismissRestore: () -> Unit,
)

/** The advanced plain-PDF copies: the automatic mirror and the manual run. */
data class BackupPdfCopiesBinding(
    val isBackupRunning: Boolean,
    val onAutoBackupToggleRequested: (Boolean) -> Unit,
    val onBackupNow: () -> Unit,
)

/** Restoring the PDF copies back from a folder, previewed before anything is written. */
data class BackupAutoRestoreBinding(
    val state: AutoRestoreUiState,
    val onRestoreFromBackupFolder: () -> Unit,
    val onPreviewSelected: (AutoRestoreSelectedRef) -> Unit,
    val onRunRestore: () -> Unit,
    val onDismiss: () -> Unit,
)
