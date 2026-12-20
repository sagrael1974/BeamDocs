package com.rafaelpaula.beamdocs.settings.ui

import com.rafaelpaula.beamdocs.core.settings.BackupFolderAccessState
import com.rafaelpaula.beamdocs.core.settings.BackupSettings
import com.rafaelpaula.beamdocs.core.privacy.PersistedSafPermissionToken
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
    fun `creating a backup without a usable folder opens the picker for creating a backup`() {
        val expected = BackupFolderAction.OpenPicker(BackupFolderSelectionIntent.CreateEncryptedBackup)

        assertEquals(expected, BackupFolderSelectionPolicy.encryptedBackupAction(BackupSettings()))
        assertEquals(
            expected,
            BackupFolderSelectionPolicy.encryptedBackupAction(
                availableSettings().copy(folderAccessState = BackupFolderAccessState.ACCESS_LOST)
            )
        )
    }

    @Test
    fun `creating a backup with an available folder asks for the password`() {
        assertEquals(
            BackupFolderAction.RequestBackupPassword,
            BackupFolderSelectionPolicy.encryptedBackupAction(availableSettings())
        )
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

    @Test
    fun `refresh target is the remembered token`() {
        val settings = availableSettings()

        assertEquals(settings.treeUri, BackupFolderSelectionPolicy.refreshTarget(settings))
    }

    /** Nothing was ever chosen, so a resume has nothing to validate and must not write a state. */
    @Test
    fun `refresh target is absent without a folder`() {
        assertNull(BackupFolderSelectionPolicy.refreshTarget(BackupSettings()))
    }

    /** A folder that was marked lost is still the folder to re-check, not one to forget. */
    @Test
    fun `refresh target survives a lost access state`() {
        val settings = availableSettings().copy(
            folderAccessState = BackupFolderAccessState.ACCESS_LOST
        )

        assertEquals(settings.treeUri, BackupFolderSelectionPolicy.refreshTarget(settings))
    }

    /** The only mapping that can move a folder back to available. */
    @Test
    fun `a working grant maps back to available`() {
        assertEquals(
            BackupFolderAccessState.AVAILABLE,
            BackupFolderSelectionPolicy.accessStateFor(hasAccess = true)
        )
    }

    @Test
    fun `a revoked grant maps to access lost`() {
        assertEquals(
            BackupFolderAccessState.ACCESS_LOST,
            BackupFolderSelectionPolicy.accessStateFor(hasAccess = false)
        )
    }

    private fun availableSettings(): BackupSettings =
        BackupSettings(
            treeUri = PersistedSafPermissionToken.fromRawToken("content://backup"),
            folderDisplayName = "BeamDocs",
            folderAccessState = BackupFolderAccessState.AVAILABLE
        )
}
