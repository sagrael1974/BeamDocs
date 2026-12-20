package com.rafaelpaula.beamdocs.settings.ui.content

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.settings.BackupSettings
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.settings.ui.BackupEncryptedBinding
import com.rafaelpaula.beamdocs.settings.ui.BackupPdfCopiesBinding
import com.rafaelpaula.beamdocs.settings.ui.GroupedSettingsRow
import com.rafaelpaula.beamdocs.settings.ui.settingsPalette

/**
 * The recommended flow: one encrypted archive that restores everything.
 *
 * It is the only section with a filled button, so the eye lands on the backup that actually
 * survives a reinstall rather than on the PDF files below it. The save folder, its note and the last
 * backup sit in the card's inner panel, the note directly under the folder it is about (B1, D4).
 */
@Composable
internal fun BackupEncryptedSection(
    settings: BackupSettings,
    encrypted: BackupEncryptedBinding,
    onFolderClick: () -> Unit,
    onRestoreFromFile: () -> Unit
) {
    val busy = encrypted.state.isCreating || encrypted.state.isRestoring
    BackupSettingsSection(
        title = stringResource(R.string.backup_beamdocs_title),
        description = stringResource(R.string.backup_beamdocs_desc),
        recommended = stringResource(R.string.backup_beamdocs_recommended)
    ) {
        BackupInnerPanel {
            BackupFolderRow(
                title = stringResource(R.string.backup_shared_folder_title),
                subtitle = backupFolderSubtitle(settings),
                actionLabel = backupChangeFolderLabel(settings),
                onClick = onFolderClick
            )
            BackupSafetyNote()
            BackupPanelDivider()
            GroupedSettingsRow(
                icon = BeamIcons.Backup,
                title = stringResource(R.string.backup_beamdocs_last_title),
                subtitle = encryptedBackupLastRunText(settings),
                last = true,
                iconDiscColor = BeamSurface.groupContainer
            )
        }
        BackupActionButton(
            label = stringResource(R.string.backup_beamdocs_create_action),
            icon = null,
            kind = BackupButtonKind.Filled,
            enabled = !busy,
            onClick = encrypted.onRequestBackup
        )
        BackupActionButton(
            label = stringResource(R.string.backup_beamdocs_restore_action),
            icon = BeamIcons.Restore,
            kind = BackupButtonKind.Tonal,
            enabled = !busy,
            onClick = onRestoreFromFile
        )
    }
}

/**
 * The advanced flow: plain PDF copies mirrored into the same folder, behind a disclosure.
 *
 * The explanation that these are readable copies, not the library backup, is visible in both
 * states. Collapsed, the section still reports what the automatic copies are doing and any copy
 * that is running or needs action; expanded, it shows the controls. Collapsing hides controls only,
 * it never stops a run or changes a setting.
 */
@Composable
internal fun BackupPdfCopiesSection(
    settings: BackupSettings,
    pdfCopies: BackupPdfCopiesBinding,
    disclosure: BackupSectionDisclosure,
    onOpenRestorePreview: () -> Unit
) {
    BackupSettingsSection(
        title = stringResource(R.string.backup_pdf_copies_title),
        description = stringResource(R.string.backup_pdf_copies_desc),
        // The rank marker is a section label, never a title prefix: an "Advanced:" prefix does not
        // survive PL/DE word order.
        sectionLabel = stringResource(R.string.backup_advanced_section),
        disclosure = disclosure
    ) {
        if (disclosure.expanded) {
            BackupPdfCopiesControls(settings, pdfCopies, onOpenRestorePreview)
        } else {
            BackupPdfCopiesSummary(settings, pdfCopies.isBackupRunning)
        }
    }
}

/**
 * Read-only lines for the collapsed section: the automatic copies status always, the last copy only
 * when [pdfCopiesLastCopyAttention] says it needs to be seen.
 */
@Composable
private fun BackupPdfCopiesSummary(settings: BackupSettings, isBackupRunning: Boolean) {
    BackupStatusRow(
        title = stringResource(R.string.backup_pdf_auto_title),
        subtitle = autoBackupSubtitle(settings)
    )
    val lastCopy = pdfCopiesLastCopyAttention(settings, isBackupRunning) ?: return
    BackupStatusRow(
        title = stringResource(R.string.backup_pdf_last_title),
        subtitle = if (lastCopy == LastPdfCopyAttention.Running) {
            stringResource(R.string.backup_running)
        } else {
            backupLastOutcomeText(settings)
        }
    )
}

/** Both actions stay outlined so the only filled button on the screen is the encrypted backup. */
@Composable
private fun BackupPdfCopiesControls(
    settings: BackupSettings,
    pdfCopies: BackupPdfCopiesBinding,
    onOpenRestorePreview: () -> Unit
) {
    BackupToggleRow(
        title = stringResource(R.string.backup_pdf_auto_title),
        subtitle = autoBackupSubtitle(settings),
        checked = settings.autoBackupEnabled,
        onCheckedChange = pdfCopies.onAutoBackupToggleRequested,
        onClick = { pdfCopies.onAutoBackupToggleRequested(!settings.autoBackupEnabled) }
    )
    BackupStatusRow(
        title = stringResource(R.string.backup_pdf_last_title),
        subtitle = backupLastOutcomeText(settings)
    )
    BackupActionButton(
        label = if (pdfCopies.isBackupRunning) {
            stringResource(R.string.backup_running)
        } else {
            stringResource(R.string.backup_pdf_copy_now_action)
        },
        icon = BeamIcons.Backup,
        kind = BackupButtonKind.Outlined,
        enabled = !pdfCopies.isBackupRunning,
        onClick = pdfCopies.onBackupNow
    )
    BackupActionButton(
        label = stringResource(R.string.backup_pdf_restore_action),
        icon = BeamIcons.Restore,
        kind = BackupButtonKind.Outlined,
        onClick = onOpenRestorePreview
    )
}

/** Why a folder in phone storage is the safer save folder; it sits under the folder row. */
@Composable
private fun BackupSafetyNote() {
    val palette = settingsPalette()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = BeamUi.space12, end = BeamUi.space16, bottom = BeamUi.space12),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
    ) {
        Icon(
            imageVector = BeamIcons.Info,
            contentDescription = null,
            tint = palette.textMuted,
            modifier = Modifier.size(BeamUi.iconSm)
        )
        Text(
            text = stringResource(R.string.backup_android_folder_note),
            style = MaterialTheme.typography.bodySmall,
            // No line cap: the note sits in a scrolling list, and at 200 % the German text needs
            // more than the four lines it used to be clipped to.
            color = palette.textMuted
        )
    }
}
