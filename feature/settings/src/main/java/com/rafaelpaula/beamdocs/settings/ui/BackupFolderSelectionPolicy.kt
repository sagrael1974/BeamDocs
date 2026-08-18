package com.rafaelpaula.beamdocs.settings.ui

import com.rafaelpaula.beamdocs.core.preferences.BackupFolderAccessState
import com.rafaelpaula.beamdocs.core.preferences.BackupSettings
import com.rafaelpaula.beamdocs.core.privacy.PersistedSafPermissionToken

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

    /**
     * What a resume has to re-check: the remembered token, or nothing when no folder was ever
     * chosen. The token is returned as stored data, so the decision stays on this side of the
     * Android boundary — turning it back into a URI is the repository call's business.
     */
    fun refreshTarget(settings: BackupSettings): PersistedSafPermissionToken? = settings.treeUri

    /**
     * How the outcome of that check maps onto the stored state.
     *
     * This is the only mapping that can move a folder back to available. Every other writer can
     * only ever report a loss.
     */
    fun accessStateFor(hasAccess: Boolean): BackupFolderAccessState =
        if (hasAccess) BackupFolderAccessState.AVAILABLE else BackupFolderAccessState.ACCESS_LOST
}

internal sealed interface BackupFolderAction {
    data class OpenPicker(val intent: BackupFolderSelectionIntent) : BackupFolderAction
    data class SetAutoBackup(val enabled: Boolean) : BackupFolderAction
    data object RunManualBackup : BackupFolderAction
}
