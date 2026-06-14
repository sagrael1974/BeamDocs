package com.rafaelpaula.beamdocs.settings.ui

import com.rafaelpaula.beamdocs.core.preferences.BackupFolderAccessState
import com.rafaelpaula.beamdocs.core.preferences.BackupSettings
import com.rafaelpaula.beamdocs.core.privacy.PersistedSafPermissionToken
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupFolderSelectionPolicyTest {
    @Test
    fun `manual backup without folder opens picker`() {
        val action = BackupFolderSelectionPolicy.manualBackupAction(BackupSettings())

        assertEquals(
            BackupFolderAction.OpenPicker(BackupFolderSelectionIntent.ManualBackup),
            action
        )
    }

    @Test
    fun `manual backup with available folder runs immediately`() {
        val action = BackupFolderSelectionPolicy.manualBackupAction(availableSettings())

        assertEquals(BackupFolderAction.RunManualBackup, action)
    }

    @Test
    fun `manual backup with lost access opens picker`() {
        val action = BackupFolderSelectionPolicy.manualBackupAction(
            availableSettings().copy(folderAccessState = BackupFolderAccessState.ACCESS_LOST)
        )

        assertEquals(
            BackupFolderAction.OpenPicker(BackupFolderSelectionIntent.ManualBackup),
            action
        )
    }

    @Test
    fun `auto enable without folder opens picker`() {
        val action = BackupFolderSelectionPolicy.autoBackupToggleAction(
            settings = BackupSettings(),
            enabled = true
        )

        assertEquals(
            BackupFolderAction.OpenPicker(BackupFolderSelectionIntent.AutoBackupEnable),
            action
        )
    }

    @Test
    fun `auto enable with lost access opens picker`() {
        val action = BackupFolderSelectionPolicy.autoBackupToggleAction(
            settings = availableSettings().copy(folderAccessState = BackupFolderAccessState.ACCESS_LOST),
            enabled = true
        )

        assertEquals(
            BackupFolderAction.OpenPicker(BackupFolderSelectionIntent.AutoBackupEnable),
            action
        )
    }

    @Test
    fun `auto toggle with available folder toggles directly`() {
        val action = BackupFolderSelectionPolicy.autoBackupToggleAction(
            settings = availableSettings(),
            enabled = true
        )

        assertEquals(BackupFolderAction.SetAutoBackup(true), action)
    }

    @Test
    fun `auto disable without folder keeps toggle off without picker`() {
        val action = BackupFolderSelectionPolicy.autoBackupToggleAction(
            settings = BackupSettings(),
            enabled = false
        )

        assertEquals(BackupFolderAction.SetAutoBackup(false), action)
    }

    @Test
    fun `change folder always opens change folder picker`() {
        val action = BackupFolderSelectionPolicy.changeFolderAction()

        assertEquals(
            BackupFolderAction.OpenPicker(BackupFolderSelectionIntent.ChangeFolder),
            action
        )
    }

    private fun availableSettings(): BackupSettings =
        BackupSettings(
            treeUri = PersistedSafPermissionToken.fromRawToken("content://backup"),
            folderDisplayName = "BeamDocs",
            folderAccessState = BackupFolderAccessState.AVAILABLE
        )
}
