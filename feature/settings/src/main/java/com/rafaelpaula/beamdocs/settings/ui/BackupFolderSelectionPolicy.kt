package com.rafaelpaula.beamdocs.settings.ui

import com.rafaelpaula.beamdocs.core.preferences.BackupFolderAccessState
import com.rafaelpaula.beamdocs.core.preferences.BackupSettings

enum class BackupFolderSelectionIntent {
    ManualBackup,
    AutoBackupEnable,
    ChangeFolder,
    RestoreAuto,
    Neutral
}

internal object BackupFolderSelectionPolicy {
    fun shouldPromptForFolder(settings: BackupSettings): Boolean =
        settings.treeUri == null ||
            settings.folderAccessState != BackupFolderAccessState.AVAILABLE

    fun manualBackupAction(settings: BackupSettings): BackupFolderAction =
        if (shouldPromptForFolder(settings)) {
            BackupFolderAction.OpenPicker(BackupFolderSelectionIntent.ManualBackup)
        } else {
            BackupFolderAction.RunManualBackup
        }

    fun autoBackupToggleAction(settings: BackupSettings, enabled: Boolean): BackupFolderAction =
        if (enabled && shouldPromptForFolder(settings)) {
            BackupFolderAction.OpenPicker(BackupFolderSelectionIntent.AutoBackupEnable)
        } else {
            BackupFolderAction.SetAutoBackup(enabled)
        }

    fun changeFolderAction(): BackupFolderAction =
        BackupFolderAction.OpenPicker(BackupFolderSelectionIntent.ChangeFolder)
}

internal sealed interface BackupFolderAction {
    data class OpenPicker(val intent: BackupFolderSelectionIntent) : BackupFolderAction
    data class SetAutoBackup(val enabled: Boolean) : BackupFolderAction
    data object RunManualBackup : BackupFolderAction
}
